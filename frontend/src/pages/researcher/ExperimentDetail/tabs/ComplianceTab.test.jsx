import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as complianceApi from '../../../../api/complianceEvaluations'
import * as protocolApi from '../../../../api/researchProtocol'
import * as standardsApi from '../../../../api/standards'
import ComplianceTab from './ComplianceTab'

vi.mock('../../../../api/complianceEvaluations')
vi.mock('../../../../api/researchProtocol')
vi.mock('../../../../api/standards')

describe('ComplianceTab', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    standardsApi.getStandards.mockResolvedValue([{ id: 2, code: 'SPIRIT', version: '2025', itemCount: 34 }])
    protocolApi.getResearchProtocol.mockResolvedValue({ versions: [{ id: 5, versionNumber: 1, title: 'Protocolo', status: 'FROZEN' }] })
    complianceApi.getEvaluations.mockResolvedValue([])
  })

  it('crea una evaluación desde un protocolo congelado y muestra la matriz', async () => {
    complianceApi.createEvaluation.mockResolvedValue({
      evaluationId: 10, revisionNumber: 1, current: true, standardCode: 'SPIRIT', standardVersion: '2025',
      assessmentDisclaimer: 'No certifica cumplimiento.',
      items: [{ id: 12, itemCode: '1', itemTitle: 'Título', requirement: 'Identificar el ensayo.', status: 'PENDING', applicabilityDecision: 'AUTO', evidence: [] }],
    })
    render(<ComplianceTab detail={{ exp: { id: 7 } }} />)

    await screen.findByRole('button', { name: 'Crear evaluación' })
    await userEvent.click(screen.getByRole('button', { name: 'Crear evaluación' }))

    await waitFor(() => expect(complianceApi.createEvaluation).toHaveBeenCalledWith(7, { protocolVersionId: 5, standardDefinitionId: 2 }))
    expect(await screen.findByText('Identificar el ensayo.')).toBeInTheDocument()
    expect(screen.getByText('No certifica cumplimiento.')).toBeInTheDocument()
  })
})
