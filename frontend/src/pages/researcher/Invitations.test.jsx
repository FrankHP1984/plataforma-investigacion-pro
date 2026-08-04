import { describe, it, expect, vi, afterEach } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Invitations from './Invitations'
import * as collaboratorsApi from '../../api/collaborators'

vi.mock('../../api/collaborators')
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
})
