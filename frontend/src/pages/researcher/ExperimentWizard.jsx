import { useParams } from 'react-router-dom'
import styles from './ExperimentWizard.module.css'
import { useExperimentWizard } from '../../hooks/useExperimentWizard'
import PhaseModal from './ExperimentDetail/modals/PhaseModal'
import GroupModal from './ExperimentDetail/modals/GroupModal'
import QuestionModal from './ExperimentDetail/modals/QuestionModal'
import { IcoCheck, IcoX, IcoLeft, IcoRight } from './ExperimentWizardSteps/icons'
import StepBasicInfo from './ExperimentWizardSteps/StepBasicInfo'
import StepPhases from './ExperimentWizardSteps/StepPhases'
import StepGroups from './ExperimentWizardSteps/StepGroups'
import StepQuestions from './ExperimentWizardSteps/StepQuestions'
import StepReview from './ExperimentWizardSteps/StepReview'

const STEPS = [
  { n: 1, label: 'Configuracion basica',   sub: (st) => st.basic.title ? 'Completado' : 'Pendiente' },
  { n: 2, label: 'Fases del experimento',  sub: (st) => st.phases.length > 0 ? `${st.phases.length} fases definidas` : 'Pendiente' },
  { n: 3, label: 'Grupos',                 sub: (st) => st.groups.length > 0 ? `${st.groups.length} grupos` : 'Pendiente' },
  { n: 4, label: 'Preguntas',              sub: (st) => { const t = Object.values(st.questions).reduce((a,b) => a + b.length, 0); return t > 0 ? `${t} preguntas` : 'Pendiente' } },
  { n: 5, label: 'Revision y publicacion', sub: () => 'Paso final' },
]

const STEP_COMPONENTS = {
  1: StepBasicInfo,
  2: StepPhases,
  3: StepGroups,
  4: StepQuestions,
  5: StepReview,
}

export default function ExperimentWizard() {
  const { id } = useParams()
  const wizard = useExperimentWizard(id)
  const {
    step, saving, loading, error, navigate,
    basic, phases, groups, activePhaseTab,
    phaseModal, setPhaseModal, groupModal, setGroupModal, questionModal, setQuestionModal,
    savePhase, saveGroup, saveQuestion,
    stateForSubs, getStepState, goTo, handleNext,
  } = wizard

  if (loading) return <div className={styles.loading}>Cargando experimento...</div>
  if (error)   return <div className={styles.loading} style={{ color: 'var(--danger)' }}>{error}</div>

  const StepComponent = STEP_COMPONENTS[step]

  return (
    <div className={styles.page}>

      <div className={styles.topbar}>
        <div className={styles.topbarLeft}>
          <div className={styles.logo}>Plataforma Investigación Pro</div>
          <span className={styles.topbarTitle}>Configurar experimento</span>
        </div>
        <div className={styles.topbarRight}>
          <button className={styles.btnGhostMuted} onClick={wizard.handleFinish} disabled={saving}>
            Guardar borrador
          </button>
          <button className={styles.btnGhost} onClick={() => navigate(`/experiments/${id}`)}>
            <IcoX />
            Salir
          </button>
        </div>
      </div>

      <div className={styles.body}>

        <nav className={styles.stepNav}>
          <div className={styles.stepNavTitle}>Pasos</div>
          {STEPS.map(s => {
            const state2 = getStepState(s.n)
            return (
              <div
                key={s.n}
                className={`${styles.stepItem} ${styles['step' + state2.charAt(0).toUpperCase() + state2.slice(1)]}`}
                onClick={() => goTo(s.n)}
              >
                <div className={`${styles.stepCircle} ${styles['circle' + state2.charAt(0).toUpperCase() + state2.slice(1)]}`}>
                  {state2 === 'done' ? <IcoCheck /> : s.n}
                </div>
                <div>
                  <div className={styles.stepLabel}>{s.label}</div>
                  <div className={styles.stepSub}>{s.sub(stateForSubs)}</div>
                </div>
              </div>
            )
          })}
        </nav>

        <main className={styles.main}>
          <StepComponent wizard={wizard} />
        </main>
      </div>

      <div className={styles.wizardNav}>
        <div className={styles.navStepInfo}>
          Paso <strong>{step}</strong> de <strong>5</strong>
        </div>
        <div className={styles.navBtns}>
          <button className={styles.btnGhost} onClick={() => goTo(step - 1)} disabled={step === 1} style={{ opacity: step === 1 ? 0.35 : 1 }}>
            <IcoLeft />Anterior
          </button>
          <button className={styles.btnPrimary} onClick={handleNext} disabled={saving}>
            {step === 5 ? <><IcoCheck /> Finalizar</> : <>Siguiente <IcoRight /></>}
          </button>
        </div>
      </div>

      {/* ── MODALS ── */}

      <PhaseModal
        open={phaseModal.open}
        initial={phaseModal.editing}
        designType={basic.design}
        groups={groups}
        onClose={() => setPhaseModal({ open: false, editing: null })}
        onSave={savePhase}
      />

      <GroupModal
        open={groupModal.open}
        initial={groupModal.editing}
        onClose={() => setGroupModal({ open: false, editing: null })}
        onSave={saveGroup}
      />

      <QuestionModal
        open={questionModal.open}
        initial={null}
        phases={phases}
        defaultPhaseId={activePhaseTab}
        onClose={() => setQuestionModal({ open: false })}
        onSave={saveQuestion}
      />

    </div>
  )
}
