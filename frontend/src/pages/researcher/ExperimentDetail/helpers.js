export const STATUS_LABEL = { DRAFT: 'Borrador', ACTIVE: 'Activo', PAUSED: 'Pausado', FINISHED: 'Finalizado' }
export const STATUS_CSS   = { DRAFT: 'draft', ACTIVE: 'active', PAUSED: 'paused', FINISHED: 'finished' }

export const DESIGN_LABEL = {
  PRETEST_POSTTEST:  'Pretest–Postest',
  BETWEEN_SUBJECTS: 'Entre grupos',
  WITHIN_SUBJECTS:  'Intra sujeto',
  MIXED_SUBJECTS:   'Mixto entre/intra sujeto',
  FACTORIAL:        'Factorial',
  LONGITUDINAL:     'Longitudinal',
  CROSS_SECTIONAL:  'Transversal',
}

export const Q_TYPE_LABEL = {
  TEXT: 'Texto', NUMBER: 'Numerica', SCALE: 'Escala',
  MULTIPLE_CHOICE: 'Multiple', BOOLEAN: 'Si / No',
}
export const Q_TYPE_CSS = {
  TEXT: 'typeText', NUMBER: 'typeNumber', SCALE: 'typeScale',
  MULTIPLE_CHOICE: 'typeMultiple', BOOLEAN: 'typeBoolean',
}

export const ENROLL_STATUS_LABEL = { ACTIVE: 'Activo', PENDING: 'Pendiente', COMPLETED: 'Completado', WITHDRAWN: 'Retirado' }
export const ENROLL_STATUS_CSS   = { ACTIVE: 'eActive', PENDING: 'ePending', COMPLETED: 'eCompleted', WITHDRAWN: 'eWithdrawn' }

export const DESIGN_PHASE_DESC = {
  PRETEST_POSTTEST:  'Plantilla de medicion inicial y final para una cohorte sin brazos asignados.',
  BETWEEN_SUBJECTS:  'Brazos paralelos con fases comunes o por grupo; admite basal, post y seguimientos.',
  LONGITUDINAL:      'Plantilla de seguimiento temporal para una cohorte sin brazos asignados.',
  WITHIN_SUBJECTS:   'Todos los participantes pasan por todas las condiciones en orden.',
  MIXED_SUBJECTS:    'Brazos entre sujetos combinados con condiciones repetidas y contrabalanceadas.',
  FACTORIAL:         'De dos a cuatro factores entre sujetos, organizados en su producto cartesiano de celdas.',
  CROSS_SECTIONAL:   'Medicion en un unico momento. Requiere exactamente una fase.',
}

export function getPhaseBadge(designType, index) {
  if (designType === 'WITHIN_SUBJECTS') {
    const colores = ['#F472B6', '#6C4DE6', '#00D4AA', '#60A5FA', '#FB923C']
    const color = colores[index % colores.length]
    return { label: `Condicion ${index + 1}`, bg: color + '22', color: color }
  }
  if (designType === 'LONGITUDINAL') {
    return { label: `T${index + 1}`, bg: '#60A5FA22', color: '#60A5FA' }
  }
  if (designType === 'CROSS_SECTIONAL' && index === 0) {
    return { label: 'Medicion', bg: '#FB923C22', color: '#FB923C' }
  }
  return null
}

export function fmtDate(d) {
  if (!d) return '—'
  return new Date(d).toLocaleString('es-ES', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })
}

/* ─── Helpers para Longitudinal ─── */

// Devuelve el estado temporal de una fase basándose en la fecha actual
export function obtenerEstadoFase(phase) {
  if (!phase.startDate) {
    return 'sin-fecha'
  }

  const ahora = new Date()
  const inicio = new Date(phase.startDate)

  if (inicio > ahora) {
    return 'proxima'
  }

  if (phase.endDate) {
    const fin = new Date(phase.endDate)
    if (fin < ahora) {
      return 'pasada'
    }
  }

  return 'activa'
}

export const ESTADO_FASE_CONFIG = {
  activa:    { label: 'Ventana abierta', bg: '#00D4AA22', color: '#00D4AA' },
  proxima:   { label: 'Próxima',         bg: '#60A5FA22', color: '#60A5FA' },
  pasada:    { label: 'Cerrada',         bg: '#6B7A9922', color: '#6B7A99' },
  'sin-fecha': { label: null,            bg: null,        color: null      },
}

// Retención/abandono por oleada: cuántos sujetos han respondido al menos una pregunta de cada
// fase (oleada), y qué porcentaje representa eso respecto a la primera oleada. `questionsByPhase`
// es el mismo shape que el estado `questions` del hook ({ phaseId: [...] }); `responses` es la
// lista completa de ResponseDTO del experimento (con enrollmentId y questionId).
export function calcularRetencionPorOleada(phases, questionsByPhase, responses) {
  const fasesOrdenadas = [...phases].sort((a, b) => a.phaseOrder - b.phaseOrder)

  const faseDePregunta = {}
  for (const fase of fasesOrdenadas) {
    for (const pregunta of (questionsByPhase[fase.id] || [])) {
      faseDePregunta[pregunta.id] = fase.id
    }
  }

  const enrollmentsPorFase = {}
  for (const fase of fasesOrdenadas) enrollmentsPorFase[fase.id] = new Set()
  for (const r of responses) {
    const faseId = faseDePregunta[r.questionId]
    if (faseId != null) enrollmentsPorFase[faseId].add(r.enrollmentId)
  }

  const primerConteo = fasesOrdenadas.length > 0 ? enrollmentsPorFase[fasesOrdenadas[0].id].size : 0

  return fasesOrdenadas.map(fase => {
    const cuenta = enrollmentsPorFase[fase.id].size
    const porcentaje = primerConteo > 0 ? Math.round((cuenta / primerConteo) * 100) : 0
    return { fase, cuenta, porcentaje }
  })
}

/* ─── Helpers para Within-Subjects ─── */

// Convierte "3,1,2" en "Condicion B → Condicion A → Condicion C" usando los nombres de las fases
export function mostrarSecuencia(phaseSequence, phases) {
  if (!phaseSequence) {
    return '—'
  }

  const ids = phaseSequence.split(',').map(id => parseInt(id))
  const nombres = []

  for (const id of ids) {
    const fase = phases.find(p => p.id === id)
    if (fase) {
      nombres.push(fase.name)
    }
  }

  if (nombres.length === 0) {
    return '—'
  }

  return nombres.join(' → ')
}

/* ─── Helpers para Between-Subjects ─── */

// Calcula cuántos participantes tiene cada grupo y si están equilibrados
export function calcularDistribucion(grupos, enrollments) {
  const resultado = []
  const total = enrollments.length

  for (const g of grupos) {
    const cuenta = enrollments.filter(e => e.groupId === g.id).length
    let porcentaje = 0
    if (total > 0) {
      porcentaje = Math.round((cuenta / total) * 100)
    }
    resultado.push({ grupo: g, cuenta: cuenta, porcentaje: porcentaje })
  }

  return resultado
}

// Devuelve true si todos los grupos tienen diferencia de <= 1 participante entre ellos
export function gruposEquilibrados(grupos, enrollments) {
  if (grupos.length < 2) {
    return true
  }
  if (enrollments.length === 0) {
    return true
  }

  let minimo = Infinity
  let maximo = 0

  for (const g of grupos) {
    const cuenta = enrollments.filter(e => e.groupId === g.id).length
    if (cuenta < minimo) {
      minimo = cuenta
    }
    if (cuenta > maximo) {
      maximo = cuenta
    }
  }

  return (maximo - minimo) <= 1
}
