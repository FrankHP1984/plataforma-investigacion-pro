// Etiquetas compartidas por las páginas del panel de administración.

export const ROLE_LABELS = {
  RESEARCHER: 'Investigador',
  TESTER: 'Tester',
  ADMIN: 'ADMIN',
  PARTICIPANT: 'Participante',
}

export const ORGANIZATION_TYPE_LABELS = {
  UNIVERSITY: 'Universidad',
  DEPARTMENT: 'Departamento',
  INSTITUTE: 'Instituto',
  HOSPITAL: 'Hospital',
  COMPANY: 'Empresa',
  OTHER: 'Otra',
}

export const ADMIN_ACTION_LABELS = {
  ADMIN_BOOTSTRAPPED: 'ADMIN por ADMIN_EMAILS',
  ROLE_CHANGED: 'Cambio de rol',
  USER_SUSPENDED: 'Cuenta suspendida',
  USER_REACTIVATED: 'Cuenta reactivada',
  ORGANIZATION_UPDATED: 'Organización corregida',
  ORGANIZATION_MERGED: 'Organizaciones fusionadas',
  ORGANIZATION_RETIRED: 'Organización retirada',
  VERIFICATION_APPROVED: 'Verificación aprobada',
  VERIFICATION_REJECTED: 'Verificación rechazada',
  REPRESENTATIVE_REVOKED: 'Representante revocado',
}

export const formatDate = (value) => (value ? new Date(value).toLocaleDateString('es-ES') : '—')
export const formatDateTime = (value) => (value ? new Date(value).toLocaleString('es-ES') : '—')
