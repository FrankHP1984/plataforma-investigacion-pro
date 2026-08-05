import api from './client'

export const getStandards = (activeOnly = true) =>
  api.get('/standards', { params: { activeOnly } }).then(response => response.data)

export const getStandardItems = standardId =>
  api.get(`/standards/${standardId}/items`).then(response => response.data)
