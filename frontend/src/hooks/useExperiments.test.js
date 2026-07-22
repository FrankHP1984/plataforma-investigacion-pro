import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useExperiments } from './useExperiments'
import * as experimentsApi from '../api/experiments'

vi.mock('../api/experiments')

afterEach(() => vi.restoreAllMocks())

describe('useExperiments', () => {
  it('carga los experimentos del investigador al montar', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [{ id: 1, title: 'Exp 1' }] })

    const { result } = renderHook(() => useExperiments())

    expect(result.current.loading).toBe(true)
    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.experiments).toEqual([{ id: 1, title: 'Exp 1' }])
  })

  it('acepta una lista sin envolver en content', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue([{ id: 2, title: 'Exp 2' }])

    const { result } = renderHook(() => useExperiments())

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.experiments).toEqual([{ id: 2, title: 'Exp 2' }])
  })

  it('si la carga falla, setea un mensaje de error', async () => {
    experimentsApi.getMyExperiments.mockRejectedValue({ response: { data: { message: 'Fallo de red' } } })

    const { result } = renderHook(() => useExperiments())

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.error).toBe('Fallo de red')
  })

  it('create antepone el experimento nuevo y traduce design a designType', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [] })
    experimentsApi.createExperiment.mockResolvedValue({ id: 9, title: 'Nuevo' })

    const { result } = renderHook(() => useExperiments())
    await waitFor(() => expect(result.current.loading).toBe(false))

    await act(async () => {
      await result.current.create({ title: 'Nuevo', design: 'PRETEST_POSTTEST' })
    })

    expect(experimentsApi.createExperiment).toHaveBeenCalledWith(
      expect.objectContaining({ designType: 'PRETEST_POSTTEST', design: undefined })
    )
    expect(result.current.experiments).toEqual([{ id: 9, title: 'Nuevo' }])
  })

  it('remove filtra el experimento eliminado por id', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [{ id: 1 }, { id: 2 }] })
    experimentsApi.deleteExperiment.mockResolvedValue()

    const { result } = renderHook(() => useExperiments())
    await waitFor(() => expect(result.current.loading).toBe(false))

    await act(async () => {
      await result.current.remove(1)
    })

    expect(result.current.experiments).toEqual([{ id: 2 }])
  })

  it('changeStatus reemplaza el experimento actualizado en la lista', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [{ id: 1, status: 'DRAFT' }] })
    experimentsApi.patchExperimentStatus.mockResolvedValue({ id: 1, status: 'ACTIVE' })

    const { result } = renderHook(() => useExperiments())
    await waitFor(() => expect(result.current.loading).toBe(false))

    await act(async () => {
      await result.current.changeStatus(1, 'ACTIVE')
    })

    expect(result.current.experiments).toEqual([{ id: 1, status: 'ACTIVE' }])
  })
})
