import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useParticipants } from './useParticipants'
import * as enrollmentsApi from '../api/enrollments'

vi.mock('../api/enrollments')

afterEach(() => vi.restoreAllMocks())

describe('useParticipants', () => {
  it('no hace fetch si experimentId es null', () => {
    const { result } = renderHook(() => useParticipants(null))

    expect(enrollmentsApi.getEnrollments).not.toHaveBeenCalled()
    expect(result.current.loading).toBe(true)
  })

  it('carga los participantes del experimento', async () => {
    enrollmentsApi.getEnrollments.mockResolvedValue([{ id: 1, status: 'ACTIVE' }])

    const { result } = renderHook(() => useParticipants(5))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(enrollmentsApi.getEnrollments).toHaveBeenCalledWith(5)
    expect(result.current.participants).toEqual([{ id: 1, status: 'ACTIVE' }])
  })

  it('si la carga falla, setea el mensaje de error', async () => {
    enrollmentsApi.getEnrollments.mockRejectedValue(new Error('Error de red'))

    const { result } = renderHook(() => useParticipants(5))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.error).toBe('Error de red')
  })

  it('withdraw actualiza solo el enrollment retirado', async () => {
    enrollmentsApi.getEnrollments.mockResolvedValue([
      { id: 1, status: 'ACTIVE' },
      { id: 2, status: 'ACTIVE' },
    ])
    enrollmentsApi.patchEnrollmentStatus.mockResolvedValue({ id: 1, status: 'WITHDRAWN' })

    const { result } = renderHook(() => useParticipants(5))
    await waitFor(() => expect(result.current.loading).toBe(false))

    await act(async () => {
      await result.current.withdraw(1)
    })

    expect(result.current.participants).toEqual([
      { id: 1, status: 'WITHDRAWN' },
      { id: 2, status: 'ACTIVE' },
    ])
  })
})
