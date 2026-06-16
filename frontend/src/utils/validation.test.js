import { describe, it, expect } from 'vitest'
import {
  isRequired, isSelected, isDateRangeValid, hasMinOptions,
  isMinLength, isChecked, firstError,
} from './validation'

describe('isRequired', () => {
  it('devuelve mensaje con el campo dado cuando el valor está vacío', () => {
    expect(isRequired('', 'El título')).toBe('El título es obligatorio')
  })

  it('devuelve mensaje cuando el valor es solo espacios', () => {
    expect(isRequired('   ', 'El nombre')).toBe('El nombre es obligatorio')
  })

  it('devuelve mensaje cuando el valor es null o undefined', () => {
    expect(isRequired(null)).toBe('Este campo es obligatorio')
    expect(isRequired(undefined)).toBe('Este campo es obligatorio')
  })

  it('usa la etiqueta por defecto si no se especifica', () => {
    expect(isRequired('')).toBe('Este campo es obligatorio')
  })

  it('devuelve null cuando el valor es válido', () => {
    expect(isRequired('Mi experimento', 'El título')).toBeNull()
  })

  it('acepta valores numéricos no vacíos (p.ej. 0 no debería tratarse como vacío salvo string vacío)', () => {
    expect(isRequired(0, 'Cantidad')).toBeNull()
  })
})

describe('isSelected', () => {
  it('devuelve el mensaje dado cuando no hay valor seleccionado', () => {
    expect(isSelected('', 'Selecciona una fase')).toBe('Selecciona una fase')
    expect(isSelected(null, 'Selecciona una fase')).toBe('Selecciona una fase')
    expect(isSelected(undefined, 'Selecciona una fase')).toBe('Selecciona una fase')
  })

  it('devuelve null cuando hay un valor seleccionado', () => {
    expect(isSelected('phase-1', 'Selecciona una fase')).toBeNull()
    expect(isSelected(42, 'Selecciona una fase')).toBeNull()
  })
})

describe('isDateRangeValid', () => {
  it('devuelve null si falta cualquiera de las dos fechas', () => {
    expect(isDateRangeValid('', '2026-06-16T10:00')).toBeNull()
    expect(isDateRangeValid('2026-06-16T10:00', '')).toBeNull()
    expect(isDateRangeValid(null, null)).toBeNull()
  })

  it('rechaza cuando la fecha de fin es anterior a la de inicio', () => {
    expect(isDateRangeValid('2026-06-16T10:00', '2026-06-16T09:00'))
      .toBe('La fecha de fin debe ser al menos 1 hora posterior a la de inicio')
  })

  it('rechaza cuando las fechas son iguales', () => {
    expect(isDateRangeValid('2026-06-16T10:00', '2026-06-16T10:00'))
      .toBe('La fecha de fin debe ser al menos 1 hora posterior a la de inicio')
  })

  it('rechaza cuando la diferencia es menor de 1 hora (p.ej. 30 minutos)', () => {
    expect(isDateRangeValid('2026-06-16T10:00', '2026-06-16T10:30'))
      .toBe('La fecha de fin debe ser al menos 1 hora posterior a la de inicio')
  })

  it('acepta cuando la diferencia es exactamente 1 hora', () => {
    expect(isDateRangeValid('2026-06-16T10:00', '2026-06-16T11:00')).toBeNull()
  })

  it('acepta fechas el mismo día con varias horas de diferencia (no exige días distintos)', () => {
    expect(isDateRangeValid('2026-06-16T09:00', '2026-06-16T15:00')).toBeNull()
  })

  it('acepta fechas en días distintos', () => {
    expect(isDateRangeValid('2026-06-16T10:00', '2026-06-20T10:00')).toBeNull()
  })
})

describe('hasMinOptions', () => {
  it('rechaza cuando hay menos opciones que el mínimo (por defecto 2)', () => {
    expect(hasMinOptions(['Solo una'])).toBe('Añade al menos 2 opciones')
  })

  it('rechaza cuando no hay opciones en absoluto', () => {
    expect(hasMinOptions(null)).toBe('Añade al menos 2 opciones')
    expect(hasMinOptions([])).toBe('Añade al menos 2 opciones')
  })

  it('ignora opciones en blanco al contar', () => {
    expect(hasMinOptions(['A', '  ', 'B'])).toBeNull()
    expect(hasMinOptions(['A', '   '])).toBe('Añade al menos 2 opciones')
  })

  it('acepta exactamente el mínimo', () => {
    expect(hasMinOptions(['A', 'B'])).toBeNull()
  })

  it('respeta un mínimo distinto al por defecto', () => {
    expect(hasMinOptions(['A', 'B'], 3)).toBe('Añade al menos 3 opciones')
    expect(hasMinOptions(['A', 'B', 'C'], 3)).toBeNull()
  })
})

describe('isMinLength', () => {
  it('rechaza cuando el valor es más corto que el mínimo', () => {
    expect(isMinLength('12345', 6, 'La contraseña')).toBe('La contraseña debe tener al menos 6 caracteres')
  })

  it('rechaza cuando el valor está vacío o no definido', () => {
    expect(isMinLength('', 6, 'La contraseña')).toBe('La contraseña debe tener al menos 6 caracteres')
    expect(isMinLength(undefined, 6, 'La contraseña')).toBe('La contraseña debe tener al menos 6 caracteres')
  })

  it('acepta cuando el valor tiene exactamente el mínimo de caracteres', () => {
    expect(isMinLength('123456', 6, 'La contraseña')).toBeNull()
  })

  it('acepta cuando el valor es más largo que el mínimo', () => {
    expect(isMinLength('una-contraseña-larga', 6, 'La contraseña')).toBeNull()
  })

  it('usa la etiqueta por defecto si no se especifica', () => {
    expect(isMinLength('ab', 3)).toBe('Este campo debe tener al menos 3 caracteres')
  })
})

describe('isChecked', () => {
  it('devuelve el mensaje por defecto cuando no está marcado', () => {
    expect(isChecked(false)).toBe('Debes aceptar este apartado para continuar')
  })

  it('devuelve un mensaje personalizado cuando se especifica', () => {
    expect(isChecked(false, 'Debes aceptar los términos')).toBe('Debes aceptar los términos')
  })

  it('devuelve null cuando está marcado', () => {
    expect(isChecked(true)).toBeNull()
  })
})

describe('firstError', () => {
  it('devuelve null si no hay ningún error', () => {
    expect(firstError(null, null, null)).toBeNull()
    expect(firstError()).toBeNull()
  })

  it('devuelve el primer error no nulo, ignorando los posteriores', () => {
    expect(firstError(null, 'Segundo error', 'Tercer error')).toBe('Segundo error')
  })

  it('devuelve el primer error aunque sea el único', () => {
    expect(firstError('Único error')).toBe('Único error')
  })

  it('funciona combinando llamadas reales a otras validaciones (como se usa en los formularios)', () => {
    const error = firstError(
      isRequired('', 'El nombre'),
      isDateRangeValid('2026-06-16T10:00', '2026-06-16T09:00'),
    )
    expect(error).toBe('El nombre es obligatorio')
  })
})
