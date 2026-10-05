import { useState, useEffect, useCallback } from 'react'
import Sidebar from '../../components/layout/Sidebar'
import * as adminApi from '../../api/admin'
import { useAuthContext } from '../../context/AuthContext'
import AdminActionModal from './AdminActionModal'
import { ROLE_LABELS, formatDate } from './adminLabels'
import { isTestBenchEnabled } from '../../config/environment'
import styles from '../researcher/Organizations.module.css'

// Gestión de cuentas (rol ADMIN): buscar, cambiar el rol y suspender. Solo se ven datos de la
// cuenta; del contenido de sus estudios, únicamente cuántos dirige.

// TESTER solo existe fuera de producción: el Banco de Pruebas vive en staging.
const ASSIGNABLE_ROLES = isTestBenchEnabled ? ['RESEARCHER', 'TESTER', 'ADMIN'] : ['RESEARCHER', 'ADMIN']

const displayName = (u) => [u.firstName, u.lastName].filter(Boolean).join(' ') || '(sin nombre)'

export default function AdminUsers() {
  const { user: me } = useAuthContext()
  const [query, setQuery] = useState('')
  const [role, setRole] = useState('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ content: [], totalPages: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [action, setAction] = useState(null) // { type: 'role' | 'suspend' | 'reactivate', user }
  const [newRole, setNewRole] = useState('RESEARCHER')

  const load = useCallback(async (q, r, p) => {
    setLoading(true)
    setError('')
    try {
      setResult(await adminApi.searchUsers({ query: q, role: r, page: p }))
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las cuentas')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    const timer = setTimeout(() => load(query, role, page), 250)
    return () => clearTimeout(timer)
  }, [query, role, page, load])

  const replace = (updated) =>
    setResult((prev) => ({ ...prev, content: prev.content.map((u) => (u.id === updated.id ? updated : u)) }))

  const openRole = (u) => {
    setNewRole(ASSIGNABLE_ROLES.find((r) => r !== u.role) || 'RESEARCHER')
    setAction({ type: 'role', user: u })
  }

  const isMe = (u) => me?.email && u.email === me.email

  return (
    <div className={styles.container}>
      <Sidebar />
      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Usuarios</div>
        </div>
        <div className={styles.pageContent}>
          <div className={styles.searchRow}>
            <input className={styles.searchInput} type="text" placeholder="Buscar por correo o nombre..."
              value={query} aria-label="Buscar usuarios"
              onChange={(e) => { setQuery(e.target.value); setPage(0) }} />
            <select className={styles.searchInput} style={{ flex: '0 0 180px' }} aria-label="Filtrar por rol"
              value={role} onChange={(e) => { setRole(e.target.value); setPage(0) }}>
              <option value="">Todos los roles</option>
              {Object.entries(ROLE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </div>

          {error && <p className={styles.fieldError}>{error}</p>}
          <div className={styles.card}>
            {loading ? (
              <div className={styles.emptyState}>Cargando...</div>
            ) : result.content.length === 0 ? (
              <div className={styles.emptyState}>No hay cuentas que coincidan.</div>
            ) : result.content.map((u) => (
              <div className={styles.orgRow} key={u.id}>
                <div className={styles.orgInfo}>
                  <div className={styles.orgName}>
                    {displayName(u)} {isMe(u) && <span className={styles.orgMeta}>(tú)</span>}
                  </div>
                  <div className={styles.orgMeta}>
                    {u.email} · alta {formatDate(u.createdAt)} · {u.ownedExperiments} experimento{u.ownedExperiments === 1 ? '' : 's'}
                    {u.institution ? ` · ${u.institution}` : ''}
                  </div>
                  {u.suspendedAt && (
                    <div className={styles.orgMeta} style={{ color: 'var(--danger)' }}>
                      Suspendida el {formatDate(u.suspendedAt)}: {u.suspendedReason}
                    </div>
                  )}
                </div>
                {u.synthetic && <span className={`${styles.badge} ${styles.badgePending}`}>Sintética</span>}
                <span className={`${styles.badge} ${u.role === 'ADMIN' ? styles.badgeVerified : styles.badgePending}`}>
                  {ROLE_LABELS[u.role] || u.role}
                </span>
                {!isMe(u) && u.role !== 'PARTICIPANT' && (
                  <button className={styles.btnGhost} onClick={() => openRole(u)}>Cambiar rol</button>
                )}
                {!isMe(u) && u.role !== 'ADMIN' && (u.suspendedAt ? (
                  <button className={styles.btnGhost} onClick={() => setAction({ type: 'reactivate', user: u })}>Reactivar</button>
                ) : (
                  <button className={styles.btnGhost} onClick={() => setAction({ type: 'suspend', user: u })}>Suspender</button>
                ))}
              </div>
            ))}
          </div>

          {result.totalPages > 1 && (
            <div className={styles.pagination}>
              <button className={styles.btnGhost} disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Anterior</button>
              <span>Página {page + 1} de {result.totalPages}</span>
              <button className={styles.btnGhost} disabled={page >= result.totalPages - 1} onClick={() => setPage((p) => p + 1)}>Siguiente</button>
            </div>
          )}
        </div>
      </div>

      {action?.type === 'role' && (
        <AdminActionModal
          title={`Cambiar el rol de ${action.user.email}`}
          description={`Ahora es ${ROLE_LABELS[action.user.role]}. Un ADMIN puede revisar verificaciones y gestionar cuentas y organizaciones; un Tester usa el banco de pruebas.`}
          confirmLabel="Cambiar rol"
          canConfirm={newRole !== action.user.role}
          onClose={() => setAction(null)}
          onConfirm={async (reason) => replace(await adminApi.changeUserRole(action.user.id, newRole, reason))}
        >
          <div className={styles.field}>
            <label htmlFor="admin-new-role">Rol nuevo</label>
            <select id="admin-new-role" value={newRole} onChange={(e) => setNewRole(e.target.value)}>
              {ASSIGNABLE_ROLES.map((r) => (
                <option key={r} value={r} disabled={r === action.user.role}>{ROLE_LABELS[r]}</option>
              ))}
            </select>
          </div>
        </AdminActionModal>
      )}
      {action?.type === 'suspend' && (
        <AdminActionModal
          title={`Suspender ${action.user.email}`}
          description="No podrá entrar en la web ni usar sus claves del MCP. Sus estudios no se borran y sus participantes pueden seguir respondiendo."
          confirmLabel="Suspender cuenta"
          danger
          onClose={() => setAction(null)}
          onConfirm={async (reason) => replace(await adminApi.suspendUser(action.user.id, reason))}
        />
      )}
      {action?.type === 'reactivate' && (
        <AdminActionModal
          title={`Reactivar ${action.user.email}`}
          confirmLabel="Reactivar cuenta"
          onClose={() => setAction(null)}
          onConfirm={async (reason) => replace(await adminApi.reactivateUser(action.user.id, reason))}
        />
      )}
    </div>
  )
}
