import api from './client'

export const searchOrganizations = (query, page = 0, size = 20) =>
  api.get('/organizations', { params: { query: query || undefined, page, size } }).then((r) => r.data)

export const getOrganization = (id) =>
  api.get(`/organizations/${id}`).then((r) => r.data)

export const createOrganization = (data) =>
  api.post('/organizations', data).then((r) => r.data)
