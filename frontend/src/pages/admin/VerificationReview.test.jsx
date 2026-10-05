import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import VerificationReview from './VerificationReview'
import * as adminApi from '../../api/adminVerification'

vi.mock('../../api/adminVerification')
vi.mock('../../api/client', () => ({
  supabase: { auth: { getSession: vi.fn().mockResolvedValue({ data: { session: null } }) } },
}))
vi.mock('../../context/AuthContext', () => ({
  useAuthContext: () => ({ user: { role: 'ADMIN', firstName: 'Revisora' }, logout: vi.fn() }),
}))

const enRevision = {
  id: 7,
  organizationName: 'Universidad Complutense de Madrid',
  organizationWebsite: 'https://www.ucm.es',
  organizationVerified: true,
  applicantName: 'Ana Ruiz',
  applicantAccountEmail: 'ana.personal@gmail.com',
  institutionalEmail: 'ana@ucm.es',
  emailVerifiedAt: '2026-10-05T10:00:00',
  position: 'Vicerrectora de Investigación',
  justification: 'Firmo los convenios',
  status: 'UNDER_REVIEW',
  documentFilename: 'carta.pdf',
  documentUploadedAt: '2026-10-05T10:05:00',
  documentSha256: 'abc123',
  createdAt: '2026-10-05T09:55:00',
  submittedAt: '2026-10-05T10:05:00',
}

function renderReview() {
  return render(
    <MemoryRouter>
      <VerificationReview />
    </MemoryRouter>
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  adminApi.getVerificationRequests.mockResolvedValue([enRevision])
})

describe('VerificationReview', () => {
  it('lista las solicitudes en revisión con sus pruebas', async () => {
    renderReview()

    expect(await screen.findByText('Universidad Complutense de Madrid')).toBeInTheDocument()
    expect(adminApi.getVerificationRequests).toHaveBeenCalledWith('UNDER_REVIEW')
    expect(screen.getByText(/ana@ucm.es \(confirmado/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'carta.pdf' })).toBeInTheDocument()
  })

  it('rechazar sin motivo no llama a la API', async () => {
    renderReview()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Rechazar' }))

    expect(screen.getByText(/Indica el motivo/)).toBeInTheDocument()
    expect(adminApi.rejectVerificationRequest).not.toHaveBeenCalled()
  })

  it('aprobar pide confirmación y recarga la lista', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    adminApi.approveVerificationRequest.mockResolvedValue({ ...enRevision, status: 'APPROVED' })
    renderReview()
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText(/nota para la persona solicitante/i), 'Carta comprobada')
    await user.click(screen.getByRole('button', { name: 'Aprobar' }))

    expect(adminApi.approveVerificationRequest).toHaveBeenCalledWith(7, 'Carta comprobada')
    expect(adminApi.getVerificationRequests).toHaveBeenCalledTimes(2)
  })

  it('revocar exige motivo y permite anular las afiliaciones aprobadas', async () => {
    adminApi.getVerificationRequests.mockResolvedValue([{ ...enRevision, status: 'APPROVED' }])
    adminApi.revokeRepresentative.mockResolvedValue({})
    renderReview()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('tab', { name: 'Aprobada' }))
    await user.type(await screen.findByLabelText(/motivo de la revocación/i), 'Suplantación')
    await user.click(screen.getByLabelText(/anular también las afiliaciones/i))
    await user.click(screen.getByRole('button', { name: 'Revocar autorización' }))

    expect(adminApi.revokeRepresentative).toHaveBeenCalledWith(7, 'Suplantación', true)
  })
})
