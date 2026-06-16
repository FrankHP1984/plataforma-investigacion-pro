import { useState, useEffect, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import * as experimentsApi from '../api/experiments'
import * as phasesApi      from '../api/phases'
import * as groupsApi      from '../api/groups'
import * as questionsApi   from '../api/questions'
import { isRequired, isDateRangeValid } from '../utils/validation'

const DESIGN_RULES = {
  PRETEST_POSTTEST: { minFases: 2, hintFases: 'Se recomiendan al menos 2 fases (pretest y postest)' },
  BETWEEN_SUBJECTS: { minFases: 2, hintFases: 'Se recomiendan al menos 2 fases' },
  LONGITUDINAL:     { minFases: 2, hintFases: 'Se recomiendan al menos 2 momentos temporales' },
  WITHIN_SUBJECTS:  { minFases: 2, hintFases: 'Cada condicion necesita su propia fase' },
  CROSS_SECTIONAL:  { minFases: 1, hintFases: 'Con una fase es suficiente para este diseno' },
}

function toDatetimeLocal(dt) {
  if (!dt) return ''
  return dt.slice(0, 16)
}

function toISODateTime(dt) {
  if (!dt) return null
  if (dt.length === 16) return dt + ':00'
  return dt
}

// Toda la lógica de estado, carga y CRUD del asistente de creación de experimentos.
// Los componentes de paso (steps/Step*.jsx) solo reciben este objeto y renderizan.
export function useExperimentWizard(id) {
  const navigate = useNavigate()

  const [step,      setStep]      = useState(1)
  const [saving,    setSaving]    = useState(false)
  const [loading,   setLoading]   = useState(true)
  const [error,     setError]     = useState('')   // error de carga (página completa)
  const [formError, setFormError] = useState('')   // error de validación inline

  const [basic, setBasic] = useState({
    title: '', description: '', design: 'PRETEST_POSTTEST',
    startDate: '', endDate: '',
    consentText: '', debriefingText: '',
  })
  const [phases,        setPhases]        = useState([])
  const [groups,        setGroups]        = useState([])
  const [questions,     setQuestions]     = useState({})
  const [activePhaseTab, setActivePhaseTab] = useState(null)

  const [phaseModal,    setPhaseModal]    = useState({ open: false, editing: null })
  const [groupModal,    setGroupModal]    = useState({ open: false, editing: null })
  const [questionModal, setQuestionModal] = useState({ open: false })
  const [dateError,     setDateError]     = useState('')

  useEffect(() => {
    const load = async () => {
      try {
        const [exp, phasesData, groupsData] = await Promise.all([
          experimentsApi.getExperiment(id),
          phasesApi.getPhases(id),
          groupsApi.getGroups(id),
        ])
        setBasic({
          title:          exp.title || '',
          description:    exp.description || '',
          design:         exp.designType || exp.design || 'PRETEST_POSTTEST',
          startDate:      toDatetimeLocal(exp.startDate),
          endDate:        toDatetimeLocal(exp.endDate),
          consentText:    exp.consentText    || '',
          debriefingText: exp.debriefingText || '',
        })
        setPhases(phasesData)
        setGroups(groupsData)
        if (phasesData.length > 0) setActivePhaseTab(phasesData[0].id)

        const qMap = {}
        await Promise.all(phasesData.map(async p => {
          try { qMap[p.id] = await questionsApi.getQuestions(p.id) }
          catch { qMap[p.id] = [] }
        }))
        setQuestions(qMap)
      } catch (err) {
        setError(err.message || 'Error al cargar el experimento')
      } finally {
        setLoading(false)
      }
    }
    load()
  }, [id])

  const totalQuestions = Object.values(questions).reduce((a, b) => a + b.length, 0)
  const reglasFases    = DESIGN_RULES[basic.design] || { minFases: 2, hintFases: 'Se recomiendan al menos 2 fases' }
  const fasesOk        = phases.length >= reglasFases.minFases
  const hintFases      = fasesOk ? '' : reglasFases.hintFases

  const stateForSubs = { basic, phases, groups, questions }
  const getStepState = (n) => {
    if (n < step)  return 'done'
    if (n === step) return 'active'
    return 'pending'
  }

  const validateBasic = () => {
    const titleError = isRequired(basic.title, 'El título del experimento')
    if (titleError) {
      setFormError(titleError)
      return false
    }
    const dateRangeError = isDateRangeValid(basic.startDate, basic.endDate)
    if (dateRangeError) {
      setDateError(dateRangeError)
      return false
    }
    setFormError('')
    return true
  }

  const saveBasic = useCallback(async () => {
    setSaving(true)
    try {
      await experimentsApi.updateExperiment(id, {
        title:          basic.title,
        description:    basic.description,
        designType:     basic.design,
        startDate:      toISODateTime(basic.startDate),
        endDate:        toISODateTime(basic.endDate),
        consentText:    basic.consentText    || null,
        debriefingText: basic.debriefingText || null,
      })
    } catch (err) {
      setFormError(err.message || 'Error al guardar los datos básicos')
      throw err
    }
    finally { setSaving(false) }
  }, [id, basic])

  /* ── phase CRUD ── */
  const openPhaseModal = (editing = null) => setPhaseModal({ open: true, editing })

  const savePhase = async (data) => {
    if (phaseModal.editing) {
      const updated = await phasesApi.updatePhase(id, phaseModal.editing.id, data)
      setPhases(ps => ps.map(p => p.id === updated.id ? updated : p))
    } else {
      const created = await phasesApi.createPhase(id, { ...data, phaseOrder: phases.length + 1 })
      setPhases(ps => [...ps, created])
      setQuestions(q => ({ ...q, [created.id]: [] }))
      setActivePhaseTab(created.id)
    }
  }

  const deletePhase = async (phaseId) => {
    if (!window.confirm('¿Eliminar esta fase? Se borraran sus preguntas.')) return
    try {
      await phasesApi.deletePhase(id, phaseId)
      setPhases(ps => ps.filter(p => p.id !== phaseId))
      setQuestions(q => { const n = {...q}; delete n[phaseId]; return n })
      if (activePhaseTab === phaseId) {
        const remaining = phases.filter(p => p.id !== phaseId)
        setActivePhaseTab(remaining[0]?.id || null)
      }
    } catch (err) { alert(err.message) }
  }

  /* ── group CRUD ── */
  const openGroupModal = (editing = null) => setGroupModal({ open: true, editing })

  const saveGroup = async (data) => {
    if (groupModal.editing) {
      const updated = await groupsApi.updateGroup(id, groupModal.editing.id, data)
      setGroups(gs => gs.map(g => g.id === updated.id ? updated : g))
    } else {
      const created = await groupsApi.createGroup(id, data)
      setGroups(gs => [...gs, created])
    }
  }

  const deleteGroup = async (groupId) => {
    if (!window.confirm('¿Eliminar este grupo?')) return
    try {
      await groupsApi.deleteGroup(id, groupId)
      setGroups(gs => gs.filter(g => g.id !== groupId))
    } catch (err) { alert(err.message) }
  }

  /* ── question CRUD ── */
  const openQuestionModal = () => setQuestionModal({ open: true })

  const saveQuestion = async ({ phaseId, ...data }) => {
    const payload = { ...data, questionOrder: (questions[phaseId] || []).length + 1 }
    const created = await questionsApi.createQuestion(phaseId, payload)
    setQuestions(q => ({ ...q, [phaseId]: [...(q[phaseId] || []), created] }))
  }

  const deleteQuestion = async (phaseId, qId) => {
    try {
      await questionsApi.deleteQuestion(phaseId, qId)
      setQuestions(q => ({ ...q, [phaseId]: (q[phaseId] || []).filter(x => x.id !== qId) }))
    } catch (err) { alert(err.message) }
  }

  /* ── nav ── */
  const goTo = (n) => { if (n >= 1 && n <= 5) setStep(n) }

  const handleNext = async () => {
    if (step === 1) {
      if (!validateBasic()) return
      try { await saveBasic() } catch { return }
    }
    if (step < 5) goTo(step + 1)
    else handleFinish()
  }

  const handleFinish = async () => {
    if (step === 1 && !validateBasic()) return
    setSaving(true)
    try {
      await saveBasic()
      navigate(`/experiments/${id}`)
    } catch { setSaving(false) }
  }

  const handleActivate = async () => {
    if (!validateBasic()) return
    setSaving(true)
    try {
      await saveBasic()
      await experimentsApi.patchExperimentStatus(id, 'ACTIVE')
      navigate(`/experiments/${id}`)
    } catch (err) {
      setFormError(err.message || 'No se pudo activar el experimento')
      setSaving(false)
    }
  }

  const currentPhaseQuestions = activePhaseTab ? (questions[activePhaseTab] || []) : []

  return {
    id, navigate,
    step, saving, loading, error, formError, dateError, setDateError,
    basic, setBasic, phases, groups, questions, activePhaseTab, setActivePhaseTab,
    phaseModal, setPhaseModal, groupModal, setGroupModal, questionModal, setQuestionModal,
    totalQuestions, fasesOk, hintFases, stateForSubs, getStepState, currentPhaseQuestions,
    openPhaseModal, savePhase, deletePhase,
    openGroupModal, saveGroup, deleteGroup,
    openQuestionModal, saveQuestion, deleteQuestion,
    goTo, handleNext, handleFinish, handleActivate,
  }
}
