import api from './client'

export const listApiKeys = () =>
  api.get('/keys').then((r) => r.data)

export const createApiKey = (label) =>
  api.post('/keys', { label }).then((r) => r.data)

export const revokeApiKey = (id) =>
  api.delete(`/keys/${id}`)
