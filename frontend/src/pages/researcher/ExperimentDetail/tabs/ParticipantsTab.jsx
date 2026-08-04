import { useEffect, useState } from 'react'
import { assignGroup, forceDeleteEnrollment } from '../../../../api/enrollments'
import { getExperimentResponses } from '../../../../api/experiments'
import styles from '../ExperimentDetail.module.css'
import { IcoPeople, IcoPerson, IcoLink, IcoCopy, IcoX, IcoTrash } from '../icons'
import { fmtDate, mostrarSecuencia, calcularRetencionPorOleada, ENROLL_STATUS_LABEL, ENROLL_STATUS_CSS } from '../helpers'

export default function ParticipantsTab({ detail }) {
  const {
    exp, groups, phases, enrollments, setEnrollments, invitations,
    questions, loadQuestions,
    groupFilter, setGroupFilter, setInviteModal, setConfirmModal,
  } = detail

  const pendingEnrollments = enrollments.filter(e => e.status === 'PENDING').length
  const completedEnrollments = enrollments.filter(e => e.status === 'COMPLETED' || e.status === 'ACTIVE').length
  const displayedEnrollments = groupFilter
    ? enrollments.filter(e => e.groupId === groupFilter)
    : enrollments

  /* Retención por oleada — solo LONGITUDINAL. Necesita las preguntas de TODAS las fases (el
     resto de la pantalla solo carga las de la pestaña activa) y las respuestas del experimento. */
  const isLongitudinal = exp.designType === 'LONGITUDINAL'
  const [responses, setResponses] = useState([])

  useEffect(() => {
    if (!isLongitudinal) return
    phases.forEach(p => { if (!questions[p.id]) loadQuestions(p.id) })
    getExperimentResponses(exp.id).then(setResponses).catch(() => {})
  }, [isLongitudinal, exp.id, phases, questions, loadQuestions])

  const todasLasPreguntasCargadas = phases.every(p => questions[p.id])
  const retencion = (isLongitudinal && todasLasPreguntasCargadas)
    ? calcularRetencionPorOleada(phases, questions, responses)
    : []

  return (
    <div>

      {/* Aviso de asignacion automatica para Between-Subjects */}
      {(exp.designType === 'BETWEEN_SUBJECTS' || exp.designType === 'MIXED_SUBJECTS' || exp.designType === 'FACTORIAL_2X2') && groups.length > 0 && (
        <div style={{ marginBottom: 16, padding: '10px 14px', background: '#6C4DE608', borderRadius: 8, border: '1px solid #6C4DE622', fontSize: 13, color: 'var(--muted)', display: 'flex', alignItems: 'center', gap: 8 }}>
          <IcoPeople />
          <span>
            Experimento <strong>{exp.designType === 'MIXED_SUBJECTS' ? 'mixto' : exp.designType === 'FACTORIAL_2X2' ? 'factorial 2×2' : 'entre grupos'}</strong>: cada participante se asigna automaticamente al grupo con menos miembros al inscribirse.
            Puedes cambiar el grupo de cualquier participante usando el selector de la columna Grupo.
          </span>
        </div>
      )}

      <div className={styles.participantsStats}>
        {[
          { val: enrollments.length,  label: 'Total inscritos' },
          { val: pendingEnrollments,  label: 'Pendientes de confirmar', cyan: true },
          { val: completedEnrollments,label: 'Completados' },
        ].map(s => (
          <div key={s.label} className={styles.pStatCard}>
            <div className={`${styles.pStatVal} ${s.cyan ? styles.pStatCyan : ''}`}>{s.val}</div>
            <div className={styles.pStatLabel}>{s.label}</div>
          </div>
        ))}
      </div>

      {/* Retención por oleada — solo LONGITUDINAL */}
      {isLongitudinal && retencion.length > 0 && (
        <div style={{ marginBottom: 20, padding: '14px 18px', background: '#60A5FA10', borderRadius: 10, border: '1px solid #60A5FA33' }}>
          <div style={{ fontWeight: 600, fontSize: 13, color: '#60A5FA', marginBottom: 6 }}>
            Retención por oleada
          </div>
          <div style={{ fontSize: 13, color: 'var(--muted)', marginBottom: 12 }}>
            Sujetos que respondieron al menos una pregunta de cada oleada, respecto a la primera.
          </div>
          {retencion.map((item, index) => (
            <div key={item.fase.id} style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 6 }}>
              <div style={{ fontSize: 12, width: 90, flexShrink: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                T{index + 1} — {item.fase.name}
              </div>
              <div style={{ flex: 1, background: 'var(--border)', borderRadius: 4, height: 6 }}>
                <div style={{
                  width: item.porcentaje + '%',
                  background: '#60A5FA',
                  height: '100%',
                  borderRadius: 4,
                  transition: 'width 0.4s ease'
                }} />
              </div>
              <div style={{ fontSize: 12, color: 'var(--muted)', width: 90, textAlign: 'right', flexShrink: 0 }}>
                {item.cuenta} ({item.porcentaje}%)
              </div>
            </div>
          ))}
        </div>
      )}

      {groupFilter && (
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 12, padding: '6px 12px', background: 'var(--surface)', borderRadius: 8, width: 'fit-content' }}>
          <div style={{ width: 8, height: 8, borderRadius: '50%', background: groups.find(g => g.id === groupFilter)?.color || 'var(--violet)' }} />
          <span style={{ fontSize: 13, color: 'var(--text)' }}>
            Filtrado por: <strong>{groups.find(g => g.id === groupFilter)?.name}</strong>
          </span>
          <button style={{ background: 'none', border: 'none', cursor: 'pointer', color: 'var(--muted)', display: 'flex', padding: 2 }} onClick={() => setGroupFilter(null)}>
            <IcoX />
          </button>
        </div>
      )}

      {invitations.filter(inv => inv.status === 'PENDING').length > 0 && (
        <div style={{ marginBottom: 16 }}>
          <div className={styles.sectionTitle} style={{ fontSize: 13, marginBottom: 8 }}>
            Invitaciones pendientes de aceptar
          </div>
          {invitations.filter(inv => inv.status === 'PENDING').map(inv => (
            <div key={inv.id} className={styles.inviteBanner} style={{ marginBottom: 8 }}>
              <div className={styles.inviteBannerLeft}>
                <div className={styles.inviteBannerTitle}>{inv.invitedEmail}</div>
                <div className={styles.inviteBannerDesc}>Enviada el {fmtDate(inv.createdAt)}</div>
              </div>
              <div className={styles.inviteRow}>
                <button
                  className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
                  onClick={() => navigator.clipboard.writeText(`${window.location.origin}/invite/${inv.token}`)}
                >
                  <IcoCopy />
                  Copiar enlace
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      <div className={styles.sectionHead}>
        <div className={styles.sectionTitle}>
          Participantes inscritos
          {groupFilter && <span style={{ fontWeight: 400, fontSize: 13, color: 'var(--muted)', marginLeft: 8 }}>({displayedEnrollments.length} de {enrollments.length})</span>}
        </div>
      </div>

      {enrollments.length === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyIcon}><IcoPerson /></div>
          <div className={styles.emptyTitle}>Sin participantes todavia</div>
          <div className={styles.emptyDesc}>Comparte el enlace de invitacion para que los participantes puedan unirse.</div>
          <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
            onClick={() => setInviteModal(true)}>
            <IcoLink />
            Ver enlace de invitacion
          </button>
        </div>
      ) : displayedEnrollments.length === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyIcon}><IcoPerson /></div>
          <div className={styles.emptyTitle}>Sin participantes en este grupo</div>
          <div className={styles.emptyDesc}>
            Los participantes inscritos sin grupo pueden ser asignados desde la tabla completa.
          </div>
          <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`} onClick={() => setGroupFilter(null)}>
            Ver todos
          </button>
        </div>
      ) : (
        <div className={styles.tableWrapper}>
          <table className={styles.dataTable}>
            <thead>
              <tr>
                <th>Participante</th>
                {exp.designType === 'WITHIN_SUBJECTS' && <th>Secuencia asignada</th>}
                {exp.designType !== 'WITHIN_SUBJECTS' && <th>Grupo</th>}
                <th>Estado</th>
                <th>Fecha inscripcion</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {displayedEnrollments.map(enroll => {
                const assignedGroup = groups.find(g => g.id === enroll.groupId)
                return (
                  <tr key={enroll.id}>
                    <td>
                      <div className={styles.participantName}>Participante #{enroll.participantId}</div>
                      <div className={styles.participantEmail}>{enroll.consentSignedAt ? `Consentimiento: ${fmtDate(enroll.consentSignedAt)}` : '—'}</div>
                    </td>
                    {exp.designType === 'WITHIN_SUBJECTS' && (
                      <td style={{ fontSize: 12, color: 'var(--muted)', maxWidth: 200 }}>
                        {mostrarSecuencia(enroll.phaseSequence, phases)}
                      </td>
                    )}
                    {exp.designType !== 'WITHIN_SUBJECTS' && (
                      <td>
                        <select
                          disabled={exp.designType === 'FACTORIAL_2X2'}
                          style={{ fontSize: 12.5, padding: '3px 6px', borderRadius: 6, border: '1px solid var(--border)', background: 'var(--surface)', color: assignedGroup ? assignedGroup.color || 'var(--violet)' : 'var(--muted)', cursor: 'pointer' }}
                          value={enroll.groupId || ''}
                          onChange={async (e) => {
                            const newGroupId = e.target.value ? parseInt(e.target.value) : null
                            try {
                              const updated = await assignGroup(enroll.id, newGroupId)
                              setEnrollments(prev => prev.map(en => en.id === updated.id ? updated : en))
                            } catch (error) {
                              alert(error.message || 'Error al cambiar el grupo')
                            }
                          }}
                        >
                          <option value="">Sin grupo</option>
                          {groups.map(g => (
                            <option key={g.id} value={g.id}>{g.name}</option>
                          ))}
                        </select>
                      </td>
                    )}
                    <td>
                      <span className={`${styles.pStatusBadge} ${styles[ENROLL_STATUS_CSS[enroll.status] || 'ePending']}`}>
                        {ENROLL_STATUS_LABEL[enroll.status] || enroll.status}
                      </span>
                    </td>
                    <td className={styles.tdMuted}>
                      {enroll.enrolledAt ? fmtDate(enroll.enrolledAt) : '—'}
                    </td>
                    <td>
                      <button
                        className={styles.iconBtn}
                        style={{ color: 'var(--red, #f87171)' }}
                        title="Eliminar participante"
                        onClick={() => setConfirmModal({
                          open: true,
                          title: 'Eliminar participante',
                          desc: `¿Seguro que quieres eliminar al participante #${enroll.participantId} del estudio? Se borrarán también todas sus respuestas. Esta acción no se puede deshacer.`,
                          danger: true,
                          onConfirm: async () => {
                            await forceDeleteEnrollment(enroll.id)
                            setEnrollments(prev => prev.filter(e => e.id !== enroll.id))
                            setConfirmModal(c => ({ ...c, open: false }))
                          }
                        })}
                      >
                        <IcoTrash />
                      </button>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
