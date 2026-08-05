import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as documentationApi from '../../../../api/researchDocumentation'
import * as protocolApi from '../../../../api/researchProtocol'
import DocumentationTab from './DocumentationTab'

vi.mock('../../../../api/researchDocumentation')
vi.mock('../../../../api/researchProtocol')

describe('DocumentationTab', () => {
  const detail = {
    exp: { id: 7, status: 'DRAFT', title: 'Memoria y aprendizaje', description: 'Descripción inicial' },
    enrollments: [{ id: 1 }, { id: 2 }, { id: 3 }],
  }

  beforeEach(() => {
    vi.resetAllMocks()
    documentationApi.getIdentification.mockResolvedValue({
      experimentId: 7,
      internalIdentifier: 'EPI-7',
      protocolIdentifier: 'PROTO-7',
      acronym: 'MEM',
      publicTitle: 'Estudio de memoria',
      scientificTitle: 'Ensayo sobre memoria',
      briefSummary: 'Resumen del estudio',
      structurallyComplete: true,
      missingFields: [],
    })
    documentationApi.getConsentVersions.mockResolvedValue([])
    documentationApi.getConsentWithdrawals.mockResolvedValue([])
    protocolApi.getResearchProtocol.mockResolvedValue({
      versions: [{ id: 50, versionNumber: 2, title: 'Protocolo principal', status: 'FROZEN' }],
    })
    documentationApi.getConsentCoverage.mockResolvedValue({
      totalEnrollments: 3, acceptedCurrentVersion: 0, pendingCurrentVersion: 3,
      enrollments: [
        { enrollmentId: 1, participantId: 10, participantName: 'Ana', currentVersionAccepted: false },
        { enrollmentId: 2, participantId: 11, participantName: 'Luis', currentVersionAccepted: false },
        { enrollmentId: 3, participantId: 12, participantName: 'Sara', currentVersionAccepted: false },
      ],
    })
  })

  it('edita la identificación estructurada del borrador', async () => {
    documentationApi.updateIdentification.mockResolvedValue({
      structurallyComplete: true, missingFields: [], scientificTitle: 'Nuevo título científico',
    })
    render(<DocumentationTab detail={detail} />)

    fireEvent.change(await screen.findByLabelText('Título científico'), {
      target: { value: 'Nuevo título científico' },
    })
    await userEvent.click(screen.getByRole('button', { name: 'Guardar identificación' }))

    await waitFor(() => expect(documentationApi.updateIdentification).toHaveBeenCalledWith(7,
      expect.objectContaining({ scientificTitle: 'Nuevo título científico', protocolIdentifier: 'PROTO-7' })))
    expect(await screen.findByText('Identificación estructurada guardada.')).toBeInTheDocument()
  })

  it('publica el consentimiento inicial y actualiza la cobertura', async () => {
    documentationApi.publishConsentVersion.mockResolvedValue({
      id: 10, versionNumber: 1, title: 'Consentimiento informado', content: 'Acepto participar.',
      contentSha256: 'a'.repeat(64), status: 'CURRENT', acceptanceCount: 0,
      publishedAt: '2026-08-04T12:00:00', requiresReconsent: false,
    })
    render(<DocumentationTab detail={detail} />)

    fireEvent.change(await screen.findByLabelText('Contenido íntegro'), {
      target: { value: 'Acepto participar.' },
    })
    await userEvent.click(screen.getByRole('button', { name: 'Publicar versión inmutable' }))

    await waitFor(() => expect(documentationApi.publishConsentVersion).toHaveBeenCalledWith(7,
      expect.objectContaining({ protocolVersionId: 50, content: 'Acepto participar.', requiresReconsent: false })))
    expect(await screen.findByText(/Consentimiento v1 publicado/)).toBeInTheDocument()
    expect(screen.getByText('v1 · Consentimiento informado')).toBeInTheDocument()
  })
})
