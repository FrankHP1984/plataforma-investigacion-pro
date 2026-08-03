import { describe, it, expect } from 'vitest'
import { calcularRetencionPorOleada } from './helpers'

describe('calcularRetencionPorOleada', () => {
  const fases = [
    { id: 10, name: 'T1', phaseOrder: 1 },
    { id: 20, name: 'T2', phaseOrder: 2 },
    { id: 30, name: 'T3', phaseOrder: 3 },
  ]
  const preguntasPorFase = {
    10: [{ id: 100 }],
    20: [{ id: 200 }],
    30: [{ id: 300 }],
  }

  it('calcula el conteo y porcentaje de retención respecto a la primera oleada', () => {
    const responses = [
      { enrollmentId: 1, questionId: 100 },
      { enrollmentId: 2, questionId: 100 },
      { enrollmentId: 3, questionId: 100 },
      { enrollmentId: 4, questionId: 100 },
      { enrollmentId: 1, questionId: 200 },
      { enrollmentId: 2, questionId: 200 },
      { enrollmentId: 1, questionId: 300 },
    ]

    const resultado = calcularRetencionPorOleada(fases, preguntasPorFase, responses)

    expect(resultado).toEqual([
      { fase: fases[0], cuenta: 4, porcentaje: 100 },
      { fase: fases[1], cuenta: 2, porcentaje: 50 },
      { fase: fases[2], cuenta: 1, porcentaje: 25 },
    ])
  })

  it('cuenta un sujeto una sola vez por oleada aunque responda varias preguntas de esa fase', () => {
    const preguntas = { 10: [{ id: 100 }, { id: 101 }] }
    const responses = [
      { enrollmentId: 1, questionId: 100 },
      { enrollmentId: 1, questionId: 101 },
    ]

    const resultado = calcularRetencionPorOleada([fases[0]], preguntas, responses)

    expect(resultado).toEqual([{ fase: fases[0], cuenta: 1, porcentaje: 100 }])
  })

  it('ordena las fases por phaseOrder independientemente del orden de entrada', () => {
    const fasesDesordenadas = [fases[2], fases[0], fases[1]]
    const responses = [{ enrollmentId: 1, questionId: 100 }]

    const resultado = calcularRetencionPorOleada(fasesDesordenadas, preguntasPorFase, responses)

    expect(resultado.map(r => r.fase.id)).toEqual([10, 20, 30])
  })

  it('devuelve 0% sin división por cero cuando nadie respondió en la primera oleada', () => {
    const resultado = calcularRetencionPorOleada(fases, preguntasPorFase, [])

    expect(resultado).toEqual([
      { fase: fases[0], cuenta: 0, porcentaje: 0 },
      { fase: fases[1], cuenta: 0, porcentaje: 0 },
      { fase: fases[2], cuenta: 0, porcentaje: 0 },
    ])
  })

  it('devuelve un array vacío si no hay fases', () => {
    expect(calcularRetencionPorOleada([], {}, [])).toEqual([])
  })
})
