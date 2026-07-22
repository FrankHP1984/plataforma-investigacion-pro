import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useExperimentResponses, useParticipantResponses } from './useResponses'
import * as responsesApi from '../api/responses'

vi.mock('../api/responses')

afterEach(() => vi.restoreAllMocks())

describe('useExperimentResponses', () => {
  it('no hace fetch si experimentId es null', () => {
    renderHook(() => useExperimentResponses(null))
    expect(responsesApi.getExperimentResponses).not.toHaveBeenCalled()
  })

  it('carga las respuestas del experimento', async () => {
    responsesApi.getExperimentResponses.mockResolvedValue([{ id: 1 }])

    const { result } = renderHook(() => useExperimentResponses(7))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(responsesApi.getExperimentResponses).toHaveBeenCalledWith(7)
    expect(result.current.responses).toEqual([{ id: 1 }])
  })

  it('si la carga falla, setea el mensaje de error', async () => {
    responsesApi.getExperimentResponses.mockRejectedValue(new Error('Fallo'))

    const { result } = renderHook(() => useExperimentResponses(7))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.error).toBe('Fallo')
  })
})

describe('useParticipantResponses', () => {
  it('no hace fetch si enrollmentId es null', () => {
    renderHook(() => useParticipantResponses(null))
    expect(responsesApi.getParticipantResponses).not.toHaveBeenCalled()
  })

  it('carga las respuestas del participante', async () => {
    responsesApi.getParticipantResponses.mockResolvedValue([{ id: 2 }])

    const { result } = renderHook(() => useParticipantResponses(3))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.responses).toEqual([{ id: 2 }])
  })

  it('submit reenvia las respuestas y recarga', async () => {
    responsesApi.getParticipantResponses.mockResolvedValue([])
    responsesApi.submitResponses.mockResolvedValue()

    const { result } = renderHook(() => useParticipantResponses(3))
    await waitFor(() => expect(result.current.loading).toBe(false))
    const callsAntesDeEnviar = responsesApi.getParticipantResponses.mock.calls.length

    await act(async () => {
      await result.current.submit([{ questionId: 1, textValue: 'ok' }])
    })

    expect(responsesApi.submitResponses).toHaveBeenCalledWith(3, [{ questionId: 1, textValue: 'ok' }])
    expect(responsesApi.getParticipantResponses.mock.calls.length).toBeGreaterThan(callsAntesDeEnviar)
  })
})
