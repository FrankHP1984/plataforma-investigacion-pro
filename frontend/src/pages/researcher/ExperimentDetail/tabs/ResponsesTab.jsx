import styles from '../ExperimentDetail.module.css'
import { IcoDownload, IcoWave } from '../icons'

export default function ResponsesTab({ detail }) {
  const { id, navigate, phases, enrollments, totalQuestions } = detail

  const activeEnrollments = enrollments.filter(e => e.status === 'ACTIVE').length
  const completedEnrollments = enrollments.filter(e => e.status === 'COMPLETED' || e.status === 'ACTIVE').length

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Respuestas recogidas</div>
          <div className={styles.sectionDesc}>Datos acumulados de todos los participantes en todas las fases.</div>
        </div>
        <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
          onClick={() => navigate(`/experiments/${id}/analytics`)}>
          <IcoDownload />
          Ver analytics completo
        </button>
      </div>

      {completedEnrollments === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyIcon}><IcoWave /></div>
          <div className={styles.emptyTitle}>Sin respuestas todavia</div>
          <div className={styles.emptyDesc}>
            Las respuestas apareceran aqui cuando los participantes completen las fases del estudio.
          </div>
        </div>
      ) : (
        <div className={styles.responsesTop}>
          {[
            { val: completedEnrollments * totalQuestions, label: 'Respuestas totales' },
            { val: `${Math.round((completedEnrollments / Math.max(enrollments.length,1)) * 100)}%`, label: 'Tasa de completado', cyan: true },
            { val: `${activeEnrollments}/${enrollments.length}`, label: 'Participantes activos' },
            { val: phases[0]?.name || '—', label: 'Fase actual' },
          ].map(s => (
            <div key={s.label} className={styles.rStatCard}>
              <div className={`${styles.rStatVal} ${s.cyan ? styles.rStatCyan : ''}`}>{s.val}</div>
              <div className={styles.rStatLabel}>{s.label}</div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
