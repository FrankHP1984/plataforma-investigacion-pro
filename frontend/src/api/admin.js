import api from './client'

// Panel de administración de Epistelaris (rol ADMIN). Gestiona cuentas y organizaciones; nunca
// expone el contenido de los estudios. Cada acción exige un motivo, que queda en el registro.

// --- Usuarios ---

export const searchUsers = ({ query, role, page = 0, size = 25 } = {}) =>
  api.get('/admin/users', { params: { query: query || undefined, role: role || undefined, page, size } })
    .then((r) => r.data)

export const changeUserRole = (userId, role, reason) =>
  api.patch(`/admin/users/${userId}/role`, { role, reason }).then((r) => r.data)

export const suspendUser = (userId, reason) =>
  api.post(`/admin/users/${userId}/suspend`, { reason }).then((r) => r.data)

export const reactivateUser = (userId, reason) =>
  api.post(`/admin/users/${userId}/reactivate`, { reason }).then((r) => r.data)

// --- Organizaciones ---

export const searchAdminOrganizations = ({ query, page = 0, size = 25 } = {}) =>
  api.get('/admin/organizations', { params: { query: query || undefined, page, size } }).then((r) => r.data)

export const updateOrganization = (organizationId, data) =>
  api.put(`/admin/organizations/${organizationId}`, data).then((r) => r.data)

// Fusiona organizationId (el duplicado) en targetOrganizationId (la que se conserva).
export const mergeOrganization = (organizationId, targetOrganizationId, reason) =>
  api.post(`/admin/organizations/${organizationId}/merge`, { targetOrganizationId, reason }).then((r) => r.data)

export const retireOrganization = (organizationId, reason) =>
  api.post(`/admin/organizations/${organizationId}/retire`, { reason }).then((r) => r.data)

// --- Registro ---

export const getAuditLog = ({ page = 0, size = 50 } = {}) =>
  api.get('/admin/audit-log', { params: { page, size } }).then((r) => r.data)
