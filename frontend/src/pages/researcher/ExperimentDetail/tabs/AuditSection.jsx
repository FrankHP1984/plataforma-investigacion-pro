import { useState, useEffect, useCallback } from 'react'
import styles from '../ExperimentDetail.module.css'
import * as collaboratorsApi from '../../../../api/collaborators'

// Fase E: historial de cambios del experimento. Lo ve todo el equipo, incluido el visor, porque
// la transparencia sobre quién cambió qué es justamente lo que persigue la auditoría.
//
// Es solo lectura por diseño: no hay forma de editar ni borrar entradas desde ningún sitio. Un
// registro de auditoría que se puede reescribir no sirve para lo que existe.
const ACTION_LABEL = {
  COLLABORATOR_INVITED: 'Invitó a un investigador',
  COLLABORATOR_ACCEPTED: 'Aceptó la invitación',
  COLLABORATOR_DECLINED: 'Rechazó la invitación',
  COLLABORATOR_ROLE_CHANGED: 'Cambió el rol de un colaborador',
  COLLABORATOR_REMOVED: 'Retiró a un colaborador del equipo',
  COLLABORATOR_LEFT: 'Abandonó el equipo',
  PRINCIPAL_INVESTIGATOR_TRANSFERRED: 'Transfirió el rol de investigador principal',
  AFFILIATION_REQUESTED: 'Solicitó la afiliación a una organización',
  AFFILIATION_APPROVED: 'Aprobó una afiliación institucional',
  AFFILIATION_REJECTED: 'Rechazó una afiliación institucional',
  AFFILIATION_WITHDRAWN: 'Retiró una afiliación institucional',
  CREDIT_ROLES_UPDATED: 'Actualizó la contribución declarada (CRediT)',
}

function fmtMomento(iso) {
  if (!iso) return '—'
  return new Date(iso).toLocaleString('es-ES', {
    day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
  })
}

export default function AuditSection({ experimentId }) {
  const [events, setEvents] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setEvents(await collaboratorsApi.getAuditTrail(experimentId) || [])
      setError('')
    } catch (e) {
      setError(e.message || 'No se pudo cargar el historial')
    } finally {
      setLoading(false)
    }
  }, [experimentId])

  useEffect(() => { load() }, [load])

  return (
    <div style={{ marginTop: 32 }}>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Historial de cambios</div>
          <div className={styles.sectionDesc}>
            Quién cambió qué y cuándo en el equipo y en la afiliación institucional. El registro
            no se puede editar ni borrar.
          </div>
        </div>
      </div>

      {error && <div className={styles.formError}>{error}</div>}

      {loading ? (
        <div className={styles.loadingText}>Cargando historial...</div>
      ) : events.length === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyTitle}>Sin cambios registrados</div>
          <div className={styles.emptyDesc}>
            Aquí aparecerán los cambios sobre el equipo y la afiliación de este experimento.
          </div>
        </div>
      ) : (
        <div className={styles.tableWrapper}>
          <table className={styles.dataTable}>
            <tbody>
              {events.map((ev) => (
                <tr key={ev.id}>
                  <td>
                    <div className={styles.participantName}>
                      {ACTION_LABEL[ev.action] || ev.action}
                    </div>
                    <div className={styles.participantEmail}>
                      {/* El actor se guarda como texto, así que sigue siendo legible aunque esa
                          cuenta se haya eliminado despues. */}
                      {ev.actorEmail || 'Usuario eliminado'}
                      {ev.targetLabel ? ` · ${ev.targetLabel}` : ''}
                    </div>
                    {ev.details && <div className={styles.participantEmail}>{ev.details}</div>}
                  </td>
                  <td className={styles.tdMuted}>{fmtMomento(ev.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
