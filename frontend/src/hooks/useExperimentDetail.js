import { useState, useEffect, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import * as experimentsApi from '../api/experiments'
import * as phasesApi      from '../api/phases'
import * as groupsApi      from '../api/groups'
import * as questionsApi   from '../api/questions'
import * as enrollmentsApi from '../api/enrollments'
import { getExperimentInvitations } from '../api/invitations'

// Toda la lógica de estado, carga y CRUD de la pantalla de detalle de un experimento.
// Los componentes de pestaña (ExperimentDetail/tabs/*.jsx) solo reciben este objeto y renderizan.
export function useExperimentDetail(id) {
  const navigate = useNavigate()

  const [exp,          setExp]          = useState(null)
  const [phases,       setPhases]       = useState([])
  const [groups,        setGroups]      = useState([])
  const [questions,    setQuestions]    = useState({})   // { phaseId: [...] }
  const [enrollments,  setEnrollments]  = useState([])
  const [invitations,  setInvitations]  = useState([])
  const [activeTab,    setActiveTab]    = useState('phases')
  const [activePhaseQ, setActivePhaseQ] = useState(null)  // for questions tab
  const [loading,      setLoading]      = useState(true)
  const [error,        setError]        = useState('')

  /* modals */
  const [phaseModal,   setPhaseModal]   = useState({ open: false, initial: null })
  const [groupModal,   setGroupModal]   = useState({ open: false, initial: null })
  const [questionModal,setQuestionModal]= useState({ open: false, initial: null })
  const [inviteModal,  setInviteModal]  = useState(false)
  const [confirmModal, setConfirmModal] = useState({ open: false, title: '', desc: '', danger: false, onConfirm: null })
  const [statusLoading,setStatusLoading]= useState(false)
  const [groupFilter,  setGroupFilter]  = useState(null)
  const [launchError,  setLaunchError]  = useState(null)  // array of strings | null

  /* ─── Load experiment + phases + groups + enrollments ─── */
  useEffect(() => {
    const cargarDatos = async () => {
      setLoading(true)
      setError('')
      try {
        const [expData, phasesData, groupsData, enrollData, invData] = await Promise.all([
          experimentsApi.getExperiment(id),
          phasesApi.getPhases(id),
          groupsApi.getGroups(id),
          enrollmentsApi.getEnrollments(id),
          getExperimentInvitations(id),
        ])
        setExp(expData)
        setPhases(phasesData)
        setGroups(groupsData)
        setEnrollments(enrollData?.content || [])
        setInvitations(invData || [])
        if (phasesData.length > 0) setActivePhaseQ(phasesData[0].id)
      } catch (error) {
        console.error('Error:', error)
        setError('Error cargando datos del experimento')
      } finally {
        setLoading(false)
      }
    }
    cargarDatos()
  }, [id])

  /* ─── Load questions for a phase ─── */
  const loadQuestions = useCallback(async (phaseId) => {
    try {
      const data = await questionsApi.getQuestions(phaseId)
      setQuestions(q => ({ ...q, [phaseId]: data }))
    } catch (error) {
      console.error('Error:', error)
    }
  }, [])

  useEffect(() => {
    if (activeTab === 'questions' && activePhaseQ && !questions[activePhaseQ]) {
      loadQuestions(activePhaseQ)
    }
  }, [activeTab, activePhaseQ, questions, loadQuestions])

  /* ─── Computed ─── */
  const totalQuestions = phases.reduce((s, p) => {
    const loaded = questions[p.id]
    return s + (loaded ? loaded.length : (p.questionCount || 0))
  }, 0)
  const currentQuestions = activePhaseQ ? (questions[activePhaseQ] || []) : []

  /* ─── Delete experiment ─── */
  const handleDeleteExperiment = () => {
    setConfirmModal({
      open: true, danger: true,
      title: 'Eliminar experimento',
      desc: `¿Eliminar "${exp.title}"? Esta acción no se puede deshacer. Se borrarán todas sus fases, grupos y preguntas.`,
      onConfirm: async () => {
        await experimentsApi.deleteExperiment(id)
        navigate('/dashboard')
      },
    })
  }

  /* ─── Launch validation ─── */
  const validarLanzamiento = () => {
    const errores = []
    const design  = exp?.designType
    const nFases  = phases.length
    const nGrupos = groups.length
    const nPregs  = phases.reduce((s, p) => s + (questions[p.id]?.length ?? p.questionCount ?? 0), 0)
    const fasesSinPreguntas = phases.filter(p => (questions[p.id]?.length ?? p.questionCount ?? 0) === 0)

    if (design === 'PRETEST_POSTTEST') {
      if (nFases !== 2)
        errores.push(`Este diseño necesita exactamente 2 fases (Pretest y Postest), y tiene ${nFases}.`)
    }

    if (design === 'BETWEEN_SUBJECTS' || design === 'MIXED_SUBJECTS') {
      if (nGrupos < 2)
        errores.push(`Faltan grupos: necesitas al menos 2 grupos (uno por condición experimental), y solo tiene ${nGrupos}.`)
      if (nFases < 1)
        errores.push('Falta al menos una fase con preguntas.')
    }

    if (design === 'FACTORIAL_2X2') {
      if (nGrupos !== 4)
        errores.push(`Configura el factorial 2×2: debe haber exactamente 4 celdas y hay ${nGrupos}.`)
      if (nFases < 1)
        errores.push('Falta al menos una fase con preguntas.')
    }

    if (design === 'LONGITUDINAL') {
      if (nFases < 2)
        errores.push(`Faltan fases: un diseño longitudinal necesita al menos 2 puntos temporales, y solo tiene ${nFases}.`)
      const fasesSinFecha = phases.filter(p => !p.startDate)
      if (fasesSinFecha.length > 0)
        errores.push(`${fasesSinFecha.length === phases.length ? 'Ninguna' : `${fasesSinFecha.length}`} fase${fasesSinFecha.length > 1 ? 's' : ''} tiene fecha de inicio configurada. Sin fechas no se controlan las ventanas temporales.`)
    }

    if (design === 'WITHIN_SUBJECTS') {
      if (nFases < 2)
        errores.push(`Faltan fases: cada condición experimental necesita su propia fase, y solo tienes ${nFases}.`)
    }

    if (design === 'CROSS_SECTIONAL') {
      if (nFases !== 1)
        errores.push(`Este diseño necesita exactamente 1 fase (una única medición), y tiene ${nFases}.`)
    }

    if (nPregs === 0)
      errores.push('Ninguna fase tiene preguntas configuradas. Los participantes no tendrían nada que responder.')
    else if (fasesSinPreguntas.length > 0)
      errores.push(`${fasesSinPreguntas.length === 1 ? 'La fase' : `${fasesSinPreguntas.length} fases`} "${fasesSinPreguntas.map(f => f.name).join('", "')}" no tiene${fasesSinPreguntas.length > 1 ? 'n' : ''} preguntas.`)

    return errores
  }

  /* ─── Status change ─── */
  const handleStatusChange = async (newStatus) => {
    if (newStatus === 'ACTIVE') {
      const errores = validarLanzamiento()
      if (errores.length > 0) {
        setLaunchError(errores)
        return
      }
    }
    setStatusLoading(true)
    try {
      const updated = await experimentsApi.patchExperimentStatus(id, newStatus)
      setExp(updated)
    } catch (error) {
      setLaunchError([error.message || 'No se pudo cambiar el estado.'])
    } finally {
      setStatusLoading(false)
    }
  }

  /* ─── Phases CRUD ─── */
  const savePhase = async (data) => {
    if (phaseModal.initial?.id) {
      const updatePayload = { ...data }
      if ((exp?.designType === 'BETWEEN_SUBJECTS' || exp?.designType === 'MIXED_SUBJECTS' || exp?.designType === 'FACTORIAL_2X2') && data.groupId === null) {
        updatePayload.clearGroup = true
        delete updatePayload.groupId
      }
      const updated = await phasesApi.updatePhase(id, phaseModal.initial.id, updatePayload)
      setPhases(ps => ps.map(p => p.id === updated.id ? updated : p))
    } else {
      const knownOrders = phases.map(p => Number(p.phaseOrder)).filter(Number.isFinite)
      const nextOrder = knownOrders.length > 0 ? Math.max(...knownOrders) + 1 : phases.length + 1
      const payload = { ...data, phaseOrder: data.phaseOrder ?? nextOrder }
      const created = await phasesApi.createPhase(id, payload)
      setPhases(ps => [...ps, created])
      setActivePhaseQ(created.id)
    }
  }

  const deletePhase = (phase) => {
    setConfirmModal({
      open: true, danger: true,
      title: 'Eliminar fase',
      desc: `¿Eliminar "${phase.name}"? Se borrarán también sus preguntas.`,
      onConfirm: async () => {
        await phasesApi.deletePhase(id, phase.id)
        setPhases(ps => ps.filter(p => p.id !== phase.id))
        setQuestions(q => { const next = {...q}; delete next[phase.id]; return next })
        if (activePhaseQ === phase.id) setActivePhaseQ(phases.find(p => p.id !== phase.id)?.id || null)
        setConfirmModal(c => ({ ...c, open: false }))
      },
    })
  }

  /* ─── Groups CRUD ─── */
  const saveGroup = async (data) => {
    if (groupModal.initial?.id) {
      const updated = await groupsApi.updateGroup(id, groupModal.initial.id, data)
      setGroups(gs => gs.map(g => g.id === updated.id ? updated : g))
    } else {
      const created = await groupsApi.createGroup(id, data)
      setGroups(gs => [...gs, created])
    }
  }

  const deleteGroup = (group) => {
    setConfirmModal({
      open: true, danger: true,
      title: 'Eliminar grupo',
      desc: `¿Eliminar "${group.name}"? Los participantes asignados quedaran sin grupo.`,
      onConfirm: async () => {
        await groupsApi.deleteGroup(id, group.id)
        setGroups(gs => gs.filter(g => g.id !== group.id))
        setConfirmModal(c => ({ ...c, open: false }))
      },
    })
  }

  /* ─── Questions CRUD ─── */
  const saveQuestion = async ({ phaseId, ...data }) => {
    if (questionModal.initial?.id) {
      const updated = await questionsApi.updateQuestion(phaseId, questionModal.initial.id, data)
      setQuestions(q => ({ ...q, [phaseId]: (q[phaseId] || []).map(x => x.id === updated.id ? updated : x) }))
    } else {
      const payload = { ...data, questionOrder: (questions[phaseId] || []).length + 1 }
      const created = await questionsApi.createQuestion(phaseId, payload)
      setQuestions(q => ({ ...q, [phaseId]: [...(q[phaseId] || []), created] }))
    }
  }

  const deleteQuestion = (phaseId, question) => {
    setConfirmModal({
      open: true, danger: true,
      title: 'Eliminar pregunta',
      desc: `¿Eliminar "${question.text}"?`,
      onConfirm: async () => {
        await questionsApi.deleteQuestion(phaseId, question.id)
        setQuestions(q => ({ ...q, [phaseId]: (q[phaseId] || []).filter(x => x.id !== question.id) }))
        setConfirmModal(c => ({ ...c, open: false }))
      },
    })
  }

  return {
    id, navigate,
    exp, phases, groups, setGroups, questions, enrollments, invitations,
    activeTab, setActiveTab, activePhaseQ, setActivePhaseQ,
    loading, error,
    phaseModal, setPhaseModal, groupModal, setGroupModal, questionModal, setQuestionModal,
    inviteModal, setInviteModal, confirmModal, setConfirmModal,
    statusLoading, groupFilter, setGroupFilter, launchError, setLaunchError,
    loadQuestions, totalQuestions, currentQuestions,
    handleDeleteExperiment, handleStatusChange,
    savePhase, deletePhase, saveGroup, deleteGroup, saveQuestion, deleteQuestion,
    setInvitations, setEnrollments,
  }
}
