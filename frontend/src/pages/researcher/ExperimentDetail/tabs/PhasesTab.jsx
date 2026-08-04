import styles from '../ExperimentDetail.module.css'
import { IcoPlus, IcoEdit, IcoTrash, IcoDoc, IcoList } from '../icons'
import { fmtDate, getPhaseBadge, obtenerEstadoFase, ESTADO_FASE_CONFIG, DESIGN_PHASE_DESC } from '../helpers'
import DesignTypeBanner from '../components/DesignTypeBanner'

export default function PhasesTab({ detail }) {
  const { exp, phases, groups, questions, setPhaseModal, deletePhase, setActiveTab, setActivePhaseQ } = detail

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Fases del experimento</div>
          <div className={styles.sectionDesc}>{DESIGN_PHASE_DESC[exp.designType] || 'Define las etapas temporales del estudio.'}</div>
        </div>
        <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
          onClick={() => setPhaseModal({ open: true, initial: null })}>
          <IcoPlus />
          Añadir fase
        </button>
      </div>

      <DesignTypeBanner designType={exp.designType} />

      {phases.length === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyIcon}><IcoList /></div>
          <div className={styles.emptyTitle}>Sin fases todavia</div>
          <div className={styles.emptyDesc}>Crea la primera fase para organizar las etapas de tu experimento.</div>
          <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
            onClick={() => setPhaseModal({ open: true, initial: null })}>
            <IcoPlus />
            Añadir primera fase
          </button>
        </div>
      ) : (
        <div className={styles.phasesList}>
          {phases.map((phase, i) => {
            const pretestLabel = exp.designType === 'PRETEST_POSTTEST'
              ? (i === 0 ? 'Pretest' : 'Postest')
              : null
            return (
            <div key={phase.id}>
              <div className={styles.phaseCard}>
                <div className={styles.phaseNum}>{phase.phaseOrder}</div>
                <div className={styles.phaseInfo}>
                  <div className={styles.phaseName}>
                    {phase.name}
                    {pretestLabel && (
                      <span style={{ marginLeft: 8, fontSize: 11, fontWeight: 600, padding: '2px 7px', borderRadius: 4, background: i === 0 ? 'var(--violet)22' : 'var(--cyan)22', color: i === 0 ? 'var(--violet)' : 'var(--cyan)' }}>
                        {pretestLabel}
                      </span>
                    )}
                    {(exp.designType === 'BETWEEN_SUBJECTS' || exp.designType === 'MIXED_SUBJECTS' || exp.designType === 'FACTORIAL_2X2') && (() => {
                      const phaseGroup = groups.find(g => g.id === phase.groupId)
                      if (phaseGroup) {
                        return (
                          <span style={{ marginLeft: 8, fontSize: 11, fontWeight: 600, padding: '2px 7px', borderRadius: 4, background: (phaseGroup.color || '#6C4DE6') + '22', color: phaseGroup.color || '#6C4DE6' }}>
                            {phaseGroup.name}
                          </span>
                        )
                      }
                      return (
                        <span style={{ marginLeft: 8, fontSize: 11, fontWeight: 500, padding: '2px 7px', borderRadius: 4, background: 'var(--surface)', color: 'var(--muted)' }}>
                          Común
                        </span>
                      )
                    })()}
                  {(() => {
                    const badge = getPhaseBadge(exp.designType, i)
                    if (!badge) return null
                    return (
                      <span style={{ marginLeft: 8, fontSize: 11, fontWeight: 600, padding: '2px 7px', borderRadius: 4, background: badge.bg, color: badge.color }}>
                        {badge.label}
                      </span>
                    )
                  })()}
                  {exp.designType === 'LONGITUDINAL' && (() => {
                    const estado = obtenerEstadoFase(phase)
                    const config = ESTADO_FASE_CONFIG[estado]
                    if (!config.label) return null
                    return (
                      <span style={{ marginLeft: 8, fontSize: 11, fontWeight: 600, padding: '2px 7px', borderRadius: 4, background: config.bg, color: config.color }}>
                        {config.label}
                      </span>
                    )
                  })()}
                  </div>
                  <div className={styles.phaseMeta}>
                    {phase.startDate && <span>{fmtDate(phase.startDate)} — {fmtDate(phase.endDate)}</span>}
                    {phase.startDate && <span>·</span>}
                    <span>{questions[phase.id] ? questions[phase.id].length : phase.questionCount} preguntas</span>
                    {phase.measurementKey && <span>Â· Medicion: {phase.measurementKey}</span>}
                    {phase.prerequisitePhaseIds?.length > 0 && <span>Â· {phase.prerequisitePhaseIds.length} requisito(s)</span>}
                  </div>
                </div>
                <div className={styles.phaseRight}>
                  <button className={styles.phaseQBtn}
                    onClick={() => { setActiveTab('questions'); setActivePhaseQ(phase.id) }}>
                    <IcoDoc />
                    Ver preguntas
                  </button>
                  <button className={styles.iconBtn}
                    onClick={() => setPhaseModal({ open: true, initial: phase })}>
                    <IcoEdit />
                  </button>
                  <button className={`${styles.iconBtn} ${styles.iconBtnRed}`}
                    onClick={() => deletePhase(phase)}>
                    <IcoTrash />
                  </button>
                </div>
              </div>
              {i < phases.length - 1 && (
                <div className={styles.phaseConnector}>
                  <div className={styles.phaseConnectorLine} />
                </div>
              )}
            </div>
          )})}
        </div>
      )}
    </div>
  )
}
