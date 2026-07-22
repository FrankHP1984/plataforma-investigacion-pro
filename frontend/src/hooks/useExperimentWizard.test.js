import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useExperimentWizard } from './useExperimentWizard'
import { withRouter } from '../test/utils'
import * as experimentsApi from '../api/experiments'
import * as phasesApi from '../api/phases'
import * as groupsApi from '../api/groups'
import * as questionsApi from '../api/questions'

vi.mock('../api/experiments')
vi.mock('../api/phases')
vi.mock('../api/groups')
vi.mock('../api/questions')

afterEach(() => vi.restoreAllMocks())

function mockLoad({ exp = {}, phases = [], groups = [] } = {}) {
  experimentsApi.getExperiment.mockResolvedValue({
    title: 'Estudio', description: '', designType: 'PRETEST_POSTTEST',
    startDate: '2026-01-01T10:00:00', endDate: '2026-02-01T10:00:00',
    ...exp,
  })
  phasesApi.getPhases.mockResolvedValue(phases)
  groupsApi.getGroups.mockResolvedValue(groups)
  questionsApi.getQuestions.mockResolvedValue([])
}

async function setup(config) {
  mockLoad(config)
  const { result } = renderHook(() => useExperimentWizard(1), { wrapper: withRouter })
  await waitFor(() => expect(result.current.loading).toBe(false))
  return result
}

describe('useExperimentWizard', () => {
  it('carga el experimento, sus fases y las preguntas de cada fase', async () => {
    const result = await setup({
      phases: [{ id: 1, name: 'Pre' }, { id: 2, name: 'Post' }],
    })

    expect(result.current.basic.title).toBe('Estudio')
    expect(result.current.phases).toHaveLength(2)
    expect(result.current.activePhaseTab).toBe(1)
    expect(questionsApi.getQuestions).toHaveBeenCalledWith(1)
    expect(questionsApi.getQuestions).toHaveBeenCalledWith(2)
  })

  it('handleNext en el paso 1 con titulo vacio no avanza y muestra error', async () => {
    const result = await setup()
    act(() => result.current.setBasic(b => ({ ...b, title: '' })))

    await act(async () => {
      await result.current.handleNext()
    })

    expect(result.current.step).toBe(1)
    expect(result.current.formError).toBeTruthy()
    expect(experimentsApi.updateExperiment).not.toHaveBeenCalled()
  })

  it('handleNext en el paso 1 con datos validos guarda y avanza al paso 2', async () => {
    const result = await setup()
    experimentsApi.updateExperiment.mockResolvedValue()

    await act(async () => {
      await result.current.handleNext()
    })

    expect(experimentsApi.updateExperiment).toHaveBeenCalledWith(1, expect.objectContaining({ title: 'Estudio' }))
    expect(result.current.step).toBe(2)
  })

  it('handleActivate valida, guarda y activa el experimento', async () => {
    const result = await setup()
    experimentsApi.updateExperiment.mockResolvedValue()
    experimentsApi.patchExperimentStatus.mockResolvedValue({ status: 'ACTIVE' })

    await act(async () => {
      await result.current.handleActivate()
    })

    expect(experimentsApi.updateExperiment).toHaveBeenCalled()
    expect(experimentsApi.patchExperimentStatus).toHaveBeenCalledWith(1, 'ACTIVE')
  })

  it('deletePhase no llama a la API si el usuario cancela la confirmación', async () => {
    const result = await setup({ phases: [{ id: 1, name: 'Pre' }] })
    vi.spyOn(window, 'confirm').mockReturnValue(false)

    await act(async () => {
      await result.current.deletePhase(1)
    })

    expect(phasesApi.deletePhase).not.toHaveBeenCalled()
    expect(result.current.phases).toHaveLength(1)
  })

  it('deletePhase elimina la fase si el usuario confirma', async () => {
    const result = await setup({ phases: [{ id: 1, name: 'Pre' }] })
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    phasesApi.deletePhase.mockResolvedValue()

    await act(async () => {
      await result.current.deletePhase(1)
    })

    expect(phasesApi.deletePhase).toHaveBeenCalledWith(1, 1)
    expect(result.current.phases).toHaveLength(0)
  })
})
