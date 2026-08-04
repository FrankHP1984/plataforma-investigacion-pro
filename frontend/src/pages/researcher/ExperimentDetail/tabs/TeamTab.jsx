import { useState, useEffect, useCallback } from 'react'
import { useParams } from 'react-router-dom'
import styles from '../ExperimentDetail.module.css'
import { IcoTrash, IcoPerson } from '../icons'
import { useAuthContext } from '../../../../context/AuthContext'
import * as collaboratorsApi from '../../../../api/collaborators'
import AffiliationsSection from './AffiliationsSection'

// Fase C: equipo de investigación del experimento. Quién puede hacer qué lo decide el backend;
// aquí solo se ocultan las acciones que el rol actual no tiene, para no ofrecer botones que
// devolverían 403. El investigador principal es el único que gestiona el equipo.
const ROLE_LABEL = {
  PRINCIPAL_INVESTIGATOR: 'Investigador principal',
  COLLABORATOR: 'Colaborador',
  VIEWER: 'Visor',
}

const ROLE_DESC = {
  COLLABORATOR: 'Puede editar fases, preguntas y grupos, y consultar respuestas y estadísticas.',
  VIEWER: 'Solo lectura: ve el diseño, las respuestas y las estadísticas.',
}

export default function TeamTab({ detail }) {
  const { id } = useParams()
  const { exp } = detail
  const { user } = useAuthContext()

  const [team, setTeam] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [inviteOpen, setInviteOpen] = useState(false)
  const [form, setForm] = useState({ email: '', role: 'COLLABORATOR' })
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setTeam(await collaboratorsApi.getTeam(id) || [])
      setError('')
    } catch (e) {
      setError(e.message || 'No se pudo cargar el equipo')
    } finally {
      setLoading(false)
    }
  }, [id])

  useEffect(() => { load() }, [load])

  const miFila = team.find(
    (c) => user?.email && c.email && c.email.toLowerCase() === user.email.toLowerCase()
  )
  const soyPi = miFila?.role === 'PRINCIPAL_INVESTIGATOR'

  const activos = team.filter((c) => c.status === 'ACTIVE')
  const pendientes = team.filter((c) => c.status === 'PENDING_INVITE')

  const ejecutar = async (accion, mensajeConfirmacion) => {
    if (mensajeConfirmacion && !window.confirm(mensajeConfirmacion)) return
    try {
      await accion()
      await load()
    } catch (e) {
      setError(e.message || 'No se pudo completar la acción')
    }
  }

  const handleInvite = async (e) => {
    e.preventDefault()
    if (!form.email.trim()) {
      setFormError('El correo del investigador es obligatorio')
      return
    }
    setSaving(true)
    setFormError('')
    try {
      await collaboratorsApi.inviteCollaborator(id, { email: form.email.trim(), role: form.role })
      setInviteOpen(false)
      setForm({ email: '', role: 'COLLABORATOR' })
      await load()
    } catch (e) {
      setFormError(e.message || 'No se pudo enviar la invitación')
    } finally {
      setSaving(false)
    }
  }

  if (loading) return <div className={styles.loadingText}>Cargando equipo...</div>

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Equipo de investigación</div>
          <div className={styles.sectionDesc}>
            Investigadores con acceso a &quot;{exp?.title}&quot;. Las invitaciones se aceptan desde
            la sección &quot;Mis invitaciones&quot; de cada investigador.
          </div>
        </div>
        {soyPi && (
          <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
            onClick={() => { setFormError(''); setInviteOpen(true) }}>
            Invitar investigador
          </button>
        )}
      </div>

      {error && <div className={styles.formError}>{error}</div>}

      {/* Miembros activos */}
      <div className={styles.tableWrapper}>
        <table className={styles.dataTable}>
          <thead>
            <tr>
              <th>Investigador</th>
              <th>Rol</th>
              <th>En el equipo desde</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {activos.map((c) => {
              const esYo = c.id === miFila?.id
              const esPi = c.role === 'PRINCIPAL_INVESTIGATOR'
              return (
                <tr key={c.id}>
                  <td>
                    <div className={styles.participantName}>
                      {c.displayName || c.email}{esYo && ' (tú)'}
                    </div>
                    <div className={styles.participantEmail}>{c.email}</div>
                  </td>
                  <td>
                    {soyPi && !esPi ? (
                      <select
                        className={styles.formInput}
                        aria-label={`Rol de ${c.email}`}
                        value={c.role}
                        onChange={(ev) => ejecutar(() =>
                          collaboratorsApi.changeCollaboratorRole(id, c.id, ev.target.value))}
                      >
                        <option value="COLLABORATOR">{ROLE_LABEL.COLLABORATOR}</option>
                        <option value="VIEWER">{ROLE_LABEL.VIEWER}</option>
                      </select>
                    ) : (
                      <span className={styles.pStatusBadge}>{ROLE_LABEL[c.role]}</span>
                    )}
                  </td>
                  <td className={styles.tdMuted}>
                    {c.respondedAt ? new Date(c.respondedAt).toLocaleDateString('es-ES') : '—'}
                  </td>
                  <td>
                    {soyPi && !esPi && (
                      <>
                        <button
                          className={styles.iconBtn}
                          title="Transferir el rol de investigador principal"
                          onClick={() => ejecutar(
                            () => collaboratorsApi.transferPrincipalInvestigator(id, c.id),
                            `Vas a transferir el rol de investigador principal a ${c.email}. `
                            + 'Dejarás de poder activar, finalizar o borrar este experimento, y de '
                            + 'gestionar su equipo. Esta acción la deberá revertir esa persona. ¿Continuar?'
                          )}
                        >
                          <IcoPerson />
                        </button>
                        <button
                          className={styles.iconBtnRed}
                          title="Expulsar del equipo"
                          onClick={() => ejecutar(
                            () => collaboratorsApi.removeCollaborator(id, c.id),
                            `¿Retirar a ${c.email} del equipo? Perderá el acceso, pero se conservará `
                            + 'el registro de su participación y todo lo que haya aportado.'
                          )}
                        >
                          <IcoTrash />
                        </button>
                      </>
                    )}
                    {esYo && !esPi && (
                      <button
                        className={styles.iconBtnRed}
                        title="Abandonar el experimento"
                        onClick={() => ejecutar(
                          () => collaboratorsApi.leaveExperiment(id),
                          '¿Abandonar este experimento? Perderás el acceso inmediatamente.'
                        )}
                      >
                        Abandonar
                      </button>
                    )}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>

      {/* Invitaciones pendientes */}
      {pendientes.length > 0 && (
        <>
          <div className={styles.sectionHead} style={{ marginTop: 28 }}>
            <div>
              <div className={styles.sectionTitle}>Invitaciones pendientes</div>
              <div className={styles.sectionDesc}>
                Todavía no han aceptado, así que aún no tienen ningún acceso.
              </div>
            </div>
          </div>
          <div className={styles.tableWrapper}>
            <table className={styles.dataTable}>
              <tbody>
                {pendientes.map((c) => (
                  <tr key={c.id}>
                    <td>
                      <div className={styles.participantEmail}>{c.email}</div>
                    </td>
                    <td><span className={styles.pStatusBadge}>{ROLE_LABEL[c.role]}</span></td>
                    <td className={styles.tdMuted}>
                      Invitado el {c.invitedAt ? new Date(c.invitedAt).toLocaleDateString('es-ES') : '—'}
                    </td>
                    <td>
                      {soyPi && (
                        <button
                          className={styles.iconBtnRed}
                          title="Revocar la invitación"
                          onClick={() => ejecutar(
                            () => collaboratorsApi.removeCollaborator(id, c.id),
                            `¿Revocar la invitación enviada a ${c.email}?`
                          )}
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
        </>
      )}

      {/* Fase D: qué instituciones respaldan el estudio. Comparte pestaña con el equipo porque
          responde a la misma pregunta: quién está detrás de esta investigación. */}
      <AffiliationsSection experimentId={id} soyPi={soyPi} />

      {/* Modal de invitación */}
      {inviteOpen && (
        <div className={styles.overlay} onClick={(e) => e.target === e.currentTarget && setInviteOpen(false)}>
          <div className={styles.modal}>
            <div className={styles.modalHead}>
              <div className={styles.modalTitle}>Invitar a un investigador</div>
              <div className={styles.modalSub}>
                Recibirá la invitación en su bandeja dentro de la plataforma. No tendrá ningún
                acceso hasta que la acepte.
              </div>
            </div>
            <form onSubmit={handleInvite}>
              <div className={styles.formGroup}>
                <label className={styles.formLabel} htmlFor="collab-email">Correo electrónico</label>
                <input
                  id="collab-email"
                  className={styles.formInput}
                  type="email"
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                  placeholder="investigador@universidad.es"
                />
              </div>
              <div className={styles.formGroup}>
                <label className={styles.formLabel} htmlFor="collab-role">Rol</label>
                <select
                  id="collab-role"
                  className={styles.formInput}
                  value={form.role}
                  onChange={(e) => setForm({ ...form, role: e.target.value })}
                >
                  <option value="COLLABORATOR">{ROLE_LABEL.COLLABORATOR}</option>
                  <option value="VIEWER">{ROLE_LABEL.VIEWER}</option>
                </select>
                <div className={styles.sectionDesc}>{ROLE_DESC[form.role]}</div>
              </div>
              {formError && <div className={styles.formError}>{formError}</div>}
              <div className={styles.modalFooter}>
                <button type="button" className={styles.btnModal} onClick={() => setInviteOpen(false)}>
                  Cancelar
                </button>
                <button type="submit" className={styles.btnPrimary} disabled={saving}>
                  {saving ? 'Enviando...' : 'Enviar invitación'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
