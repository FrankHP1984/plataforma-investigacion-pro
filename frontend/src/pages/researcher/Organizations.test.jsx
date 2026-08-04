import { describe, it, expect, vi, afterEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Organizations from './Organizations'
import * as organizationsApi from '../../api/organizations'

vi.mock('../../api/organizations')
vi.mock('../../api/client', () => ({
  supabase: {
    auth: {
      getSession: vi.fn().mockResolvedValue({ data: { session: { access_token: 'x' } } }),
    },
  },
}))
vi.mock('../../context/AuthContext', () => ({
  useAuthContext: () => ({ user: { role: 'RESEARCHER', firstName: 'Ana' }, logout: vi.fn() }),
}))

afterEach(() => vi.restoreAllMocks())

const emptyPage = { content: [], totalPages: 0, totalElements: 0 }

function renderOrganizations() {
  return render(
    <MemoryRouter>
      <Organizations />
    </MemoryRouter>
  )
}

describe('Organizations', () => {
  it('muestra las organizaciones encontradas con su estado de verificación', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue({
      content: [
        { id: 1, name: 'Universidad Complutense de Madrid', type: 'UNIVERSITY', countryCode: 'ES', website: 'https://www.ucm.es', verified: true },
      ],
      totalPages: 1,
      totalElements: 1,
    })

    renderOrganizations()

    expect(await screen.findByText('Universidad Complutense de Madrid')).toBeInTheDocument()
    expect(screen.getByText('Verificada')).toBeInTheDocument()
  })

  it('crear una organización sin nombre muestra el error sin llamar a la API', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue(emptyPage)

    renderOrganizations()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /dar de alta una organización/i }))
    await user.click(screen.getByRole('button', { name: /crear organización/i }))

    expect(await screen.findByText(/es obligatorio/i)).toBeInTheDocument()
    expect(organizationsApi.createOrganization).not.toHaveBeenCalled()
  })

  it('crear una organización con nombre válido llama a la API y cierra el modal', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue(emptyPage)
    organizationsApi.createOrganization.mockResolvedValue({
      id: 99, name: 'Universidad de Ejemplo', type: 'UNIVERSITY', verified: false,
    })

    renderOrganizations()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /dar de alta una organización/i }))
    await user.type(screen.getByLabelText(/^nombre$/i), 'Universidad de Ejemplo')
    await user.click(screen.getByRole('button', { name: /crear organización/i }))

    expect(organizationsApi.createOrganization).toHaveBeenCalledWith(
      expect.objectContaining({ name: 'Universidad de Ejemplo', type: 'UNIVERSITY' })
    )
    expect(screen.queryByRole('button', { name: /^crear organización$/i })).not.toBeInTheDocument()
  })
})
