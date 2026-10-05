import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import AdminUsers from './AdminUsers'
import * as adminApi from '../../api/admin'

vi.mock('../../api/admin')
vi.mock('../../api/client', () => ({
  supabase: { auth: { getSession: vi.fn().mockResolvedValue({ data: { session: null } }) } },
}))
vi.mock('../../context/AuthContext', () => ({
  useAuthContext: () => ({ user: { role: 'ADMIN', email: 'creador@epistelaris.test', firstName: 'Rita' }, logout: vi.fn() }),
}))

const yo = { id: 1, email: 'creador@epistelaris.test', firstName: 'Rita', role: 'ADMIN', ownedExperiments: 0, synthetic: false }
const ana = { id: 2, email: 'ana@example.test', firstName: 'Ana', lastName: 'Ruiz', role: 'RESEARCHER', ownedExperiments: 3, synthetic: false }

function renderUsers() {
  return render(<MemoryRouter><AdminUsers /></MemoryRouter>)
}

beforeEach(() => {
  vi.clearAllMocks()
  adminApi.searchUsers.mockResolvedValue({ content: [yo, ana], totalPages: 1 })
})

describe('AdminUsers', () => {
  it('lista las cuentas sin ofrecer acciones sobre la propia', async () => {
    renderUsers()

    expect(await screen.findByText('Ana Ruiz')).toBeInTheDocument()
    expect(screen.getByText(/3 experimentos/)).toBeInTheDocument()
    expect(screen.getByText('(tú)')).toBeInTheDocument()
    // Solo una fila (la de Ana) tiene acciones.
    expect(screen.getAllByRole('button', { name: 'Cambiar rol' })).toHaveLength(1)
    expect(screen.getAllByRole('button', { name: 'Suspender' })).toHaveLength(1)
  })

  it('cambiar el rol exige motivo y envía el rol elegido', async () => {
    adminApi.changeUserRole.mockResolvedValue({ ...ana, role: 'ADMIN' })
    renderUsers()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Cambiar rol' }))
    const dialogo = within(screen.getByRole('dialog'))
    await user.selectOptions(dialogo.getByLabelText('Rol nuevo'), 'ADMIN')
    await user.click(dialogo.getByRole('button', { name: 'Cambiar rol' }))
    expect(dialogo.getByText(/Indica el motivo/)).toBeInTheDocument()
    expect(adminApi.changeUserRole).not.toHaveBeenCalled()

    await user.type(dialogo.getByLabelText('Motivo'), 'Se une al equipo de Epistelaris')
    await user.click(dialogo.getByRole('button', { name: 'Cambiar rol' }))

    expect(adminApi.changeUserRole).toHaveBeenCalledWith(2, 'ADMIN', 'Se une al equipo de Epistelaris')
    // La etiqueta de Ana se suma a la de la propia cuenta, que ya era ADMIN.
    expect(await screen.findAllByText('ADMIN', { selector: 'span' })).toHaveLength(2)
  })

  it('en producción no ofrece el rol Tester', async () => {
    renderUsers()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Cambiar rol' }))
    const opciones = within(screen.getByLabelText('Rol nuevo')).getAllByRole('option').map((o) => o.textContent)

    expect(opciones).toEqual(['Investigador', 'ADMIN'])
  })

  it('suspender muestra la cuenta como suspendida y ofrece reactivarla', async () => {
    adminApi.suspendUser.mockResolvedValue({
      ...ana, suspendedAt: '2026-10-05T12:00:00', suspendedReason: 'Suplantación',
    })
    renderUsers()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Suspender' }))
    await user.type(screen.getByLabelText('Motivo'), 'Suplantación')
    await user.click(screen.getByRole('button', { name: 'Suspender cuenta' }))

    expect(adminApi.suspendUser).toHaveBeenCalledWith(2, 'Suplantación')
    expect(await screen.findByText(/Suspendida el .*: Suplantación/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Reactivar' })).toBeInTheDocument()
  })
})
