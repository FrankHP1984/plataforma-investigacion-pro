import { describe, it, expect, vi, afterEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Questionnaire from './Questionnaire'
import * as enrollmentsApi from '../../api/enrollments'
import * as experimentsApi from '../../api/experiments'
import * as phasesApi from '../../api/phases'
import * as responsesApi from '../../api/responses'

vi.mock('../../api/enrollments')
vi.mock('../../api/experiments')
vi.mock('../../api/phases')
vi.mock('../../api/responses')
vi.mock('react-router-dom', async (importOriginal) => {
  const actual = await importOriginal()
  return { ...actual, useParams: () => ({ enrollmentId: '1' }) }
})

afterEach(() => vi.restoreAllMocks())

function renderQuestionnaire() {
  return render(
    <MemoryRouter>
      <Questionnaire />
    </MemoryRouter>
  )
}

describe('Questionnaire', () => {
  it('muestra la pantalla de espera cuando el experimento aun no ha comenzado', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'DRAFT', consentText: null, startDate: '2099-01-01T00:00:00', title: 'Estudio X',
    })

    renderQuestionnaire()

    expect(await screen.findByText(/estudio aún no ha comenzado/i)).toBeInTheDocument()
  })

  it('muestra la pantalla de consentimiento y habilita el boton solo al marcarlo', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: null })
    experimentsApi.getExperiment.mockResolvedValue({
      designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: 'Acepta participar en el estudio.',
    })

    renderQuestionnaire()

    const boton = await screen.findByRole('button', { name: /acepto y continúo/i })
    expect(boton).toBeDisabled()

    const user = userEvent.setup()
    await user.click(screen.getByLabelText(/he leído el consentimiento informado/i))

    expect(boton).toBeEnabled()
  })

  it('permite responder una pregunta MULTIPLE_CHOICE por teclado y avanzar', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({ designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: null })
    phasesApi.getPhases.mockResolvedValue([{ id: 1, name: 'Unica', phaseOrder: 1, startDate: null }])
    responsesApi.getPhaseQuestions.mockResolvedValue([
      { id: 10, type: 'MULTIPLE_CHOICE', text: '¿Cuál prefieres?', options: ['Café', 'Té'] },
    ])
    responsesApi.getEnrollmentResponses.mockResolvedValue([])

    renderQuestionnaire()

    const opciones = await screen.findAllByRole('radio')
    expect(opciones).toHaveLength(2)

    const user = userEvent.setup()
    await user.click(opciones[0])

    expect(opciones[0]).toHaveAttribute('aria-checked', 'true')
    expect(screen.getByRole('button', { name: /finalizar/i })).toBeEnabled()
  })

  it('los puntos de progreso son botones accesibles que navegan entre preguntas', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'ACTIVE', experimentId: 1, consentSignedAt: '2020-01-01' })
    experimentsApi.getExperiment.mockResolvedValue({ designType: 'CROSS_SECTIONAL', status: 'ACTIVE', consentText: null })
    phasesApi.getPhases.mockResolvedValue([{ id: 1, name: 'Unica', phaseOrder: 1, startDate: null }])
    responsesApi.getPhaseQuestions.mockResolvedValue([
      { id: 10, type: 'TEXT', text: 'Pregunta 1' },
      { id: 11, type: 'TEXT', text: 'Pregunta 2' },
    ])
    responsesApi.getEnrollmentResponses.mockResolvedValue([])

    renderQuestionnaire()

    await screen.findByText('Pregunta 1')
    const puntos = screen.getAllByLabelText(/ir a la pregunta/i)
    expect(puntos).toHaveLength(2)

    const user = userEvent.setup()
    await user.click(puntos[1])

    expect(await screen.findByText('Pregunta 2')).toBeInTheDocument()
  })

  it('muestra la pantalla de completado cuando no quedan fases pendientes', async () => {
    enrollmentsApi.getEnrollment.mockResolvedValue({ status: 'COMPLETED', experimentId: 1 })

    renderQuestionnaire()

    expect(await screen.findByText(/cuestionario completado/i)).toBeInTheDocument()
  })
})
