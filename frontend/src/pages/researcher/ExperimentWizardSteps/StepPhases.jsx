import styles from '../ExperimentWizard.module.css'
import { IcoPlus, IcoEdit, IcoTrash } from './icons'
import { DESIGN_TIPS, fmtDate } from './helpers'

export default function StepPhases({ wizard }) {
  const { basic, phases, openPhaseModal, deletePhase } = wizard

  return (
    <>
      <div className={styles.stepHeader}>
        <div className={styles.stepEyebrow}>Paso 2 de 5</div>
        <h1 className={styles.stepTitle}>Fases del experimento</h1>
        <p className={styles.stepDesc}>Divide el experimento en fases temporales. Cada fase tendra su propio cuestionario.</p>
      </div>

      <div className={styles.phasesList}>
        {phases.map((p, i) => (
          <div key={p.id}>
            <div className={styles.phaseCard}>
              <div className={styles.phaseCardHeader}>
                <div className={styles.phaseNum}>{i + 1}</div>
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className={styles.phaseCardName}>{p.name}</div>
                  <div className={styles.phaseCardMeta}>
                    {p.startDate ? `${fmtDate(p.startDate)}${p.endDate ? ' — ' + fmtDate(p.endDate) : ''}` : 'Sin fechas definidas'}
                  </div>
                </div>
                <div className={styles.phaseCardActions}>
                  <button className={styles.iconBtn} onClick={() => openPhaseModal(p)}><IcoEdit /></button>
                  <button className={`${styles.iconBtn} ${styles.iconBtnDanger}`} onClick={() => deletePhase(p.id)}><IcoTrash /></button>
                </div>
              </div>
              {p.description && <div className={styles.phaseExpandInner}>{p.description}</div>}
            </div>
            {i < phases.length - 1 && (
              <div className={styles.phaseConnector}><div className={styles.phaseConnectorLine} /></div>
            )}
          </div>
        ))}
      </div>

      <button className={styles.addBtn} onClick={() => openPhaseModal()}>
        <IcoPlus />Añadir fase
      </button>
      <div className={styles.tipBox}>
        <strong>Consejo:</strong> {DESIGN_TIPS[basic.design]}
      </div>
    </>
  )
}
