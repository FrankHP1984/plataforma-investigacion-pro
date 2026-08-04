import { useState, useEffect, useCallback } from 'react'
import styles from '../ExperimentDetail.module.css'
import { IcoTrash } from '../icons'
import * as affiliationsApi from '../../../../api/affiliations'
import * as organizationsApi from '../../../../api/organizations'

// Fase D: afiliación institucional del experimento. Vive dentro de la pestaña "Equipo" porque
// responde a la misma pregunta que los colaboradores: quién está detrás de este estudio.
//
// La afiliación nunca es automática. El investigador principal solicita; la organización decide.
// Eso se refleja tal cual en la interfaz: no hay ninguna acción de "aprobar" para el PI aquí.
const STATUS_LABEL = {
  PENDING_APPROVAL: 'Pendiente de aprobación',
  APPROVED: 'Afiliación aprobada',
  REJECTED: 'Rechazada',
  WITHDRAWN: 'Retirada',
}

export default function AffiliationsSection({ experimentId, soyPi }) {
  const [affiliations, setAffiliations] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [modalOpen, setModalOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [searching, setSearching] = useState(false)
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setAffiliations(await affiliationsApi.getExperimentAffiliations(experimentId) || [])
      setError('')
    } catch (e) {
      setError(e.message || 'No se pudieron cargar las afiliaciones')
    } finally {
      setLoading(false)
    }
  }, [experimentId])

  useEffect(() => { load() }, [load])

  // Buscador del catálogo de organizaciones (Fase A) dentro del modal.
  useEffect(() => {
    if (!modalOpen) return undefined
    const timer = setTimeout(async () => {
      setSearching(true)
      try {
        const page = await organizationsApi.searchOrganizations(query, 0, 8)
        setResults(page.content || [])
      } catch {
        setResults([])
      } finally {
        setSearching(false)
      }
    }, 300)
    return () => clearTimeout(timer)
  }, [query, modalOpen])

  const solicitar = async (organizationId) => {
    setSaving(true)
    setFormError('')
    try {
      await affiliationsApi.requestAffiliation(experimentId, organizationId)
      setModalOpen(false)
      setQuery('')
      await load()
    } catch (e) {
      setFormError(e.message || 'No se pudo solicitar la afiliación')
    } finally {
      setSaving(false)
    }
  }

  const retirar = async (link) => {
    const mensaje = link.status === 'APPROVED'
      ? `¿Desafiliar el experimento de ${link.organizationName}? Dejará de constar como estudio respaldado por esa institución.`
      : `¿Retirar la solicitud enviada a ${link.organizationName}?`
    if (!window.confirm(mensaje)) return
    try {
      await affiliationsApi.withdrawAffiliation(experimentId, link.id)
      await load()
    } catch (e) {
      setError(e.message || 'No se pudo retirar la afiliación')
    }
  }

  const vigentes = affiliations.filter(
    (a) => a.status === 'PENDING_APPROVAL' || a.status === 'APPROVED'
  )

  if (loading) return <div className={styles.loadingText}>Cargando afiliaciones...</div>

  return (
    <div style={{ marginTop: 32 }}>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Afiliación institucional</div>
          <div className={styles.sectionDesc}>
            Instituciones que respaldan este estudio. Solicitar la afiliación no la concede: debe
            aprobarla un administrador de la propia organización.
          </div>
        </div>
        {soyPi && (
          <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
            onClick={() => { setFormError(''); setQuery(''); setModalOpen(true) }}>
            Afiliar a una organización
          </button>
        )}
      </div>

      {error && <div className={styles.formError}>{error}</div>}

      {vigentes.length === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyTitle}>Sin afiliación institucional</div>
          <div className={styles.emptyDesc}>
            Este experimento no está afiliado a ninguna organización.
          </div>
        </div>
      ) : (
        <div className={styles.tableWrapper}>
          <table className={styles.dataTable}>
            <tbody>
              {vigentes.map((a) => (
                <tr key={a.id}>
                  <td>
                    <div className={styles.participantName}>{a.organizationName}</div>
                    {/* El caso de la organización sin reclamar: sin administrador, nadie puede
                        resolver la solicitud, y conviene decirlo en vez de dejar esperando. */}
                    {a.status === 'PENDING_APPROVAL' && !a.organizationHasAdmin && (
                      <div className={styles.participantEmail}>
                        Esta organización todavía no tiene ningún administrador en la plataforma,
                        así que la solicitud seguirá pendiente hasta que alguien la reclame.
                      </div>
                    )}
                  </td>
                  <td>
                    <span className={styles.pStatusBadge}>{STATUS_LABEL[a.status]}</span>
                  </td>
                  <td className={styles.tdMuted}>
                    {a.requestedAt ? new Date(a.requestedAt).toLocaleDateString('es-ES') : '—'}
                  </td>
                  <td>
                    {soyPi && (
                      <button
                        className={styles.iconBtnRed}
                        title={a.status === 'APPROVED' ? 'Desafiliar' : 'Retirar la solicitud'}
                        onClick={() => retirar(a)}
                      >
                        <IcoTrash />
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {modalOpen && (
        <div className={styles.overlay} onClick={(e) => e.target === e.currentTarget && setModalOpen(false)}>
          <div className={styles.modal}>
            <div className={styles.modalHead}>
              <div className={styles.modalTitle}>Afiliar a una organización</div>
              <div className={styles.modalSub}>
                Busca la institución en el catálogo. La solicitud quedará pendiente hasta que un
                administrador de esa organización la apruebe.
              </div>
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="afiliacion-buscar">Organización</label>
              <input
                id="afiliacion-buscar"
                className={styles.formInput}
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Buscar universidad, instituto..."
              />
            </div>

            {searching ? (
              <div className={styles.sectionDesc}>Buscando...</div>
            ) : results.length === 0 ? (
              <div className={styles.sectionDesc}>
                No se ha encontrado ninguna organización. Puedes darla de alta desde la sección
                &quot;Organizaciones&quot;.
              </div>
            ) : (
              <div className={styles.tableWrapper}>
                <table className={styles.dataTable}>
                  <tbody>
                    {results.map((org) => (
                      <tr key={org.id}>
                        <td>
                          <div className={styles.participantName}>{org.name}</div>
                          <div className={styles.participantEmail}>
                            {org.verified ? 'Verificada' : 'Pendiente de verificar'}
                          </div>
                        </td>
                        <td>
                          <button
                            className={styles.btnPrimary}
                            disabled={saving}
                            onClick={() => solicitar(org.id)}
                          >
                            Solicitar
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {formError && <div className={styles.formError}>{formError}</div>}
            <div className={styles.modalFooter}>
              <button type="button" className={styles.btnModal} onClick={() => setModalOpen(false)}>
                Cerrar
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
