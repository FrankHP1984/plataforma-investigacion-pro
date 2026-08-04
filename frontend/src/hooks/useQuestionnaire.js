import { useState, useEffect, useCallback, useMemo } from 'react'
import { getEnrollment, completeEnrollment, signConsent } from '../api/enrollments'
import { getExperiment } from '../api/experiments'
import { getPhases } from '../api/phases'
import { getPhaseQuestions, submitQuestionResponse, getEnrollmentResponses } from '../api/responses'
import { getEnrollmentEvents } from '../api/mixedDesigns'

// Toda la lógica de estado, carga y envío del cuestionario de un participante.
// Questionnaire.jsx solo recibe este objeto y renderiza.
export function useQuestionnaire(enrollmentId) {
  const [loading, setLoading] = useState(true)
  const [enrollment, setEnrollment] = useState(null)
  const [questions, setQuestions] = useState([])
  const [currentIndex, setCurrentIndex] = useState(0)
  const [answers, setAnswers] = useState({})
  const [completed, setCompleted] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)

  const [waitingFor, setWaitingFor] = useState(null)
  const [nextPhase, setNextPhase] = useState(null)
  const [designType, setDesignType] = useState(null)

  // Consentimiento
  const [mostrarConsentimiento, setMostrarConsentimiento] = useState(false)
  const [textoConsentimiento, setTextoConsentimiento] = useState('')
  const [consentLeido, setConsentLeido] = useState(false)
  const [firmandoConsentimiento, setFirmandoConsentimiento] = useState(false)

  // IDs de preguntas ya respondidas (no re-enviar al enviar formulario)
  const [yaRespondidas, setYaRespondidas] = useState(new Set())

  const [debriefingText, setDebriefingText] = useState('')

  const loadData = useCallback(async () => {
    try {
      setLoading(true)

      const enrollmentData = await getEnrollment(enrollmentId)
      setEnrollment(enrollmentData)

      if (enrollmentData.status === 'COMPLETED') {
        setCompleted(true)
        setLoading(false)
        return
      }

      const experimentData = await getExperiment(enrollmentData.experimentId)
      setDesignType(experimentData.designType)

      if (experimentData.debriefingText) {
        setDebriefingText(experimentData.debriefingText)
      }

      // Mostrar consentimiento si el experimento tiene texto y el participante no lo ha firmado
      if (experimentData.consentText && !enrollmentData.consentSignedAt) {
        setTextoConsentimiento(experimentData.consentText)
        setMostrarConsentimiento(true)
        setLoading(false)
        return
      }

      const now = new Date()

      // Si el investigador activó el experimento manualmente, eso prevalece sobre la fecha
      const experimentNotStarted =
        experimentData.status !== 'ACTIVE' &&
        experimentData.startDate &&
        new Date(experimentData.startDate) > now
      if (experimentNotStarted) {
        setWaitingFor({ reason: 'experiment', label: experimentData.title, startDate: experimentData.startDate })
        setLoading(false)
        return
      }

      const phases = await getPhases(enrollmentData.experimentId)
      const sorted = [...phases].sort((a, b) => a.phaseOrder - b.phaseOrder)

      if (experimentData.designType === 'MIXED_SUBJECTS') {
        const events = await getEnrollmentEvents(enrollmentId)
        const existing = await getEnrollmentResponses(enrollmentId)
        const answeredKeys = new Set(existing.map(r => r.studyEventId != null
          ? `${r.studyEventId}:${r.questionId}`
          : String(r.questionId)))
        setYaRespondidas(answeredKeys)
        let currentEvent = null
        let currentQuestions = []
        let currentEventIndex = -1
        for (let i = 0; i < events.length; i++) {
          const event = events[i]
          const eventQuestions = await getPhaseQuestions(event.phaseId)
          const incomplete = eventQuestions.some(q => !answeredKeys.has(`${event.studyEventId}:${q.id}`))
          if (incomplete) {
            currentEvent = event
            currentQuestions = eventQuestions
            currentEventIndex = i
            break
          }
        }
        if (!currentEvent) {
          await completeEnrollment(enrollmentId).catch(() => {})
          setCompleted(true)
          setLoading(false)
          return
        }
        if (currentEvent.startDate && new Date(currentEvent.startDate) > now) {
          setWaitingFor({ reason: 'phase', label: currentEvent.phaseName, startDate: currentEvent.startDate })
          setLoading(false)
          return
        }
        const following = events[currentEventIndex + 1]
        if (following) setNextPhase({ name: `${following.phaseName} / ${following.conditionName}`, startDate: following.startDate })
        setQuestions(currentQuestions.map(q => ({
          ...q,
          responseKey: `${currentEvent.studyEventId}:${q.id}`,
          studyEventId: currentEvent.studyEventId,
          phaseName: currentEvent.phaseName,
          conditionName: currentEvent.conditionName,
        })))
        setLoading(false)
        return
      }

      // Para WITHIN_SUBJECTS reordenamos las fases segun la secuencia asignada al participante
      let fasesOrdenadas = sorted
      if (experimentData.designType === 'WITHIN_SUBJECTS' && enrollmentData.phaseSequence) {
        const secuenciaIds = enrollmentData.phaseSequence.split(',').map(id => parseInt(id))
        const fasesReordenadas = []

        for (const phaseId of secuenciaIds) {
          const fase = sorted.find(p => p.id === phaseId)
          if (fase) {
            fasesReordenadas.push(fase)
          }
        }

        // Si hay fases que no estan en la secuencia (por ejemplo recien creadas), las annadimos al final
        for (const fase of sorted) {
          const estaIncluida = fasesReordenadas.some(f => f.id === fase.id)
          if (!estaIncluida) {
            fasesReordenadas.push(fase)
          }
        }

        fasesOrdenadas = fasesReordenadas
      }

      // Para BETWEEN_SUBJECTS filtramos por grupo del participante:
      // solo vemos fases sin grupo asignado (comunes) o las del propio grupo
      const participantPhases = fasesOrdenadas.filter(phase => {
        if (experimentData.designType !== 'BETWEEN_SUBJECTS' && experimentData.designType !== 'FACTORIAL_2X2') return true
        if (phase.groupId === null || phase.groupId === undefined) return true
        return phase.groupId === enrollmentData.groupId
      })

      // ─── PRETEST_POSTTEST y LONGITUDINAL: mostrar solo la primera fase sin completar ───
      if (experimentData.designType === 'PRETEST_POSTTEST' || experimentData.designType === 'LONGITUDINAL') {
        const respuestasExistentes = await getEnrollmentResponses(enrollmentId)
        const idsRespondidos = new Set(respuestasExistentes.map(r => r.questionId))
        setYaRespondidas(idsRespondidos)

        let faseActual = null
        let indiceFaseActual = -1

        for (let i = 0; i < participantPhases.length; i++) {
          const fase = participantPhases[i]
          const preguntasFase = await getPhaseQuestions(fase.id)

          if (!preguntasFase || preguntasFase.length === 0) {
            continue
          }

          let todasRespondidas = true
          for (const pregunta of preguntasFase) {
            if (!idsRespondidos.has(pregunta.id)) {
              todasRespondidas = false
              break
            }
          }

          if (!todasRespondidas) {
            // Verificar si la fase ya ha comenzado (si tiene startDate)
            if (fase.startDate) {
              const faseStart = new Date(fase.startDate)
              if (faseStart > now) {
                // La fase aún no ha comenzado, mostrar pantalla de espera
                setWaitingFor({ reason: 'phase', label: fase.name, startDate: fase.startDate })
                setLoading(false)
                return
              }
            }

            faseActual = fase
            indiceFaseActual = i
            break
          }
        }

        if (faseActual === null) {
          await completeEnrollment(enrollmentId).catch(() => {})
          setCompleted(true)
          setLoading(false)
          return
        }

        if (indiceFaseActual + 1 < participantPhases.length) {
          setNextPhase(participantPhases[indiceFaseActual + 1])
        }

        const preguntasFaseActual = await getPhaseQuestions(faseActual.id)
        const allQuestions = preguntasFaseActual.map(q => ({ ...q, phaseName: faseActual.name }))
        setQuestions(allQuestions)
        setLoading(false)
        return
      }

      const activePhasesNow = participantPhases.filter(phase => {
        if (!phase.startDate) return true
        const start = new Date(phase.startDate)
        if (start > now) return false
        if (phase.endDate && new Date(phase.endDate) < now) return false
        return true
      })

      const futurePhasesAhead = participantPhases.filter(phase =>
        phase.startDate && new Date(phase.startDate) > now
      )

      if (activePhasesNow.length === 0 && futurePhasesAhead.length > 0) {
        const next = futurePhasesAhead[0]
        setWaitingFor({ reason: 'phase', label: next.name, startDate: next.startDate })
        setLoading(false)
        return
      }

      // Todas las fases han terminado
      if (activePhasesNow.length === 0 && futurePhasesAhead.length === 0) {
        await completeEnrollment(enrollmentId).catch(() => {})
        setCompleted(true)
        setLoading(false)
        return
      }

      if (futurePhasesAhead.length > 0) {
        setNextPhase(futurePhasesAhead[0])
      }

      const allQuestions = []
      for (const phase of activePhasesNow) {
        const phaseQuestions = await getPhaseQuestions(phase.id)
        if (phaseQuestions && phaseQuestions.length > 0) {
          phaseQuestions.forEach(q => allQuestions.push({ ...q, phaseName: phase.name }))
        }
      }

      // Cargar respuestas ya enviadas para no re-enviarlas (respuestas son inmutables)
      const respExistentes = await getEnrollmentResponses(enrollmentId)
      setYaRespondidas(new Set(respExistentes.map(r => r.questionId)))

      setQuestions(allQuestions)
      setLoading(false)
    } catch (error) {
      console.error('Error cargando cuestionario:', error)
      setError('Error al cargar las preguntas')
      setLoading(false)
    }
  }, [enrollmentId])

  useEffect(() => {
    if (enrollmentId) {
      loadData()
    }
  }, [enrollmentId, loadData])

  const currentQuestion = useMemo(() => questions[currentIndex], [questions, currentIndex])
  const progress = useMemo(
    () => (questions.length > 0 ? ((currentIndex + 1) / questions.length) * 100 : 0),
    [questions.length, currentIndex]
  )

  const answerKey = question => question?.responseKey || String(question?.id)

  const handleAnswer = (value) => {
    setAnswers({ ...answers, [answerKey(currentQuestion)]: value })
  }

  const handlePrevious = () => {
    if (currentIndex > 0) {
      setCurrentIndex(currentIndex - 1)
    }
  }

  const handleSubmit = useCallback(async () => {
    setSubmitting(true)
    setError(null)
    try {
      for (const [responseKey, value] of Object.entries(answers)) {
        const questionId = parseInt(responseKey.includes(':') ? responseKey.split(':')[1] : responseKey)
        // Si ya fue respondida antes, saltamos (las respuestas son inmutables)
        if (yaRespondidas.has(responseKey) || yaRespondidas.has(questionId)) {
          continue
        }
        const question = questions.find(q => answerKey(q) === responseKey)
        const payload = { questionId }
        if (question?.studyEventId != null) payload.studyEventId = question.studyEventId
        if (question?.type === 'BOOLEAN') {
          payload.booleanValue = Boolean(value)
        } else if (question?.type === 'NUMBER' || question?.type === 'SCALE') {
          payload.numericValue = parseInt(value)
        } else {
          payload.textValue = String(value)
        }
        await submitQuestionResponse(enrollmentId, payload)
      }

      if (designType === 'MIXED_SUBJECTS' && nextPhase) {
        setAnswers({})
        setCurrentIndex(0)
        setSubmitting(false)
        await loadData()
        return
      }
      if (!nextPhase) {
        await completeEnrollment(enrollmentId).catch(() => {})
      }
      setCompleted(true)
    } catch (error) {
      console.error('Error enviando respuestas:', error)
      setError('No se pudieron enviar las respuestas')
      setSubmitting(false)
    }
  }, [answers, yaRespondidas, questions, nextPhase, enrollmentId, designType, loadData])

  const handleNext = async () => {
    if (currentIndex < questions.length - 1) {
      setCurrentIndex(currentIndex + 1)
    } else {
      await handleSubmit()
    }
  }

  const handleAceptarConsentimiento = async () => {
    setFirmandoConsentimiento(true)
    try {
      await signConsent(enrollmentId)
      setMostrarConsentimiento(false)
    } catch (e) {
      console.error('Error al firmar consentimiento:', e)
      setFirmandoConsentimiento(false)
    }
  }

  const getTypeBadgeClass = (type, styles) => {
    const typeMap = {
      NUMBER: styles.typeNumber,
      SCALE: styles.typeScale,
      TEXT: styles.typeText,
      BOOLEAN: styles.typeBoolean,
      MULTIPLE_CHOICE: styles.typeMultiple,
    }
    return typeMap[type] || styles.typeText
  }

  const getTypeLabel = (type) => {
    const labels = {
      NUMBER: 'Numérica',
      SCALE: 'Escala',
      TEXT: 'Texto',
      BOOLEAN: 'Sí/No',
      MULTIPLE_CHOICE: 'Opción múltiple',
    }
    return labels[type] || type
  }

  return {
    loading, enrollment, questions, currentIndex, setCurrentIndex, answers,
    completed, submitting, error,
    waitingFor, nextPhase, designType,
    mostrarConsentimiento, textoConsentimiento, consentLeido, setConsentLeido, firmandoConsentimiento,
    debriefingText,
    currentQuestion, progress,
    handleAnswer, handleNext, handlePrevious, handleAceptarConsentimiento,
    getTypeBadgeClass, getTypeLabel,
  }
}
