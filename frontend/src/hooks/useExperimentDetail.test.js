import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useExperimentDetail } from './useExperimentDetail'
import { withRouter } from '../test/utils'
import * as experimentsApi from '../api/experiments'
import * as phasesApi from '../api/phases'
import * as groupsApi from '../api/groups'
import * as enrollmentsApi from '../api/enrollments'
import * as invitationsApi from '../api/invitations'

vi.mock('../api/experiments')
vi.mock('../api/phases')
vi.mock('../api/groups')
vi.mock('../api/questions')
vi.mock('../api/enrollments')
vi.mock('../api/invitations')

afterEach(() => vi.restoreAllMocks())

function mockLoad({ designType, phases = [], groups = [] }) {
  experimentsApi.getExperiment.mockResolvedValue({ id: 1, title: 'Exp', designType })
  phasesApi.getPhases.mockResolvedValue(phases)
  groupsApi.getGroups.mockResolvedValue(groups)
  enrollmentsApi.getEnrollments.mockResolvedValue({ content: [] })
  invitationsApi.getExperimentInvitations.mockResolvedValue([])
}

async function setup(config) {
  mockLoad(config)
  const { result } = renderHook(() => useExperimentDetail(1), { wrapper: withRouter })
  await waitFor(() => expect(result.current.loading).toBe(false))
  return result
}

describe('useExperimentDetail', () => {
  it('carga experimento, fases, grupos, enrollments e invitaciones en paralelo', async () => {
    const result = await setup({ designType: 'CROSS_SECTIONAL', phases: [{ id: 1, questionCount: 1 }] })

    expect(result.current.exp).toEqual({ id: 1, title: 'Exp', designType: 'CROSS_SECTIONAL' })
    expect(result.current.phases).toEqual([{ id: 1, questionCount: 1 }])
    expect(result.current.activePhaseQ).toBe(1)
  })

  describe('validación de lanzamiento (handleStatusChange a ACTIVE)', () => {
    it('PRETEST_POSTTEST con menos de 2 fases bloquea la activación', async () => {
      const result = await setup({
        designType: 'PRETEST_POSTTEST',
        phases: [{ id: 1, questionCount: 2 }],
      })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toEqual(
        expect.arrayContaining([expect.stringContaining('exactamente 2 fases')])
      )
      expect(experimentsApi.patchExperimentStatus).not.toHaveBeenCalled()
    })

    it('PRETEST_POSTTEST con más de 2 fases bloquea la activación (aviso preventivo, antes solo lo rechazaba el backend)', async () => {
      const result = await setup({
        designType: 'PRETEST_POSTTEST',
        phases: [
          { id: 1, questionCount: 2 },
          { id: 2, questionCount: 2 },
          { id: 3, questionCount: 2 },
        ],
      })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toEqual(
        expect.arrayContaining([expect.stringContaining('exactamente 2 fases')])
      )
      expect(experimentsApi.patchExperimentStatus).not.toHaveBeenCalled()
    })

    it('CROSS_SECTIONAL con más de 1 fase bloquea la activación (aviso preventivo, antes solo lo rechazaba el backend)', async () => {
      const result = await setup({
        designType: 'CROSS_SECTIONAL',
        phases: [
          { id: 1, questionCount: 1 },
          { id: 2, questionCount: 1 },
        ],
      })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toEqual(
        expect.arrayContaining([expect.stringContaining('exactamente 1 fase')])
      )
      expect(experimentsApi.patchExperimentStatus).not.toHaveBeenCalled()
    })

    it('BETWEEN_SUBJECTS con menos de 2 grupos bloquea la activación', async () => {
      const result = await setup({
        designType: 'BETWEEN_SUBJECTS',
        phases: [{ id: 1, questionCount: 2 }],
        groups: [{ id: 1, name: 'Grupo A' }],
      })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toEqual(
        expect.arrayContaining([expect.stringContaining('Faltan grupos')])
      )
      expect(experimentsApi.patchExperimentStatus).not.toHaveBeenCalled()
    })

    it('LONGITUDINAL con una fase sin fecha de inicio bloquea la activación', async () => {
      const result = await setup({
        designType: 'LONGITUDINAL',
        phases: [
          { id: 1, questionCount: 1, startDate: '2026-01-01T00:00:00' },
          { id: 2, questionCount: 1, startDate: null },
        ],
      })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toEqual(
        expect.arrayContaining([expect.stringContaining('fecha de inicio configurada')])
      )
    })

    it('ninguna fase con preguntas bloquea la activación en cualquier diseño', async () => {
      const result = await setup({
        designType: 'CROSS_SECTIONAL',
        phases: [{ id: 1, questionCount: 0 }],
      })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toEqual(
        expect.arrayContaining([expect.stringContaining('Ninguna fase tiene preguntas')])
      )
    })

    it('con la estructura correcta, activa el experimento', async () => {
      const result = await setup({
        designType: 'PRETEST_POSTTEST',
        phases: [
          { id: 1, questionCount: 2 },
          { id: 2, questionCount: 2 },
        ],
      })
      experimentsApi.patchExperimentStatus.mockResolvedValue({ id: 1, status: 'ACTIVE' })

      await act(async () => {
        await result.current.handleStatusChange('ACTIVE')
      })

      expect(result.current.launchError).toBeNull()
      expect(experimentsApi.patchExperimentStatus).toHaveBeenCalledWith(1, 'ACTIVE')
      expect(result.current.exp).toEqual({ id: 1, status: 'ACTIVE' })
    })
  })

  describe('CRUD de fases', () => {
    it('savePhase crea una fase nueva con el siguiente phaseOrder', async () => {
      const result = await setup({
        designType: 'CROSS_SECTIONAL',
        phases: [{ id: 1, questionCount: 1 }],
      })
      phasesApi.createPhase.mockResolvedValue({ id: 2, name: 'Fase 2' })

      await act(async () => {
        await result.current.savePhase({ name: 'Fase 2' })
      })

      expect(phasesApi.createPhase).toHaveBeenCalledWith(1, { name: 'Fase 2', phaseOrder: 2 })
      expect(result.current.phases).toEqual([{ id: 1, questionCount: 1 }, { id: 2, name: 'Fase 2' }])
      expect(result.current.activePhaseQ).toBe(2)
    })
  })
})
