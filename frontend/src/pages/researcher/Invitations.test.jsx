import { describe, it, expect, vi, afterEach } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Invitations from './Invitations'
import * as collaboratorsApi from '../../api/collaborators'
import * as affiliationsApi from '../../api/affiliations'

vi.mock('../../api/collaborators')
vi.mock('../../api/affiliations')
vi.mock('../../api/client', () => ({
  supabase: {
    auth: {
      getSession: vi.fn().mockResolvedValue({ data: { session: { access_token: 'x' } } }),
    },
  },
}))
vi.mock('../../context/AuthContext', () => ({
  useAuthContext: () => ({ user: { role: 'RESEARCHER', email: 'colab@example.test' }, logout: vi.fn() }),
}))

afterEach(() => vi.restoreAllMocks())

const solicitudAfiliacion = {
  id: 4,
  experimentTitle: 'Estudio sobre atención',
  organizationName: 'Universidad Complutense de Madrid',
  requestedByEmail: 'ana@ucm.es',
  status: 'PENDING_APPROVAL',
  requestedAt: '2026-08-02T09:00:00',
}

const invitacion = {
  id: 7,
  experimentId: 3,
  experimentTitle: 'Estudio sobre memoria',
  email: 'colab@example.test',
  role: 'COLLABORATOR',
  status: 'PENDING_INVITE',
  invitedAt: '2026-08-01T10:00:00',
  respondedAt: null,
}

function renderInvitations() {
  return render(
    <MemoryRouter>
      <Invitations />
    </MemoryRouter>
  )
}

describe('Invitations', () => {
  it('muestra la invitación con el experimento y el rol ofrecido', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([invitacion])

    renderInvitations()

    expect(await screen.findByText('Estudio sobre memoria')).toBeInTheDocument()
    expect(screen.getByText('Colaborador')).toBeInTheDocument()
  })

  it('sin invitaciones muestra el estado vacío', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([])

    renderInvitations()

    expect(await screen.findByText(/no tienes invitaciones pendientes/i)).toBeInTheDocument()
  })

  it('aceptar llama a la API y recarga la bandeja', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValueOnce([invitacion]).mockResolvedValueOnce([])
    collaboratorsApi.acceptInvitation.mockResolvedValue({ ...invitacion, status: 'ACTIVE' })

    renderInvitations()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /aceptar/i }))

    expect(collaboratorsApi.acceptInvitation).toHaveBeenCalledWith(7)
    await waitFor(() =>
      expect(screen.getByText(/no tienes invitaciones pendientes/i)).toBeInTheDocument())
  })

  it('rechazar llama a declineInvitation', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValueOnce([invitacion]).mockResolvedValueOnce([])
    collaboratorsApi.declineInvitation.mockResolvedValue({ ...invitacion, status: 'DECLINED' })

    renderInvitations()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /rechazar/i }))

    expect(collaboratorsApi.declineInvitation).toHaveBeenCalledWith(7)
  })

  it('si la API falla muestra el error sin romper la pantalla', async () => {
    collaboratorsApi.getMyInvitations.mockRejectedValue(new Error('Fallo de red'))

    renderInvitations()

    expect(await screen.findByText('Fallo de red')).toBeInTheDocument()
  })

  // --- Fase D: cola del administrador de organización ---

  it('quien no administra ninguna organización no ve la sección de afiliaciones', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([])
    affiliationsApi.getPendingAffiliations.mockResolvedValue([])

    renderInvitations()

    await screen.findByText(/no tienes invitaciones pendientes/i)
    expect(screen.queryByText(/solicitudes de afiliación/i)).not.toBeInTheDocument()
  })

  it('el administrador ve las solicitudes de afiliación de su organización', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([])
    affiliationsApi.getPendingAffiliations.mockResolvedValue([solicitudAfiliacion])

    renderInvitations()

    expect(await screen.findByText(/solicitudes de afiliación/i)).toBeInTheDocument()
    expect(screen.getByText('Estudio sobre atención')).toBeInTheDocument()
    expect(screen.getByText('Universidad Complutense de Madrid')).toBeInTheDocument()
  })

  it('aprobar una afiliación llama a la API', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([])
    affiliationsApi.getPendingAffiliations
      .mockResolvedValueOnce([solicitudAfiliacion]).mockResolvedValueOnce([])
    affiliationsApi.approveAffiliation.mockResolvedValue({ ...solicitudAfiliacion, status: 'APPROVED' })

    renderInvitations()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /aprobar/i }))

    expect(affiliationsApi.approveAffiliation).toHaveBeenCalledWith(4)
  })

  it('rechazar una afiliación llama a la API', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([])
    affiliationsApi.getPendingAffiliations
      .mockResolvedValueOnce([solicitudAfiliacion]).mockResolvedValueOnce([])
    affiliationsApi.rejectAffiliation.mockResolvedValue({ ...solicitudAfiliacion, status: 'REJECTED' })

    renderInvitations()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /rechazar/i }))

    expect(affiliationsApi.rejectAffiliation).toHaveBeenCalledWith(4)
  })

  // Son dos bandejas independientes que solo comparten pantalla.
  it('un fallo en la bandeja institucional no impide responder a las invitaciones de equipo', async () => {
    collaboratorsApi.getMyInvitations.mockResolvedValue([invitacion])
    affiliationsApi.getPendingAffiliations.mockRejectedValue(new Error('Fallo institucional'))

    renderInvitations()

    expect(await screen.findByText('Estudio sobre memoria')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /aceptar/i })).toBeInTheDocument()
  })
})
