import api from './client'

// Afiliación institucional de los experimentos (Fase D). La aprobación es siempre de la
// organización, nunca del investigador que la solicita.

export const getExperimentAffiliations = (experimentId) =>
  api.get(`/experiments/${experimentId}/organizations`).then((r) => r.data)

export const requestAffiliation = (experimentId, organizationId) =>
  api.post(`/experiments/${experimentId}/organizations`, { organizationId }).then((r) => r.data)

// Retira la solicitud pendiente o desafilia el experimento de esa organización.
export const withdrawAffiliation = (experimentId, linkId) =>
  api.delete(`/experiments/${experimentId}/organizations/${linkId}`).then((r) => r.data)

// Bandeja del administrador de organización: solicitudes que le toca resolver.
export const getPendingAffiliations = () =>
  api.get('/me/organization-affiliations').then((r) => r.data)

export const approveAffiliation = (linkId) =>
  api.post(`/organization-affiliations/${linkId}/approve`).then((r) => r.data)

export const rejectAffiliation = (linkId) =>
  api.post(`/organization-affiliations/${linkId}/reject`).then((r) => r.data)

// Reclamar una organización sin administrador, por dominio de correo institucional.
export const claimOrganization = (organizationId) =>
  api.post(`/organizations/${organizationId}/claim`).then((r) => r.data)
