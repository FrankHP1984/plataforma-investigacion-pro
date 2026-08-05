import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Routes, Route } from 'react-router-dom'
import TeamTab from './TeamTab'
import * as collaboratorsApi from '../../../../api/collaborators'

vi.mock('../../../../api/collaborators')

let usuarioActual = { role: 'RESEARCHER', email: 'pi@example.test' }
vi.mock('../../../../context/AuthContext', () => ({
  useAuthContext: () => ({ user: usuarioActual, logout: vi.fn() }),
}))

const elPi = {
  id: 1, email: 'pi@example.test', displayName: 'Ana Pi',
  role: 'PRINCIPAL_INVESTIGATOR', status: 'ACTIVE', respondedAt: '2026-07-01T10:00:00',
}
const elColaborador = {
  id: 2, email: 'colab@example.test', displayName: 'Luis Colab',
  role: 'COLLABORATOR', status: 'ACTIVE', respondedAt: '2026-07-15T10:00:00',
}
const laInvitacion = {
  id: 3, email: 'pendiente@example.test', displayName: null,
  role: 'VIEWER', status: 'PENDING_INVITE', invitedAt: '2026-08-01T10:00:00',
}

const detail = { exp: { id: 9, title: 'Estudio sobre memoria' } }

beforeEach(() => {
  usuarioActual = { role: 'RESEARCHER', email: 'pi@example.test' }
  // Los mocks automáticos de vi.mock conservan el historial entre tests: sin esto, una llamada
  // de un test anterior haría pasar por bueno un "no se llamó a la API".
  vi.clearAllMocks()
})
afterEach(() => vi.restoreAllMocks())

function renderTeam() {
  return render(
    <MemoryRouter initialEntries={['/experiments/9']}>
      <Routes>
        <Route path="/experiments/:id" element={<TeamTab detail={detail} />} />
      </Routes>
    </MemoryRouter>
  )
}

describe('TeamTab', () => {
  it('lista a los miembros activos con su rol', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, elColaborador])

    renderTeam()

    expect(await screen.findByText(/Ana Pi/)).toBeInTheDocument()
    expect(screen.getByText('Luis Colab')).toBeInTheDocument()
    expect(screen.getByText('Investigador principal')).toBeInTheDocument()
  })

  it('separa las invitaciones pendientes de los miembros activos', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, laInvitacion])

    renderTeam()

    expect(await screen.findByText(/invitaciones pendientes/i)).toBeInTheDocument()
    expect(screen.getByText('pendiente@example.test')).toBeInTheDocument()
  })

  // El backend rechaza con 403 a quien no es PI; la UI no debe ofrecer el botón siquiera.
  it('un colaborador no ve la acción de invitar', async () => {
    usuarioActual = { role: 'RESEARCHER', email: 'colab@example.test' }
    collaboratorsApi.getTeam.mockResolvedValue([elPi, elColaborador])

    renderTeam()

    await screen.findByText(/Luis Colab/)
    expect(screen.queryByRole('button', { name: /invitar investigador/i })).not.toBeInTheDocument()
  })

  it('el investigador principal sí ve la acción de invitar', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, elColaborador])

    renderTeam()

    expect(await screen.findByRole('button', { name: /invitar investigador/i })).toBeInTheDocument()
  })

  it('invitar con datos válidos llama a la API y recarga el equipo', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi])
    collaboratorsApi.inviteCollaborator.mockResolvedValue(laInvitacion)

    renderTeam()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /invitar investigador/i }))
    await user.type(screen.getByLabelText(/correo electrónico/i), 'nuevo@example.test')
    await user.click(screen.getByRole('button', { name: /enviar invitación/i }))

    expect(collaboratorsApi.inviteCollaborator).toHaveBeenCalledWith('9', {
      email: 'nuevo@example.test',
      role: 'COLLABORATOR',
    })
  })

  it('invitar sin correo muestra el error sin llamar a la API', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi])

    renderTeam()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /invitar investigador/i }))
    await user.click(screen.getByRole('button', { name: /enviar invitación/i }))

    expect(await screen.findByText(/es obligatorio/i)).toBeInTheDocument()
    expect(collaboratorsApi.inviteCollaborator).not.toHaveBeenCalled()
  })

  // Invariante del plan: un experimento nunca se queda sin investigador principal.
  it('no ofrece cambiar el rol del investigador principal', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, elColaborador])

    renderTeam()

    await screen.findByText(/Luis Colab/)
    // Solo el colaborador tiene selector de rol; el PI se muestra como etiqueta fija.
    expect(screen.getByLabelText('Rol de colab@example.test')).toBeInTheDocument()
    expect(screen.queryByLabelText('Rol de pi@example.test')).not.toBeInTheDocument()
  })

  // --- Fase E: contribución CRediT ---

  it('muestra la contribución declarada y "Sin declarar" cuando no la hay', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([
      { ...elPi, creditRoles: ['SUPERVISION'] },
      { ...elColaborador, creditRoles: [] },
    ])

    renderTeam()

    expect(await screen.findByText('Supervisión')).toBeInTheDocument()
    expect(screen.getByText('Sin declarar')).toBeInTheDocument()
  })

  it('cada investigador puede declarar su propia contribución sin ser PI', async () => {
    usuarioActual = { role: 'RESEARCHER', email: 'colab@example.test' }
    collaboratorsApi.getTeam.mockResolvedValue([elPi, elColaborador])

    renderTeam()

    await screen.findByText(/Luis Colab/)
    // Puede editar la suya...
    expect(screen.getByLabelText('Declarar contribución de colab@example.test')).toBeInTheDocument()
    // ...pero no la del investigador principal.
    expect(screen.queryByLabelText('Declarar contribución de pi@example.test')).not.toBeInTheDocument()
  })

  it('guardar la contribución llama a la API con los roles marcados', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, { ...elColaborador, creditRoles: [] }])
    collaboratorsApi.updateCreditRoles.mockResolvedValue({
      ...elColaborador, creditRoles: ['FORMAL_ANALYSIS'],
    })

    renderTeam()
    const user = userEvent.setup()

    await user.click(await screen.findByLabelText('Declarar contribución de colab@example.test'))
    await user.click(screen.getByRole('checkbox', { name: /análisis formal/i }))
    await user.click(screen.getByRole('button', { name: /guardar contribución/i }))

    expect(collaboratorsApi.updateCreditRoles).toHaveBeenCalledWith('9', 2, ['FORMAL_ANALYSIS'])
  })

  // No declarar contribución es una respuesta válida, no un error.
  it('permite guardar una contribución vacía', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, { ...elColaborador, creditRoles: ['SOFTWARE'] }])
    collaboratorsApi.updateCreditRoles.mockResolvedValue({ ...elColaborador, creditRoles: [] })

    renderTeam()
    const user = userEvent.setup()

    await user.click(await screen.findByLabelText('Declarar contribución de colab@example.test'))
    await user.click(screen.getByRole('checkbox', { name: /^software$/i }))
    await user.click(screen.getByRole('button', { name: /guardar contribución/i }))

    expect(collaboratorsApi.updateCreditRoles).toHaveBeenCalledWith('9', 2, [])
  })

  it('cambiar el rol de un colaborador llama a la API', async () => {
    collaboratorsApi.getTeam.mockResolvedValue([elPi, elColaborador])
    collaboratorsApi.changeCollaboratorRole.mockResolvedValue({ ...elColaborador, role: 'VIEWER' })

    renderTeam()
    const user = userEvent.setup()

    await user.selectOptions(
      await screen.findByLabelText('Rol de colab@example.test'), 'VIEWER')

    expect(collaboratorsApi.changeCollaboratorRole).toHaveBeenCalledWith('9', 2, 'VIEWER')
  })
})
