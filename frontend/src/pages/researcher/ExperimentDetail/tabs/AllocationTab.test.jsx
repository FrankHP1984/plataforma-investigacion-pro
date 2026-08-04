import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as allocationApi from '../../../../api/allocation'
import AllocationTab from './AllocationTab'

vi.mock('../../../../api/allocation')

describe('AllocationTab', () => {
  const groups = [{ id: 11, name: 'Control' }, { id: 12, name: 'Intervención' }]

  beforeEach(() => {
    vi.resetAllMocks()
    allocationApi.getAllocationPlan.mockRejectedValue(new Error('legacy'))
  })

  it('configura muestra y razón para todos los grupos', async () => {
    allocationApi.configureAllocationPlan.mockResolvedValue({
      id: 3, experimentId: 7, version: 1, algorithm: 'SIMPLE', status: 'DRAFT',
      plannedSampleSize: 120, algorithmVersion: 'EPISTELARIS_SIMPLE_V1',
      arms: [
        { groupId: 11, groupName: 'Control', weight: 1, armOrder: 1 },
        { groupId: 12, groupName: 'Intervención', weight: 2, armOrder: 2 },
      ],
      generatedSlots: 0, consumedSlots: 0,
    })
    render(<AllocationTab detail={{ exp: { id: 7, status: 'DRAFT' }, groups }} />)

    await screen.findByText('Aleatorización entre grupos')
    fireEvent.change(screen.getByLabelText('Muestra planificada'), { target: { value: '120' } })
    fireEvent.change(screen.getByLabelText('Intervención'), { target: { value: '2' } })
    await userEvent.click(screen.getByRole('button', { name: 'Configurar plan' }))

    await waitFor(() => expect(allocationApi.configureAllocationPlan).toHaveBeenCalledWith(7, {
      algorithm: 'SIMPLE',
      plannedSampleSize: 120,
      allocationWeights: { 11: 1, 12: 2 },
    }))
    expect(await screen.findByText(/Plan v1 configurado/)).toBeInTheDocument()
  })

  it('configura bloques permutados variables sin exponer su secuencia', async () => {
    allocationApi.configureAllocationPlan.mockResolvedValue({
      id: 4, experimentId: 7, version: 1, algorithm: 'PERMUTED_BLOCKS', status: 'DRAFT',
      plannedSampleSize: 90, algorithmVersion: 'EPISTELARIS_PERMUTED_BLOCKS_V1', blockSizes: [6, 9, 12],
      arms: [
        { groupId: 11, groupName: 'Control', weight: 2, armOrder: 1 },
        { groupId: 12, groupName: 'Intervención', weight: 1, armOrder: 2 },
      ],
      generatedSlots: 0, consumedSlots: 0,
    })
    render(<AllocationTab detail={{ exp: { id: 7, status: 'DRAFT' }, groups }} />)

    await userEvent.selectOptions(await screen.findByLabelText('Algoritmo'), 'PERMUTED_BLOCKS')
    fireEvent.change(screen.getByLabelText('Muestra planificada'), { target: { value: '90' } })
    fireEvent.change(screen.getByLabelText('Control'), { target: { value: '2' } })
    fireEvent.change(screen.getByLabelText('Tamaños de bloque permitidos'), { target: { value: '6, 9, 12' } })
    await userEvent.click(screen.getByRole('button', { name: 'Configurar plan' }))

    await waitFor(() => expect(allocationApi.configureAllocationPlan).toHaveBeenCalledWith(7, {
      algorithm: 'PERMUTED_BLOCKS',
      plannedSampleSize: 90,
      allocationWeights: { 11: 2, 12: 1 },
      blockSizes: [6, 9, 12],
    }))
    expect(await screen.findByText(/La sucesión y las fronteras reales son secretas/)).toBeInTheDocument()
  })
})
