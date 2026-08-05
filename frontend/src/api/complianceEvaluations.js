import api from './client'

const base = experimentId => `/experiments/${experimentId}/compliance-evaluations`

export const getEvaluations = experimentId =>
  api.get(base(experimentId)).then(response => response.data)

export const createEvaluation = (experimentId, data) =>
  api.post(base(experimentId), data).then(response => response.data)

export const reviseItem = (experimentId, evaluationId, itemResultId, data) =>
  api.post(`${base(experimentId)}/${evaluationId}/items/${itemResultId}/revisions`, data)
    .then(response => response.data)

export const downloadCsv = async (experimentId, evaluationId) => {
  const response = await api.get(`${base(experimentId)}/${evaluationId}/export.csv`, { responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = `matriz-evidencia-${evaluationId}.csv`
  anchor.click()
  URL.revokeObjectURL(url)
}
