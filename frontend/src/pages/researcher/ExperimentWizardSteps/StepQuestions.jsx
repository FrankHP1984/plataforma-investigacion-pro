import styles from '../ExperimentWizard.module.css'
import { IcoPlus, IcoTrash } from './icons'
import { Q_TYPE_LABELS } from './helpers'

export default function StepQuestions({ wizard }) {
  const {
    phases, activePhaseTab, setActivePhaseTab, questions, currentPhaseQuestions,
    deleteQuestion, openQuestionModal,
  } = wizard

  return (
    <>
      <div className={styles.stepHeader}>
        <div className={styles.stepEyebrow}>Paso 4 de 5</div>
        <h1 className={styles.stepTitle}>Preguntas por fase</h1>
        <p className={styles.stepDesc}>Añade las preguntas que los participantes respondera en cada fase.</p>
      </div>

      {phases.length === 0 ? (
        <div className={styles.emptyBox}>Sin fases definidas. Vuelve al paso 2 para crear fases.</div>
      ) : (
        <>
          <div className={styles.phaseTabBar}>
            {phases.map(p => (
              <button
                key={p.id}
                className={`${styles.phaseTab} ${activePhaseTab === p.id ? styles.phaseTabActive : ''}`}
                onClick={() => setActivePhaseTab(p.id)}
              >
                {p.name}
                <span className={styles.phaseTabCount}>{(questions[p.id] || []).length}</span>
              </button>
            ))}
          </div>

          {currentPhaseQuestions.length === 0 ? (
            <div className={styles.emptyBox}>Esta fase no tiene preguntas. Añade al menos una para poder activar el experimento.</div>
          ) : (
            <div className={styles.questionsList}>
              {currentPhaseQuestions.map((q, i) => (
                <div key={q.id} className={styles.questionCard}>
                  <div className={styles.qOrder}>{i + 1}</div>
                  <div className={styles.qContent}>
                    <div className={styles.qTextPreview}>{q.text}</div>
                    <div className={styles.qMetaRow}>
                      <span className={`${styles.qTypeBadge} ${styles['qt' + q.type]}`}>
                        {Q_TYPE_LABELS[q.type] || q.type}
                      </span>
                      {q.required && <div className={styles.qRequiredDot} title="Obligatoria" />}
                    </div>
                  </div>
                  <div className={styles.qActions}>
                    <button className={`${styles.iconBtn} ${styles.iconBtnDanger}`}
                      onClick={() => deleteQuestion(activePhaseTab, q.id)}>
                      <IcoTrash />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <button className={styles.addBtn} onClick={openQuestionModal}>
            <IcoPlus />Añadir pregunta a &ldquo;{phases.find(p => p.id === activePhaseTab)?.name}&rdquo;
          </button>
          <div className={styles.tipBox} style={{ marginTop: 12 }}>
            Tipos disponibles: Numerica, Escala 1–10, Si/No, Opcion multiple y Texto libre.
          </div>
        </>
      )}
    </>
  )
}
