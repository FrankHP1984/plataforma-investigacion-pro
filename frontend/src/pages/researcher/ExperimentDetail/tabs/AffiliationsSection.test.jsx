import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import AffiliationsSection from './AffiliationsSection'
import * as affiliationsApi from '../../../../api/affiliations'
import * as organizationsApi from '../../../../api/organizations'

vi.mock('../../../../api/affiliations')
vi.mock('../../../../api/organizations')

const pendiente = {
  id: 4,
  experimentId: 9,
  organizationId: 50,
  organizationName: 'Universidad Complutense de Madrid',
  organizationVerified: true,
  organizationHasAdmin: true,
  status: 'PENDING_APPROVAL',
  requestedByEmail: 'ana@ucm.es',
  requestedAt: '2026-08-01T10:00:00',
  decidedAt: null,
}

beforeEach(() => vi.clearAllMocks())
afterEach(() => vi.restoreAllMocks())

describe('AffiliationsSection', () => {
  it('muestra la afiliación con su estado', async () => {
    affiliationsApi.getExperimentAffiliations.mockResolvedValue([pendiente])

    render(<AffiliationsSection experimentId="9" soyPi />)

    expect(await screen.findByText('Universidad Complutense de Madrid')).toBeInTheDocument()
    expect(screen.getByText('Pendiente de aprobación')).toBeInTheDocument()
  })

  it('sin afiliaciones muestra el estado vacío', async () => {
    affiliationsApi.getExperimentAffiliations.mockResolvedValue([])

    render(<AffiliationsSection experimentId="9" soyPi />)

    expect(await screen.findByText(/sin afiliación institucional/i)).toBeInTheDocument()
  })

  // Caso de la organización precargada desde ROR que nadie ha reclamado: la solicitud puede
  // quedarse pendiente para siempre y el investigador merece saberlo.
  it('avisa cuando la organización no tiene administrador que pueda resolver', async () => {
    affiliationsApi.getExperimentAffiliations.mockResolvedValue([
      { ...pendiente, organizationHasAdmin: false },
    ])

    render(<AffiliationsSection experimentId="9" soyPi />)

    expect(await screen.findByText(/todavía no tiene ningún administrador/i)).toBeInTheDocument()
  })

  it('no avisa de falta de administrador si la organización sí lo tiene', async () => {
    affiliationsApi.getExperimentAffiliations.mockResolvedValue([pendiente])

    render(<AffiliationsSection experimentId="9" soyPi />)

    await screen.findByText('Universidad Complutense de Madrid')
    expect(screen.queryByText(/todavía no tiene ningún administrador/i)).not.toBeInTheDocument()
  })

  // El backend responde 403 a quien no es PI; la interfaz no debe ofrecer la acción.
  it('quien no es investigador principal no puede afiliar', async () => {
    affiliationsApi.getExperimentAffiliations.mockResolvedValue([pendiente])

    render(<AffiliationsSection experimentId="9" soyPi={false} />)

    await screen.findByText('Universidad Complutense de Madrid')
    expect(screen.queryByRole('button', { name: /afiliar a una organización/i })).not.toBeInTheDocument()
  })

  it('el investigador principal puede solicitar la afiliación desde el catálogo', async () => {
    affiliationsApi.getExperimentAffiliations.mockResolvedValue([])
    organizationsApi.searchOrganizations.mockResolvedValue({
      content: [{ id: 50, name: 'Universidad Complutense de Madrid', verified: true }],
    })
    affiliationsApi.requestAffiliation.mockResolvedValue(pendiente)

    render(<AffiliationsSection experimentId="9" soyPi />)
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /afiliar a una organización/i }))
    await user.click(await screen.findByRole('button', { name: /^solicitar$/i }))

    expect(affiliationsApi.requestAffiliation).toHaveBeenCalledWith('9', 50)
  })

  it('si la API falla al cargar muestra el error', async () => {
    affiliationsApi.getExperimentAffiliations.mockRejectedValue(new Error('Fallo de red'))

    render(<AffiliationsSection experimentId="9" soyPi />)

    expect(await screen.findByText('Fallo de red')).toBeInTheDocument()
  })
})
