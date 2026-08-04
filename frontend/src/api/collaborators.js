import api from './client'

// Equipo de investigación de un experimento (Fase C). El backend decide qué puede hacer cada
// rol; aquí solo se exponen las llamadas.

export const getTeam = (experimentId) =>
  api.get(`/experiments/${experimentId}/collaborators`).then((r) => r.data)

export const inviteCollaborator = (experimentId, { email, role }) =>
  api.post(`/experiments/${experimentId}/collaborators`, { email, role }).then((r) => r.data)

export const changeCollaboratorRole = (experimentId, collaboratorId, role) =>
  api.patch(`/experiments/${experimentId}/collaborators/${collaboratorId}`, { role }).then((r) => r.data)

// Expulsa a un colaborador o revoca una invitación pendiente.
export const removeCollaborator = (experimentId, collaboratorId) =>
  api.delete(`/experiments/${experimentId}/collaborators/${collaboratorId}`).then((r) => r.data)

export const leaveExperiment = (experimentId) =>
  api.delete(`/experiments/${experimentId}/collaborators/me`).then((r) => r.data)

export const transferPrincipalInvestigator = (experimentId, collaboratorId) =>
  api.post(`/experiments/${experimentId}/collaborators/${collaboratorId}/transfer-pi`).then((r) => r.data)

// Bandeja del investigador invitado.
export const getMyInvitations = () =>
  api.get('/me/invitations').then((r) => r.data)

export const acceptInvitation = (collaboratorId) =>
  api.post(`/me/invitations/${collaboratorId}/accept`).then((r) => r.data)

export const declineInvitation = (collaboratorId) =>
  api.post(`/me/invitations/${collaboratorId}/decline`).then((r) => r.data)
