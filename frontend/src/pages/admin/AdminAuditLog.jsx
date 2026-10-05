import { useState, useEffect, useCallback } from 'react'
import Sidebar from '../../components/layout/Sidebar'
import { getAuditLog } from '../../api/admin'
import { ADMIN_ACTION_LABELS, formatDateTime } from './adminLabels'
import styles from '../researcher/Organizations.module.css'

// Registro de las acciones del panel de administración. Solo lectura.
export default function AdminAuditLog() {
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ content: [], totalPages: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = useCallback(async (p) => {
    setLoading(true)
    setError('')
    try {
      setResult(await getAuditLog({ page: p }))
    } catch (err) {
      setError(err.message || 'No se pudo cargar el registro')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { load(page) }, [page, load])

  return (
    <div className={styles.container}>
      <Sidebar />
      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Registro de administración</div>
        </div>
        <div className={styles.pageContent}>
          {error && <p className={styles.fieldError}>{error}</p>}
          <div className={styles.card}>
            {loading ? (
              <div className={styles.emptyState}>Cargando...</div>
            ) : result.content.length === 0 ? (
              <div className={styles.emptyState}>Todavía no hay acciones registradas.</div>
            ) : result.content.map((e) => (
              <div className={styles.orgRow} key={e.id}>
                <div className={styles.orgInfo}>
                  <div className={styles.orgName}>
                    {ADMIN_ACTION_LABELS[e.action] || e.action}: {e.targetLabel || `${e.targetType} ${e.targetId}`}
                  </div>
                  {e.summary && <div className={styles.orgMeta}>{e.summary}</div>}
                  {e.reason && <div className={styles.orgMeta}>Motivo: {e.reason}</div>}
                  <div className={styles.orgMeta}>{formatDateTime(e.createdAt)} · {e.actorEmail || 'sistema'}</div>
                </div>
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
    </div>
  )
}
