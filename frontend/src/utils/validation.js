// Funciones puras de validación reutilizadas por los formularios del frontend.
// Cada una devuelve un mensaje de error en español, o null si el valor es válido.

export function isRequired(value, fieldLabel = 'Este campo') {
  if (value === null || value === undefined || String(value).trim() === '') {
    return `${fieldLabel} es obligatorio`
  }
  return null
}

export function isSelected(value, message) {
  if (value === null || value === undefined || value === '') {
    return message
  }
  return null
}

// No es necesario que inicio y fin sean días distintos, pero sí debe haber un margen mínimo
// razonable entre ambos (mismo criterio que el backend, ver DateRangeValidator).
const MIN_GAP_MS = 60 * 60 * 1000

export function isDateRangeValid(startDate, endDate) {
  if (!startDate || !endDate) return null
  const diffMs = new Date(endDate) - new Date(startDate)
  if (diffMs < MIN_GAP_MS) {
    return 'La fecha de fin debe ser al menos 1 hora posterior a la de inicio'
  }
  return null
}

export function hasMinOptions(options, min = 2) {
  const validas = (options || []).filter(o => o && o.trim())
  if (validas.length < min) {
    return `Añade al menos ${min} opciones`
  }
  return null
}

export function isMinLength(value, min, fieldLabel = 'Este campo') {
  if (!value || value.length < min) {
    return `${fieldLabel} debe tener al menos ${min} caracteres`
  }
  return null
}

export function isChecked(value, message = 'Debes aceptar este apartado para continuar') {
  return value ? null : message
}

export function firstError(...errors) {
  for (const error of errors) {
    if (error) return error
  }
  return null
}
