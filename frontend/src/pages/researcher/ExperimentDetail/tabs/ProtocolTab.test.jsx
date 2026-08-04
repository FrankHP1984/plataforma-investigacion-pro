import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as protocolApi from '../../../../api/researchProtocol'
import ProtocolTab from './ProtocolTab'

vi.mock('../../../../api/researchProtocol')

describe('ProtocolTab', () => {
  beforeEach(() => vi.resetAllMocks())

  it('crea la primera versión como borrador estructurado', async () => {
    protocolApi.getResearchProtocol.mockRejectedValue({ response: { status: 404 } })
    protocolApi.createResearchProtocol.mockResolvedValue({
      id: 3, experimentId: 7, versions: [{
        id: 8, versionNumber: 1, status: 'DRAFT', title: 'Protocolo principal',
        summary: 'Objetivos y método', structuredContent: { population: 'adultos' },
        createdAt: '2026-08-04T12:00:00',
      }],
    })

    render(<ProtocolTab detail={{ exp: { id: 7 } }} />)
    fireEvent.change(await screen.findByLabelText('Título'), { target: { value: 'Protocolo principal' } })
    fireEvent.change(screen.getByLabelText('Resumen'), { target: { value: 'Objetivos y método' } })
    fireEvent.change(screen.getByLabelText('Contenido estructurado (JSON)'), { target: { value: '{"population":"adultos"}' } })
    await userEvent.click(screen.getByRole('button', { name: 'Guardar borrador' }))

    await waitFor(() => expect(protocolApi.createResearchProtocol).toHaveBeenCalledWith(7, {
      title: 'Protocolo principal', summary: 'Objetivos y método', structuredContent: { population: 'adultos' },
    }))
    expect(await screen.findByText(/primera versión en borrador/)).toBeInTheDocument()
  })
})
