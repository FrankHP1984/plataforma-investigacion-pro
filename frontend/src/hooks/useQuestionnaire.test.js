import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useQuestionnaire } from './useQuestionnaire'
import * as enrollmentsApi from '../api/enrollments'
import * as experimentsApi from '../api/experiments'
import * as phasesApi from '../api/phases'
import * as responsesApi from '../api/responses'
import * as mixedDesignsApi from '../api/mixedDesigns'

vi.mock('../api/enrollments')
vi.mock('../api/experiments')
vi.mock('../api/phases')
vi.mock('../api/responses')
vi.mock('../api/mixedDesigns')

afterEach(() => vi.restoreAllMocks())

const FUTURE = '2099-01-01T00:00:00'
const PAST_START = '2020-01-01T00:00:00'
const PAST_END = '2020-02-01T00:00:00'

describe('useQuestionnaire', () => {
  it('enrollment ya COMPLETED marca completed sin cargar el experimento', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'COMPLETED', experimentId: 1 })

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.completed).toBe(true)
    expect(experimentsApi.getExperiment).not.toHaveBeenCalled()
  })

  it('si hay consentimiento pendiente, muestra la pantalla de consentimiento', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: null })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: 'Texto de consentimiento',
    })

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.mostrarConsentimiento).toBe(true)
    expect(phasesApi.getPhases).not.toHaveBeenCalled()
  })

  // Regression: antes del fix, esta rama no llamaba setLoading(false) y el spinner quedaba colgado.
  it('si el experimento aun no ha comenzado, muestra la espera y termina loading', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'DRAFT', consentText: null, startDate: FUTURE, title: 'Estudio',
    })

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.waitingFor).toEqual({ reason: 'experiment', label: 'Estudio', startDate: FUTURE })
  })

  // Regression: misma clase de bug, encontrada en la rama PRETEST_POSTTEST/LONGITUDINAL.
  it('PRETEST_POSTTEST con la siguiente fase futura muestra espera y termina loading', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'PRETEST_POSTTEST', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([
      { id: 1, name: 'Pre', phaseOrder: 1, startDate: null },
      { id: 2, name: 'Post', phaseOrder: 2, startDate: FUTURE },
    ])
    responsesApi.getEnrollmentResponses.mockResolvedValue([{ questionId: 10 }])
    responsesApi.getPhaseQuestions.mockImplementation((phaseId) =>
      phaseId === 1 ? Promise.resolve([{ id: 10 }]) : Promise.resolve([{ id: 20 }])
    )

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.waitingFor).toEqual({ reason: 'phase', label: 'Post', startDate: FUTURE })
  })

  // Regression: la rama "faseActual === null" (todo respondido) tampoco llamaba setLoading(false).
  it('PRETEST_POSTTEST con todas las fases respondidas marca completed y termina loading', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'LONGITUDINAL', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([
      { id: 1, name: 'T1', phaseOrder: 1, startDate: null },
      { id: 2, name: 'T2', phaseOrder: 2, startDate: null },
    ])
    responsesApi.getEnrollmentResponses.mockResolvedValue([{ questionId: 10 }, { questionId: 20 }])
    responsesApi.getPhaseQuestions.mockImplementation((phaseId) =>
      phaseId === 1 ? Promise.resolve([{ id: 10 }]) : Promise.resolve([{ id: 20 }])
    )
    enrollmentsApi.completeEnrollment.mockResolvedValue()

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.completed).toBe(true)
    expect(enrollmentsApi.completeEnrollment).toHaveBeenCalledWith(1)
  })

  // Regression: la rama generica sin fases activas ni futuras tampoco llamaba setLoading(false).
  it('sin fases activas ni futuras marca completed y termina loading', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([
      { id: 1, name: 'Unica', phaseOrder: 1, startDate: PAST_START, endDate: PAST_END },
    ])
    enrollmentsApi.completeEnrollment.mockResolvedValue()

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.completed).toBe(true)
    expect(enrollmentsApi.completeEnrollment).toHaveBeenCalledWith(1)
  })

  it('carga las preguntas de la fase activa y permite responder y avanzar', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([{ id: 1, name: 'Unica', phaseOrder: 1, startDate: null }])
    responsesApi.getPhaseQuestions.mockResolvedValue([
      { id: 10, type: 'TEXT', text: '¿Cómo te sientes?' },
      { id: 11, type: 'TEXT', text: '¿Algo más?' },
    ])
    responsesApi.getEnrollmentResponses.mockResolvedValue([])

    const { result } = renderHook(() => useQuestionnaire(1))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.questions).toHaveLength(2)
    expect(result.current.currentIndex).toBe(0)

    act(() => result.current.handleAnswer('Bien'))
    await act(async () => {
      await result.current.handleNext()
    })

    expect(result.current.currentIndex).toBe(1)
  })

  it('handleSubmit no reenvia preguntas ya respondidas previamente', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([{ id: 1, name: 'Unica', phaseOrder: 1, startDate: null }])
    responsesApi.getPhaseQuestions.mockResolvedValue([{ id: 10, type: 'TEXT' }])
    responsesApi.getEnrollmentResponses.mockResolvedValue([{ questionId: 10 }])
    enrollmentsApi.completeEnrollment.mockResolvedValue()
    responsesApi.submitQuestionResponse.mockResolvedValue()

    const { result } = renderHook(() => useQuestionnaire(1))
    await waitFor(() => expect(result.current.loading).toBe(false))

    act(() => result.current.handleAnswer('Respuesta editada'))
    await act(async () => {
      await result.current.handleNext()
    })

    expect(responsesApi.submitQuestionResponse).not.toHaveBeenCalled()
    expect(result.current.completed).toBe(true)
  })

  it('en un diseno mixto envia la respuesta con el evento asignado', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'MIXED_SUBJECTS', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([{ id: 2, name: 'Post', phaseOrder: 1, startDate: null }])
    mixedDesignsApi.getEnrollmentEvents.mockResolvedValue([
      { studyEventId: 50, phaseId: 2, phaseName: 'Post', conditionName: 'Tarea A', startDate: null },
      { studyEventId: 51, phaseId: 2, phaseName: 'Post', conditionName: 'Tarea B', startDate: null },
    ])
    responsesApi.getPhaseQuestions.mockResolvedValue([{ id: 10, type: 'NUMBER', text: 'Puntuacion' }])
    responsesApi.getEnrollmentResponses
      .mockResolvedValueOnce([])
      .mockResolvedValue([{ studyEventId: 50, questionId: 10 }])
    responsesApi.submitQuestionResponse.mockResolvedValue({})
    enrollmentsApi.completeEnrollment.mockResolvedValue({})

    const { result } = renderHook(() => useQuestionnaire(1))
    await waitFor(() => expect(result.current.loading).toBe(false))

    expect(result.current.currentQuestion).toMatchObject({
      id: 10, studyEventId: 50, conditionName: 'Tarea A', responseKey: '50:10',
    })
    act(() => result.current.handleAnswer('7'))
    await act(async () => result.current.handleNext())

    expect(responsesApi.submitQuestionResponse).toHaveBeenCalledWith(1, {
      questionId: 10, studyEventId: 50, numericValue: 7,
    })
    await waitFor(() => expect(result.current.currentQuestion).toMatchObject({
      id: 10, studyEventId: 51, conditionName: 'Tarea B', responseKey: '51:10',
    }))
    expect(result.current.completed).toBe(false)
  })

  it('en un factorial solo carga las fases de la celda asignada y las comunes', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({
      status: 'ACTIVE', experimentId: 1, groupId: 4, consentSignedAt: '2020-01-01',
    })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'FACTORIAL_2X2', status: 'ACTIVE', consentText: null,
    })
    phasesApi.getPhases.mockResolvedValue([
      { id: 1, name: 'Comun', phaseOrder: 1, groupId: null, startDate: null },
      { id: 2, name: 'Celda propia', phaseOrder: 2, groupId: 4, startDate: null },
      { id: 3, name: 'Otra celda', phaseOrder: 2, groupId: 5, startDate: null },
    ])
    responsesApi.getPhaseQuestions.mockImplementation(phaseId => Promise.resolve([{ id: phaseId * 10, type: 'TEXT' }]))
    responsesApi.getEnrollmentResponses.mockResolvedValue([])

    const { result } = renderHook(() => useQuestionnaire(1))
    await waitFor(() => expect(result.current.loading).toBe(false))

    expect(result.current.questions.map(q => q.id)).toEqual([10, 20])
    expect(responsesApi.getPhaseQuestions).not.toHaveBeenCalledWith(3)
  })
})
