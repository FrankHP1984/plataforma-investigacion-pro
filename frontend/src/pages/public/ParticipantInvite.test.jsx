import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Routes, Route } from 'react-router-dom'
import ParticipantInvite from './ParticipantInvite'
import * as invitationsApi from '../../api/invitations'
import * as usersApi from '../../api/users'
import { supabase } from '../../api/client'
import { savePendingInvite, readPendingInvite, clearPendingInvite } from '../../utils/pendingInvite'

vi.mock('../../api/invitations')
vi.mock('../../api/users')
vi.mock('../../api/client', () => ({
  supabase: {
    auth: {
      signUp: vi.fn(),
      signInWithPassword: vi.fn(),
      resend: vi.fn(),
    },
  },
}))

const auth = { user: null, setUser: vi.fn(), isLoading: false, logout: vi.fn() }
vi.mock('../../context/AuthContext', () => ({
  useAuthContext: () => auth,
}))

const invitacion = {
  token: 'tok-1',
  status: 'PENDING',
  invitedEmail: 'p@example.test',
  experimentTitle: 'Estudio sobre el sueño',
  studySummary: 'Queremos entender cómo dormimos.',
  researcherName: 'Ana Ruiz',
  researcherInstitution: 'Universidad de Prueba',
  experimentStatus: 'ACTIVE',
  expiresAt: '2026-10-06T12:00:00',
  consentVersionId: 11,
  consentVersionNumber: 2,
  consentTitle: 'Consentimiento informado',
  consentContent: 'Texto íntegro del consentimiento de este estudio.',
}

function renderInvite() {
  return render(
    <MemoryRouter initialEntries={['/invite/tok-1']}>
      <Routes>
        <Route path="/invite/:token" element={<ParticipantInvite />} />
        <Route path="/participant/dashboard" element={<div>Panel</div>} />
      </Routes>
    </MemoryRouter>
  )
}

async function avanzarHastaCuenta(user) {
  await user.click(await screen.findByRole('button', { name: 'Leer el consentimiento' }))
  await user.click(screen.getByLabelText(/He leído el consentimiento informado/))
  await user.click(screen.getByRole('button', { name: 'Acepto, continuar' }))
}

beforeEach(() => {
  vi.clearAllMocks()
  auth.user = null
  clearPendingInvite()
  invitationsApi.getInvitation.mockResolvedValue({ ...invitacion })
  invitationsApi.acceptInvitation.mockResolvedValue({ id: 1 })
  usersApi.syncUser.mockResolvedValue({})
  usersApi.fetchMe.mockResolvedValue({ email: 'p@example.test', role: 'PARTICIPANT' })
})

describe('ParticipantInvite', () => {
  it('presenta el estudio y al investigador antes de pedir nada', async () => {
    renderInvite()

    expect(await screen.findByRole('heading', { name: 'Estudio sobre el sueño' })).toBeInTheDocument()
    expect(screen.getByText('Queremos entender cómo dormimos.')).toBeInTheDocument()
    expect(screen.getByText('Ana Ruiz')).toBeInTheDocument()
    expect(screen.queryByLabelText('Elige una contraseña')).not.toBeInTheDocument()
  })

  it('sin entidades verificadas no muestra el sello y marca la institución como declarada', async () => {
    renderInvite()

    expect(await screen.findByText(/Universidad de Prueba/)).toBeInTheDocument()
    expect(screen.getByText('(declarada)')).toBeInTheDocument()
    expect(screen.queryByText('Entidad verificada')).not.toBeInTheDocument()
  })

  it('muestra el sello y el logo de las entidades verificadas que respaldan el estudio', async () => {
    invitationsApi.getInvitation.mockResolvedValue({
      ...invitacion,
      verifiedOrganizations: [
        { id: 50, name: 'Universidad Complutense de Madrid', logoUpdatedAt: '2026-10-01T10:00:00' },
      ],
    })
    renderInvite()

    expect(await screen.findByText('Universidad Complutense de Madrid')).toBeInTheDocument()
    expect(screen.getByText('Entidad verificada')).toBeInTheDocument()
    expect(screen.getByAltText('Logo de Universidad Complutense de Madrid'))
      .toHaveAttribute('src', '/api/organizations/50/logo?v=2026-10-01T10%3A00%3A00')
  })

  it('muestra el texto real del consentimiento y exige marcarlo', async () => {
    const user = userEvent.setup()
    renderInvite()

    await user.click(await screen.findByRole('button', { name: 'Leer el consentimiento' }))

    expect(screen.getByText('Texto íntegro del consentimiento de este estudio.')).toBeInTheDocument()
    expect(screen.getByText(/versión 2/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Acepto, continuar' })).toBeDisabled()
  })

  it('no deja inscribirse si no hay consentimiento publicado', async () => {
    invitationsApi.getInvitation.mockResolvedValue({ ...invitacion, consentContent: null })
    const user = userEvent.setup()
    renderInvite()

    await user.click(await screen.findByRole('button', { name: 'Leer el consentimiento' }))

    expect(screen.getByText(/aún no ha publicado el consentimiento/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Acepto, continuar' })).toBeDisabled()
  })

  it('crea la cuenta, se inscribe con la versión leída y explica qué sigue', async () => {
    supabase.auth.signUp.mockResolvedValue({ data: { session: { access_token: 'x' }, user: {} }, error: null })
    const user = userEvent.setup()
    renderInvite()
    await avanzarHastaCuenta(user)

    await user.type(screen.getByLabelText('Nombre'), 'Lucía')
    await user.type(screen.getByLabelText('Apellidos'), 'Gómez')
    await user.type(screen.getByLabelText('Elige una contraseña'), 'segura123')
    await user.type(screen.getByLabelText('Repite la contraseña'), 'segura123')
    await user.click(screen.getByRole('button', { name: 'Crear cuenta y participar' }))

    expect(await screen.findByText('¡Ya formas parte del estudio!')).toBeInTheDocument()
    expect(supabase.auth.signUp).toHaveBeenCalledWith(expect.objectContaining({ email: 'p@example.test' }))
    expect(usersApi.syncUser).toHaveBeenCalledWith('PARTICIPANT', 'Lucía', 'Gómez')
    expect(invitationsApi.acceptInvitation).toHaveBeenCalledWith('tok-1', { consentAgreed: true, consentVersionId: 11 })
    expect(screen.getByText(/tu primera tarea ya te espera/)).toBeInTheDocument()
  })

  it('valida que las contraseñas coincidan', async () => {
    const user = userEvent.setup()
    renderInvite()
    await avanzarHastaCuenta(user)

    await user.type(screen.getByLabelText('Nombre'), 'Lucía')
    await user.type(screen.getByLabelText('Apellidos'), 'Gómez')
    await user.type(screen.getByLabelText('Elige una contraseña'), 'segura123')
    await user.type(screen.getByLabelText('Repite la contraseña'), 'otra12345')
    await user.click(screen.getByRole('button', { name: 'Crear cuenta y participar' }))

    expect(screen.getByText('Las contraseñas no coinciden.')).toBeInTheDocument()
    expect(supabase.auth.signUp).not.toHaveBeenCalled()
  })

  it('si hay que confirmar el correo, guarda el progreso y lo indica', async () => {
    supabase.auth.signUp.mockResolvedValue({ data: { session: null, user: { identities: [{}] } }, error: null })
    const user = userEvent.setup()
    renderInvite()
    await avanzarHastaCuenta(user)

    await user.type(screen.getByLabelText('Nombre'), 'Lucía')
    await user.type(screen.getByLabelText('Apellidos'), 'Gómez')
    await user.type(screen.getByLabelText('Elige una contraseña'), 'segura123')
    await user.type(screen.getByLabelText('Repite la contraseña'), 'segura123')
    await user.click(screen.getByRole('button', { name: 'Crear cuenta y participar' }))

    expect(await screen.findByText('Confirma tu correo')).toBeInTheDocument()
    expect(readPendingInvite('tok-1')).toMatchObject({ firstName: 'Lucía', consentVersionId: 11 })
    expect(invitationsApi.acceptInvitation).not.toHaveBeenCalled()
  })

  it('si el correo ya tiene cuenta, pasa a "Ya tengo cuenta"', async () => {
    supabase.auth.signUp.mockResolvedValue({ data: { session: null, user: { identities: [] } }, error: null })
    const user = userEvent.setup()
    renderInvite()
    await avanzarHastaCuenta(user)

    await user.type(screen.getByLabelText('Nombre'), 'Lucía')
    await user.type(screen.getByLabelText('Apellidos'), 'Gómez')
    await user.type(screen.getByLabelText('Elige una contraseña'), 'segura123')
    await user.type(screen.getByLabelText('Repite la contraseña'), 'segura123')
    await user.click(screen.getByRole('button', { name: 'Crear cuenta y participar' }))

    expect(await screen.findByText(/Ya tienes una cuenta con este correo/)).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Ya tengo cuenta' })).toHaveAttribute('aria-selected', 'true')
  })

  it('con sesión de participante, acepta directamente tras el consentimiento', async () => {
    auth.user = { email: 'P@example.test', role: 'PARTICIPANT' }
    const user = userEvent.setup()
    renderInvite()

    await user.click(await screen.findByRole('button', { name: 'Leer el consentimiento' }))
    await user.click(screen.getByLabelText(/He leído el consentimiento informado/))
    await user.click(screen.getByRole('button', { name: 'Aceptar y participar' }))

    expect(await screen.findByText('¡Ya formas parte del estudio!')).toBeInTheDocument()
    expect(supabase.auth.signUp).not.toHaveBeenCalled()
  })

  it('avisa si la sesión abierta es de otra persona', async () => {
    auth.user = { email: 'otra@example.test', role: 'PARTICIPANT' }
    const user = userEvent.setup()
    renderInvite()

    await user.click(await screen.findByRole('button', { name: 'Leer el consentimiento' }))

    expect(screen.getByText(/otra@example.test/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cerrar sesión y continuar' })).toBeInTheDocument()
  })

  it('al volver de confirmar el correo completa la inscripción sola', async () => {
    savePendingInvite({ token: 'tok-1', firstName: 'Lucía', lastName: 'Gómez', consentVersionId: 11 })
    auth.user = { email: 'p@example.test', role: 'PARTICIPANT' }
    renderInvite()

    expect(await screen.findByText('¡Ya formas parte del estudio!')).toBeInTheDocument()
    expect(invitationsApi.acceptInvitation).toHaveBeenCalledWith('tok-1', { consentAgreed: true, consentVersionId: 11 })
    expect(readPendingInvite('tok-1')).toBeNull()
  })

  it('si el consentimiento cambió mientras confirmaba el correo, pide releerlo', async () => {
    savePendingInvite({ token: 'tok-1', firstName: 'Lucía', lastName: 'Gómez', consentVersionId: 10 })
    auth.user = { email: 'p@example.test', role: 'PARTICIPANT' }
    renderInvite()

    expect(await screen.findByText(/se ha actualizado desde que lo leíste/)).toBeInTheDocument()
    expect(invitationsApi.acceptInvitation).not.toHaveBeenCalled()
  })

  it('permite rechazar sin cuenta, tras confirmarlo', async () => {
    invitationsApi.declineInvitation.mockResolvedValue()
    const user = userEvent.setup()
    renderInvite()

    await user.click(await screen.findByRole('button', { name: 'No me interesa' }))
    await user.click(screen.getByRole('button', { name: 'Sí, rechazar' }))

    expect(await screen.findByText('Has rechazado la invitación')).toBeInTheDocument()
    expect(invitationsApi.declineInvitation).toHaveBeenCalledWith('tok-1')
  })

  it.each([
    ['EXPIRED', 'La invitación ha caducado'],
    ['ACCEPTED', 'Ya estás inscrito en este estudio'],
    ['DECLINED', 'Esta invitación fue rechazada'],
  ])('con estado %s muestra una pantalla explicativa', async (status, titulo) => {
    invitationsApi.getInvitation.mockResolvedValue({ ...invitacion, status })
    renderInvite()

    expect(await screen.findByRole('heading', { name: titulo })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Leer el consentimiento' })).not.toBeInTheDocument()
  })

  it('con un enlace inexistente lo explica', async () => {
    invitationsApi.getInvitation.mockRejectedValue(new Error('Invitation not found'))
    renderInvite()

    await waitFor(() =>
      expect(screen.getByRole('heading', { name: 'No encontramos esta invitación' })).toBeInTheDocument())
  })
})
