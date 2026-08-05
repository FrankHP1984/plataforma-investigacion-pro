import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import AuditSection from './AuditSection'
import * as collaboratorsApi from '../../../../api/collaborators'

vi.mock('../../../../api/collaborators')

const evento = {
  id: 1,
  actorEmail: 'ana@ucm.es',
  action: 'COLLABORATOR_INVITED',
  targetLabel: 'nuevo@example.test',
  details: 'Rol ofrecido: COLLABORATOR',
  createdAt: '2026-08-04T10:30:00',
}

beforeEach(() => vi.clearAllMocks())
afterEach(() => vi.restoreAllMocks())

describe('AuditSection', () => {
  it('traduce la acción y muestra quién la hizo y sobre quién', async () => {
    collaboratorsApi.getAuditTrail.mockResolvedValue([evento])

    render(<AuditSection experimentId="9" />)

    expect(await screen.findByText(/invitó a un investigador/i)).toBeInTheDocument()
    expect(screen.getByText(/ana@ucm\.es · nuevo@example\.test/)).toBeInTheDocument()
    expect(screen.getByText('Rol ofrecido: COLLABORATOR')).toBeInTheDocument()
  })

  it('sin eventos muestra el estado vacío', async () => {
    collaboratorsApi.getAuditTrail.mockResolvedValue([])

    render(<AuditSection experimentId="9" />)

    expect(await screen.findByText(/sin cambios registrados/i)).toBeInTheDocument()
  })

  // El historial guarda el correo como texto justamente para sobrevivir al borrado de la cuenta.
  it('si el actor ya no existe, la entrada sigue siendo legible', async () => {
    collaboratorsApi.getAuditTrail.mockResolvedValue([{ ...evento, actorEmail: null }])

    render(<AuditSection experimentId="9" />)

    expect(await screen.findByText(/invitó a un investigador/i)).toBeInTheDocument()
    expect(screen.getByText(/usuario eliminado/i)).toBeInTheDocument()
  })

  it('una acción desconocida no rompe la vista', async () => {
    collaboratorsApi.getAuditTrail.mockResolvedValue([{ ...evento, action: 'ACCION_FUTURA' }])

    render(<AuditSection experimentId="9" />)

    expect(await screen.findByText('ACCION_FUTURA')).toBeInTheDocument()
  })

  it('si la API falla muestra el error', async () => {
    collaboratorsApi.getAuditTrail.mockRejectedValue(new Error('Fallo de red'))

    render(<AuditSection experimentId="9" />)

    expect(await screen.findByText('Fallo de red')).toBeInTheDocument()
  })
})
