import styles from '../ExperimentDetail.module.css'
import { IcoPlus, IcoEdit, IcoTrash, IcoDoc, IcoDrag } from '../icons'
import { Q_TYPE_LABEL, Q_TYPE_CSS } from '../helpers'

export default function QuestionsTab({ detail }) {
  const {
    phases, activePhaseQ, setActivePhaseQ, questions, currentQuestions, loadQuestions,
    setQuestionModal, deleteQuestion,
  } = detail

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Preguntas por fase</div>
          <div className={styles.sectionDesc}>Selecciona una fase para ver y editar sus preguntas.</div>
        </div>
        <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
          onClick={() => setQuestionModal({ open: true, initial: null })}
          disabled={phases.length === 0}>
          <IcoPlus />
          Añadir pregunta
        </button>
      </div>

      {phases.length === 0 ? (
        <div className={styles.emptyState}>
          <div className={styles.emptyIcon}><IcoDoc /></div>
          <div className={styles.emptyTitle}>Primero crea fases</div>
          <div className={styles.emptyDesc}>Las preguntas pertenecen a fases. Crea al menos una fase primero.</div>
        </div>
      ) : (
        <>
          <div className={styles.phasePills}>
            {phases.map(phase => (
              <button
                key={phase.id}
                className={`${styles.phasePill} ${activePhaseQ === phase.id ? styles.phasePillActive : ''}`}
                onClick={() => { setActivePhaseQ(phase.id); loadQuestions(phase.id) }}
              >
                {phase.name}
                <span className={styles.phasePillCount}>{(questions[phase.id] || []).length}</span>
              </button>
            ))}
          </div>

          {currentQuestions.length === 0 ? (
            <div className={styles.emptyState}>
              <div className={styles.emptyIcon}><IcoDoc /></div>
              <div className={styles.emptyTitle}>Sin preguntas en esta fase</div>
              <div className={styles.emptyDesc}>Añade la primera pregunta a esta fase del experimento.</div>
              <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
                onClick={() => setQuestionModal({ open: true, initial: null })}>
                <IcoPlus />
                Añadir pregunta
              </button>
            </div>
          ) : (
            <div className={styles.questionsList}>
              {currentQuestions.map((q, i) => (
                <div key={q.id} className={styles.questionRow}>
                  <div className={styles.questionDrag}><IcoDrag /></div>
                  <div className={styles.questionOrder}>{i + 1}</div>
                  <div className={styles.questionBody}>
                    <div className={styles.questionText}>{q.text}</div>
                    <div className={styles.questionTags}>
                      <span className={`${styles.qTypeBadge} ${styles[Q_TYPE_CSS[q.type] || 'typeText']}`}>
                        {Q_TYPE_LABEL[q.type] || q.type}
                      </span>
                      {q.required && <span className={styles.qRequiredBadge}>Obligatoria</span>}
                    </div>
                  </div>
                  <div className={styles.questionActions}>
                    <button className={styles.iconBtn}
                      onClick={() => setQuestionModal({ open: true, initial: { ...q, phaseId: activePhaseQ } })}>
                      <IcoEdit />
                    </button>
                    <button className={`${styles.iconBtn} ${styles.iconBtnRed}`}
                      onClick={() => deleteQuestion(activePhaseQ, q)}>
                      <IcoTrash />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </>
      )}
    </div>
  )
}
