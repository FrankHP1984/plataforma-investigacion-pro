import api from './client'

// Verificación de entidades: solicitar ser representante verificado de una organización.
// Requiere correo institucional confirmado con un código, documento firmado por la entidad y la
// aprobación manual de Epistelaris. Solo entonces se pueden subir el logo y aprobar afiliaciones.

// El cliente envía JSON por defecto; con ese Content-Type axios convertiría el FormData a JSON.
// Con multipart/form-data el navegador lo sustituye por el suyo, con el boundary correcto.
const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }

const fileForm = (file) => {
  const form = new FormData()
  form.append('file', file)
  return form
}

export const createVerificationRequest = (organizationId, data) =>
  api.post(`/organizations/${organizationId}/verification-requests`, data).then((r) => r.data)

export const getMyVerificationRequests = () =>
  api.get('/me/verification-requests').then((r) => r.data)

export const getRepresentedOrganizations = () =>
  api.get('/me/represented-organizations').then((r) => r.data)

export const confirmVerificationEmail = (requestId, code) =>
  api.post(`/verification-requests/${requestId}/confirm-email`, { code }).then((r) => r.data)

export const resendVerificationCode = (requestId) =>
  api.post(`/verification-requests/${requestId}/resend-code`).then((r) => r.data)

export const uploadVerificationDocument = (requestId, file) =>
  api.put(`/verification-requests/${requestId}/document`, fileForm(file), multipart).then((r) => r.data)

export const withdrawVerificationRequest = (requestId) =>
  api.delete(`/verification-requests/${requestId}`).then((r) => r.data)

// --- Logo (solo representantes verificados) ---

export const uploadOrganizationLogo = (organizationId, file) =>
  api.put(`/organizations/${organizationId}/logo`, fileForm(file), multipart).then((r) => r.data)

export const deleteOrganizationLogo = (organizationId) =>
  api.delete(`/organizations/${organizationId}/logo`).then((r) => r.data)

// URL pública del logo; la versión invalida la caché del navegador cuando cambia.
export const organizationLogoUrl = (org) =>
  org?.logoUpdatedAt ? `/api/organizations/${org.id}/logo?v=${encodeURIComponent(org.logoUpdatedAt)}` : null
