import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Organizations from './Organizations'
import * as organizationsApi from '../../api/organizations'
import * as verificationApi from '../../api/organizationVerification'

vi.mock('../../api/organizations')
vi.mock('../../api/organizationVerification', async (importOriginal) => {
  const original = await importOriginal()
  return {
    organizationLogoUrl: original.organizationLogoUrl,
    createVerificationRequest: vi.fn(),
    getMyVerificationRequests: vi.fn(),
    getRepresentedOrganizations: vi.fn(),
    confirmVerificationEmail: vi.fn(),
    resendVerificationCode: vi.fn(),
    uploadVerificationDocument: vi.fn(),
    withdrawVerificationRequest: vi.fn(),
    uploadOrganizationLogo: vi.fn(),
    deleteOrganizationLogo: vi.fn(),
  }
})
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

beforeEach(() => {
  verificationApi.getMyVerificationRequests.mockResolvedValue([])
  verificationApi.getRepresentedOrganizations.mockResolvedValue([])
})

const ucm = {
  id: 1, name: 'Universidad Complutense de Madrid', type: 'UNIVERSITY', countryCode: 'ES',
  website: 'https://www.ucm.es', verified: true, logoUpdatedAt: null,
}

const solicitudPendiente = {
  id: 7, organizationId: 1, organizationName: ucm.name, status: 'AWAITING_REQUIREMENTS',
  institutionalEmail: 'ana@ucm.es', position: 'Vicerrectora', emailVerifiedAt: null, documentUploadedAt: null,
}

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

  it('ya no ofrece reclamar organizaciones: se solicita ser representante verificado', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue({ content: [ucm], totalPages: 1, totalElements: 1 })
    verificationApi.createVerificationRequest.mockResolvedValue({ ...solicitudPendiente, emailSent: true })

    renderOrganizations()
    const user = userEvent.setup()

    expect(screen.queryByRole('button', { name: /reclamar/i })).not.toBeInTheDocument()
    await user.click(await screen.findByRole('button', { name: /soy representante/i }))

    expect(screen.getByText(/documento firmado por la entidad/i)).toBeInTheDocument()
    expect(screen.getByPlaceholderText('nombre@ucm.es')).toBeInTheDocument()

    await user.type(screen.getByLabelText(/correo institucional/i), 'ana@ucm.es')
    await user.type(screen.getByLabelText(/^cargo$/i), 'Vicerrectora')
    await user.type(screen.getByLabelText(/por qué representas/i), 'Firmo los convenios')
    await user.click(screen.getByRole('button', { name: /enviar código/i }))

    expect(verificationApi.createVerificationRequest).toHaveBeenCalledWith(1, expect.objectContaining({
      institutionalEmail: 'ana@ucm.es', position: 'Vicerrectora', justification: 'Firmo los convenios',
    }))
    expect(await screen.findByText('Mis solicitudes de verificación')).toBeInTheDocument()
    expect(screen.getByLabelText('Código de confirmación')).toBeInTheDocument()
    // Con una solicitud en curso no se ofrece pedir otra para la misma entidad.
    expect(screen.queryByRole('button', { name: /soy representante/i })).not.toBeInTheDocument()
  })

  it('confirmar el código actualiza la solicitud', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue(emptyPage)
    verificationApi.getMyVerificationRequests.mockResolvedValue([solicitudPendiente])
    verificationApi.confirmVerificationEmail.mockResolvedValue({
      ...solicitudPendiente, emailVerifiedAt: '2026-10-05T10:00:00',
    })

    renderOrganizations()
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Código de confirmación'), '12a3456')
    await user.click(screen.getByRole('button', { name: 'Confirmar' }))

    expect(verificationApi.confirmVerificationEmail).toHaveBeenCalledWith(7, '123456')
    expect(await screen.findByText('Correo confirmado')).toBeInTheDocument()
    expect(screen.queryByLabelText('Código de confirmación')).not.toBeInTheDocument()
  })

  it('rechaza en el navegador un documento que no es PDF', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue(emptyPage)
    verificationApi.getMyVerificationRequests.mockResolvedValue([solicitudPendiente])

    renderOrganizations()
    const user = userEvent.setup({ applyAccept: false })

    const png = new File(['x'], 'carta.png', { type: 'image/png' })
    await user.upload(await screen.findByLabelText('Documento firmado'), png)

    expect(await screen.findByText('El documento firmado debe ser un PDF')).toBeInTheDocument()
    expect(verificationApi.uploadVerificationDocument).not.toHaveBeenCalled()
  })

  it('un representante verificado puede subir el logo de su entidad', async () => {
    organizationsApi.searchOrganizations.mockResolvedValue(emptyPage)
    verificationApi.getRepresentedOrganizations.mockResolvedValue([ucm])
    verificationApi.uploadOrganizationLogo.mockResolvedValue({ ...ucm, logoUpdatedAt: '2026-10-05T10:00:00' })

    renderOrganizations()
    const user = userEvent.setup()

    expect(await screen.findByText('Entidades que representas')).toBeInTheDocument()
    const logo = new File(['png'], 'logo.png', { type: 'image/png' })
    await user.upload(screen.getByLabelText(`Logo de ${ucm.name}`), logo)

    expect(verificationApi.uploadOrganizationLogo).toHaveBeenCalledWith(1, logo)
    expect(await screen.findByAltText(`Logo de ${ucm.name}`)).toBeInTheDocument()
  })
})
