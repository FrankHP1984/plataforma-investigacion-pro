import api from './client'

export const getFactorialDesign = experimentId =>
  api.get(`/factorial-designs/experiments/${experimentId}`).then(r => r.data)

export const configureFactorialDesign = (experimentId, data) =>
  api.post(`/factorial-designs/experiments/${experimentId}`, data).then(r => r.data)

export const getFactorialAnalysis = experimentId =>
  api.get(`/factorial-designs/experiments/${experimentId}/analysis`).then(r => r.data)
