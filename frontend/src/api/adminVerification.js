import api from './client'

// Revisión de solicitudes de verificación de entidades (solo rol ADMIN de Epistelaris).

export const getVerificationRequests = (status = 'UNDER_REVIEW') =>
  api.get('/admin/verification-requests', { params: { status } }).then((r) => r.data)

// El documento exige el token, así que no basta con un enlace: se descarga como blob y se
// entrega al navegador como fichero.
export const downloadVerificationDocument = async (request) => {
  const response = await api.get(`/admin/verification-requests/${request.id}/document`, { responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = url
  link.download = request.documentFilename || 'documento.pdf'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

export const approveVerificationRequest = (requestId, note) =>
  api.post(`/admin/verification-requests/${requestId}/approve`, { note: note || null }).then((r) => r.data)

export const rejectVerificationRequest = (requestId, note) =>
  api.post(`/admin/verification-requests/${requestId}/reject`, { note }).then((r) => r.data)

export const revokeRepresentative = (requestId, reason, revokeApprovals) =>
  api.post(`/admin/verification-requests/${requestId}/revoke`, { reason, revokeApprovals }).then((r) => r.data)
