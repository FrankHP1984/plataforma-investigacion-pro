import { useState, useEffect, useCallback } from 'react'
import Sidebar from '../../components/layout/Sidebar'
import * as collaboratorsApi from '../../api/collaborators'
import styles from './Invitations.module.css'

// Fase C: bandeja de invitaciones a equipos de investigación. Nadie queda vinculado a un
// experimento sin aceptar expresamente, así que esta pantalla es el único punto donde una
// invitación se convierte en acceso real.
const ROLE_LABEL = {
  PRINCIPAL_INVESTIGATOR: 'Investigador principal',
  COLLABORATOR: 'Colaborador',
  VIEWER: 'Visor',
}

const ROLE_DESC = {
  PRINCIPAL_INVESTIGATOR: 'Responsable último del experimento.',
  COLLABORATOR: 'Podrás editar fases, preguntas y grupos, y consultar respuestas y estadísticas.',
  VIEWER: 'Solo lectura: podrás ver el diseño, las respuestas y las estadísticas.',
}

export default function Invitations() {
  const [invitations, setInvitations] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [processing, setProcessing] = useState(null)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setInvitations(await collaboratorsApi.getMyInvitations())
      setError('')
    } catch (e) {
      setError(e.message || 'No se pudieron cargar las invitaciones')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { load() }, [load])

  const responder = async (id, accion) => {
    setProcessing(id)
    try {
      await accion(id)
      await load()
    } catch (e) {
      setError(e.message || 'No se pudo completar la acción')
    } finally {
      setProcessing(null)
    }
  }

  return (
    <div className={styles.container}>
      <Sidebar />

      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Mis invitaciones</div>
        </div>

        <div className={styles.pageContent}>
          {error && <div className={styles.error}>{error}</div>}

          {loading ? (
            <div className={styles.emptyState}>Cargando invitaciones...</div>
          ) : invitations.length === 0 ? (
            <div className={styles.emptyState}>
              No tienes invitaciones pendientes. Cuando otro investigador te invite a su equipo,
              aparecerá aquí.
            </div>
          ) : (
            invitations.map((inv) => (
              <div className={styles.card} key={inv.id}>
                <div className={styles.cardBody}>
                  <div className={styles.expTitle}>{inv.experimentTitle}</div>
                  <div className={styles.roleRow}>
                    <span className={styles.badge}>{ROLE_LABEL[inv.role]}</span>
                    <span className={styles.roleDesc}>{ROLE_DESC[inv.role]}</span>
                  </div>
                  <div className={styles.meta}>
                    Invitación recibida el{' '}
                    {inv.invitedAt ? new Date(inv.invitedAt).toLocaleDateString('es-ES') : '—'}
                  </div>
                </div>
                <div className={styles.actions}>
                  <button
                    className={styles.btnGhost}
                    disabled={processing === inv.id}
                    onClick={() => responder(inv.id, collaboratorsApi.declineInvitation)}
                  >
                    Rechazar
                  </button>
                  <button
                    className={styles.btnPrimary}
                    disabled={processing === inv.id}
                    onClick={() => responder(inv.id, collaboratorsApi.acceptInvitation)}
                  >
                    {processing === inv.id ? 'Procesando...' : 'Aceptar'}
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  )
}
