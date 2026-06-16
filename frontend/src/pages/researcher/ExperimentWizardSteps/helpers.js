export const DESIGN_LABELS = {
  PRETEST_POSTTEST:  'Pretest–Postest',
  BETWEEN_SUBJECTS: 'Entre sujetos',
  LONGITUDINAL:     'Longitudinal',
  WITHIN_SUBJECTS:  'Intra sujeto',
  CROSS_SECTIONAL:  'Transversal',
}

export const DESIGN_OPTIONS = [
  { id: 'PRETEST_POSTTEST',  name: 'Pretest–Postest',  desc: 'Medicion antes y despues en los mismos sujetos.', color: '#6C4DE6' },
  { id: 'BETWEEN_SUBJECTS', name: 'Entre sujetos',    desc: 'Grupos diferentes reciben distintas condiciones.', color: '#00D4AA' },
  { id: 'LONGITUDINAL',     name: 'Longitudinal',     desc: 'Seguimiento en multiples momentos temporales.',   color: '#60A5FA' },
  { id: 'WITHIN_SUBJECTS',  name: 'Intra sujeto',     desc: 'Los mismos sujetos pasan por todas las condiciones.', color: '#F472B6' },
  { id: 'CROSS_SECTIONAL',  name: 'Transversal',      desc: 'Una sola medicion en un momento puntual.',        color: '#FB923C' },
]

export const DESIGN_TIPS = {
  PRETEST_POSTTEST: 'Se recomiendan al menos 2 fases: una de medicion inicial (pretest) y otra final (postest).',
  BETWEEN_SUBJECTS: 'Cada fase puede asignarse a un grupo concreto. Tambien puedes crear fases comunes para todos.',
  LONGITUDINAL:     'Crea una fase por cada momento del seguimiento. Las fechas ayudan a saber cuando responder.',
  WITHIN_SUBJECTS:  'Cada fase es una condicion distinta. Todos los participantes las cursaran en orden.',
  CROSS_SECTIONAL:  'Con una sola fase suele ser suficiente. Si añades mas, deben tener sentido en una medicion puntual.',
}

export const Q_TYPE_LABELS = {
  NUMBER: 'Numerica', SCALE: 'Escala', TEXT: 'Texto',
  BOOLEAN: 'Si / No', MULTIPLE_CHOICE: 'Multiple',
}

export function fmtDate(d) {
  if (!d) return '—'
  return new Date(d).toLocaleString('es-ES', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })
}
