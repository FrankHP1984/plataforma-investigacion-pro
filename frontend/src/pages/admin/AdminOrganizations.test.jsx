import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import AdminOrganizations from './AdminOrganizations'
import * as adminApi from '../../api/admin'

vi.mock('../../api/admin')
vi.mock('../../api/client', () => ({
  supabase: { auth: { getSession: vi.fn().mockResolvedValue({ data: { session: null } }) } },
}))
vi.mock('../../context/AuthContext', () => ({
  useAuthContext: () => ({ user: { role: 'ADMIN', email: 'creador@epistelaris.test' }, logout: vi.fn() }),
}))

const ucm = {
  id: 50, name: 'Universidad Complutense de Madrid', type: 'UNIVERSITY', countryCode: 'ES', website: 'https://www.ucm.es',
  rorId: '02p0gd045', verified: true, activeRepresentatives: 1, approvedAffiliations: 4, createdAt: '2026-08-03T10:00:00',
}
const duplicado = {
  id: 60, name: 'UCM', type: 'UNIVERSITY', countryCode: 'ES', website: 'https://ucm.com', verified: false,
  activeRepresentatives: 0, approvedAffiliations: 1, createdByEmail: 'ana@example.test', createdAt: '2026-10-01T10:00:00',
}
const retirada = {
  id: 70, name: 'Universidad Inventada', type: 'UNIVERSITY', verified: false, activeRepresentatives: 0,
  approvedAffiliations: 0, retiredAt: '2026-10-02T10:00:00', retiredReason: 'Falsa', createdAt: '2026-10-01T10:00:00',
}

function renderOrgs() {
  return render(<MemoryRouter><AdminOrganizations /></MemoryRouter>)
}

beforeEach(() => {
  vi.clearAllMocks()
  adminApi.searchAdminOrganizations.mockImplementation(({ query } = {}) => Promise.resolve({
    content: query === 'Complutense' ? [ucm] : [ucm, duplicado, retirada],
    totalPages: 1,
  }))
})

describe('AdminOrganizations', () => {
  it('muestra el estado de cada organización y no ofrece acciones sobre las retiradas', async () => {
    renderOrgs()

    expect(await screen.findByText(/Alta manual de ana@example.test/)).toBeInTheDocument()
    expect(screen.getByText(/Retirada el .*: Falsa/)).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: 'Editar' })).toHaveLength(2)
  })

  it('corregir la web envía todos los campos y el motivo', async () => {
    adminApi.updateOrganization.mockResolvedValue({ ...duplicado, website: 'https://www.ucm.es' })
    renderOrgs()
    const user = userEvent.setup()

    await user.click((await screen.findAllByRole('button', { name: 'Editar' }))[1])
    const web = screen.getByLabelText(/Sitio web/)
    await user.clear(web)
    await user.type(web, 'https://www.ucm.es')
    await user.type(screen.getByLabelText('Motivo'), 'La web era incorrecta')
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(adminApi.updateOrganization).toHaveBeenCalledWith(60, expect.objectContaining({
      name: 'UCM', website: 'https://www.ucm.es', rorId: null, parentOrganizationId: null, verified: false,
      reason: 'La web era incorrecta',
    }))
  })

  it('fusionar exige elegir la organización que se conserva', async () => {
    adminApi.mergeOrganization.mockResolvedValue(ucm)
    renderOrgs()
    const user = userEvent.setup()

    await user.click((await screen.findAllByRole('button', { name: 'Fusionar' }))[1])
    expect(within(screen.getByRole('dialog')).getByRole('button', { name: 'Fusionar' })).toBeDisabled()

    await user.type(screen.getByLabelText('Organización que se conserva'), 'Complutense')
    await user.click(await screen.findByLabelText(/Universidad Complutense de Madrid \(id 50\)/))
    await user.type(screen.getByLabelText('Motivo'), 'Es la misma universidad')
    await user.click(screen.getByRole('button', { name: 'Fusionar en Universidad Complutense de Madrid' }))

    expect(adminApi.mergeOrganization).toHaveBeenCalledWith(60, 50, 'Es la misma universidad')
  })

  it('retirar explica a cuántos estudios y representantes afecta', async () => {
    renderOrgs()
    const user = userEvent.setup()

    await user.click((await screen.findAllByRole('button', { name: 'Retirar' }))[0])

    expect(screen.getByText(/sus 4 estudios afiliados dejan de mostrar el sello/)).toBeInTheDocument()
    expect(screen.getByText(/Sus 1 representantes pierden la autorización/)).toBeInTheDocument()
  })
})
