import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as factorialApi from '../../../../api/factorialDesigns'
import * as groupsApi from '../../../../api/groups'
import FactorialDesignTab from './FactorialDesignTab'

vi.mock('../../../../api/factorialDesigns')
vi.mock('../../../../api/groups')

describe('FactorialDesignTab', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    factorialApi.getFactorialDesign.mockRejectedValue(new Error('not configured'))
    groupsApi.getGroups.mockResolvedValue([])
  })

  it('configura una matriz 2×3×2 y envía factores dinámicos', async () => {
    const setGroups = vi.fn()
    factorialApi.configureFactorialDesign.mockImplementation(async (_id, body) => ({
      experimentId: 7,
      seed: body.seed,
      factors: body.factors.map((factor, index) => ({ id: index + 1, ...factor })),
      cells: Array.from({ length: 12 }, (_, index) => ({ id: index + 1, groupName: `Celda ${index + 1}`, levels: [] })),
    }))
    render(<FactorialDesignTab detail={{ exp: { id: 7 }, groups: [], setGroups }} />)

    await screen.findByText('Factorial entre sujetos')
    fireEvent.change(screen.getByLabelText('Niveles factor 2'), {
      target: { value: 'BAJA: Baja\nMEDIA: Media\nALTA: Alta' },
    })
    await userEvent.click(screen.getByRole('button', { name: 'Añadir factor' }))
    expect(screen.getByText('Matriz resultante: 2 × 3 × 2 = 12 celdas.')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Crear 12 celdas' }))

    await waitFor(() => expect(factorialApi.configureFactorialDesign).toHaveBeenCalled())
    const payload = factorialApi.configureFactorialDesign.mock.calls[0][1]
    expect(payload.factors).toHaveLength(3)
    expect(payload.factors.map(factor => factor.levels.length)).toEqual([2, 3, 2])
    expect(setGroups).toHaveBeenCalledWith([])
  })
})
