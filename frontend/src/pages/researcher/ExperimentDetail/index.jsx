import { useParams, Link } from 'react-router-dom'
import { useExperimentDetail } from '../../../hooks/useExperimentDetail'
import styles from './ExperimentDetail.module.css'

import ConfirmModal from './modals/ConfirmModal'
import PhaseModal from './modals/PhaseModal'
import GroupModal from './modals/GroupModal'
import QuestionModal from './modals/QuestionModal'
import InviteLinkModal from './modals/InviteLinkModal'

import PhasesTab from './tabs/PhasesTab'
import GroupsTab from './tabs/GroupsTab'
import QuestionsTab from './tabs/QuestionsTab'
import ScalesTab from './tabs/ScalesTab'
import ParticipantsTab from './tabs/ParticipantsTab'
import ResponsesTab from './tabs/ResponsesTab'
import MixedDesignTab from './tabs/MixedDesignTab'
import FactorialDesignTab from './tabs/FactorialDesignTab'
import AllocationTab from './tabs/AllocationTab'
import TeamTab from './tabs/TeamTab'
import DocumentationTab from './tabs/DocumentationTab'
import ProtocolTab from './tabs/ProtocolTab'
import EthicsTab from './tabs/EthicsTab'
import ComplianceTab from './tabs/ComplianceTab'

import { IcoTrash, IcoLink, IcoPlay, IcoPause, IcoCal, IcoChev, IcoDoc, IcoList, IcoPeople, IcoPerson, IcoWave, IcoX } from './icons'
import { STATUS_LABEL, STATUS_CSS, DESIGN_LABEL, fmtDate } from './helpers'

const TAB_COMPONENTS = {
  phases: PhasesTab,
  groups: GroupsTab,
  questions: QuestionsTab,
  scales: ScalesTab,
  participants: ParticipantsTab,
  responses: ResponsesTab,
  mixed: MixedDesignTab,
  factorial: FactorialDesignTab,
  allocation: AllocationTab,
  team: TeamTab,
  documentation: DocumentationTab,
  protocol: ProtocolTab,
  ethics: EthicsTab,
  compliance: ComplianceTab,
}

export default function ExperimentDetail() {
  const { id } = useParams()
  const detail = useExperimentDetail(id)
  const {
    exp, phases, groups, enrollments, activeTab, setActiveTab, loading, error,
    phaseModal, setPhaseModal, groupModal, setGroupModal, questionModal, setQuestionModal,
    inviteModal, setInviteModal, confirmModal, setConfirmModal,
    statusLoading, launchError, setLaunchError, setInvitations,
    totalQuestions, handleDeleteExperiment, handleStatusChange,
    savePhase, saveGroup, saveQuestion, navigate,
  } = detail

  if (loading) return (
    <div className={styles.loadingState}>
      <div className={styles.loadingText}>Cargando experimento...</div>
    </div>
  )

  if (error || !exp) return (
    <div className={styles.loadingState}>
      <div className={styles.loadingText} style={{ color: 'var(--danger)' }}>{error || 'Experimento no encontrado'}</div>
      <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`} onClick={() => navigate('/experiments')} style={{ marginTop: 16 }}>
        Volver
      </button>
    </div>
  )

  const statusCss = STATUS_CSS[exp.status] || 'draft'
  const isActive  = exp.status === 'ACTIVE'
  const isDraft   = exp.status === 'DRAFT'

  const tabs = [
    { id: 'phases',       label: 'Fases',         icon: <IcoList />,   count: phases.length },
    { id: 'groups',       label: 'Grupos',         icon: <IcoPeople />, count: groups.length },
    { id: 'questions',    label: 'Preguntas',      icon: <IcoDoc />,    count: totalQuestions },
    { id: 'scales',       label: 'Escalas',        icon: <IcoList />,   count: null },
    { id: 'participants', label: 'Participantes',  icon: <IcoPerson />, count: enrollments.length },
    { id: 'responses',    label: 'Respuestas',     icon: <IcoWave />,   count: null },
    { id: 'documentation', label: 'Documentación', icon: <IcoDoc />,    count: null },
    { id: 'protocol',     label: 'Protocolo',      icon: <IcoDoc />,    count: null },
    { id: 'ethics',       label: 'Ética',          icon: <IcoDoc />,    count: null },
    { id: 'compliance',   label: 'Evidencias',     icon: <IcoList />,   count: null },
    { id: 'team',         label: 'Equipo',         icon: <IcoPerson />, count: null },
  ]
  if (exp.designType === 'MIXED_SUBJECTS') {
    tabs.splice(2, 0, { id: 'mixed', label: 'Diseño mixto', icon: <IcoWave />, count: null })
  }
  if (exp.designType === 'FACTORIAL') {
    tabs.splice(1, 0, { id: 'factorial', label: 'Factorial', icon: <IcoWave />, count: null })
  }
  if (exp.designType === 'BETWEEN_SUBJECTS') {
    tabs.splice(2, 0, { id: 'allocation', label: 'Aleatorización', icon: <IcoWave />, count: null })
  }

  const TabComponent = TAB_COMPONENTS[activeTab]

  return (
    <>
      {/* ─── Topbar ─── */}
      <div className={styles.topbar}>
        <div className={styles.breadcrumb}>
          <Link to="/dashboard" className={styles.breadcrumbItem}>Experimentos</Link>
          <span className={styles.breadcrumbSep}><IcoChev /></span>
          <span className={`${styles.breadcrumbItem} ${styles.breadcrumbActive}`}>
            {exp.title.length > 40 ? exp.title.slice(0, 40) + '...' : exp.title}
          </span>
        </div>
        <div className={styles.topbarActions}>
          <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
            onClick={() => setInviteModal(true)}>
            <IcoLink />
            Enlace de invitacion
          </button>
          {isDraft && (
            <button className={`${styles.topbarBtn} ${styles.topbarBtnDanger}`}
              onClick={handleDeleteExperiment}>
              <IcoTrash />
              Eliminar
            </button>
          )}
          {isDraft && (
            <button className={`${styles.topbarBtn} ${styles.topbarBtnSuccess}`}
              onClick={() => handleStatusChange('ACTIVE')} disabled={statusLoading}>
              <IcoPlay />
              Activar experimento
            </button>
          )}
          {isActive && (
            <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
              onClick={() => handleStatusChange('FINISHED')} disabled={statusLoading}>
              <IcoPause />
              Finalizar
            </button>
          )}
        </div>
      </div>

      {/* ─── Scrollable content ─── */}
      <div className={styles.content}>

        {/* Experiment header */}
        <div className={styles.expHeader}>
          <div className={styles.expHeaderTop}>
            <div className={styles.expHeaderLeft}>
              <div className={styles.expStatusRow}>
                <span className={`${styles.statusBadge} ${styles[statusCss]}`}>
                  <span className={`${styles.statusDot} ${isActive ? styles.statusDotPulse : ''}`} />
                  {STATUS_LABEL[exp.status] || exp.status}
                </span>
                <span className={styles.designTag}>{DESIGN_LABEL[exp.designType] || exp.designType}</span>
              </div>
              <h1 className={styles.expTitle}>{exp.title}</h1>
              <div className={styles.expDates}>
                <IcoCal />
                {exp.startDate ? fmtDate(exp.startDate) : 'Sin fecha de inicio'}
                {exp.endDate ? ` — ${fmtDate(exp.endDate)}` : ''}
              </div>
            </div>
          </div>

          {/* Mini stats */}
          <div className={styles.miniStats}>
            {[
              { val: phases.length,       label: 'Fases' },
              { val: groups.length,       label: 'Grupos' },
              { val: totalQuestions,      label: 'Preguntas' },
              { val: enrollments.length,  label: 'Participantes' },
              { val: enrollments.filter(e => e.status === 'COMPLETED' || e.status === 'ACTIVE').length, label: 'Respuestas', cyan: true },
            ].map(s => (
              <div key={s.label} className={styles.miniStat}>
                <div className={`${styles.miniStatVal} ${s.cyan ? styles.miniStatCyan : ''}`}>{s.val}</div>
                <div className={styles.miniStatLabel}>{s.label}</div>
              </div>
            ))}
          </div>

          {/* Tab bar */}
          <div className={styles.tabBar}>
            {tabs.map(t => (
              <button
                key={t.id}
                className={`${styles.tab} ${activeTab === t.id ? styles.tabActive : ''}`}
                onClick={() => setActiveTab(t.id)}
              >
                {t.icon}
                {t.label}
                {t.count !== null && t.count > 0 && (
                  <span className={styles.tabCount}>{t.count}</span>
                )}
              </button>
            ))}
          </div>
        </div>

        {/* ─── Tab content ─── */}
        <div className={styles.tabContent}>
          <TabComponent detail={detail} />
        </div>
      </div>

      {/* ─── Modals ─── */}
      <PhaseModal
        open={phaseModal.open}
        initial={phaseModal.initial}
        designType={exp?.designType}
        groups={groups}
        phases={phases}
        onClose={() => setPhaseModal({ open: false, initial: null })}
        onSave={savePhase}
      />
      <GroupModal
        open={groupModal.open}
        initial={groupModal.initial}
        onClose={() => setGroupModal({ open: false, initial: null })}
        onSave={saveGroup}
      />
      <QuestionModal
        open={questionModal.open}
        initial={questionModal.initial}
        phases={phases}
        defaultPhaseId={detail.activePhaseQ}
        onClose={() => setQuestionModal({ open: false, initial: null })}
        onSave={saveQuestion}
      />
      <InviteLinkModal
        open={inviteModal}
        experimentId={id}
        onClose={() => setInviteModal(false)}
        onCreated={(inv) => setInvitations(prev => [...prev, inv])}
      />
      <ConfirmModal
        {...confirmModal}
        onCancel={() => setConfirmModal(c => ({ ...c, open: false }))}
      />

      {/* ─── Modal de error de lanzamiento ─── */}
      {launchError && (
        <div className={styles.overlay} onClick={() => setLaunchError(null)}>
          <div className={styles.modal} style={{ maxWidth: 440 }} onClick={e => e.stopPropagation()}>
            <div className={styles.modalHead}>
              <span className={styles.modalTitle}>No se pudo completar la acción</span>
              <button className={styles.modalClose} onClick={() => setLaunchError(null)}><IcoX /></button>
            </div>
            <p className={styles.modalSub} style={{ marginBottom: 12 }}>
              Hay que resolver lo siguiente:
            </p>
            <ul style={{ margin: '0 0 20px 0', paddingLeft: 20, display: 'flex', flexDirection: 'column', gap: 8 }}>
              {launchError.map((msg, i) => (
                <li key={i} style={{ fontSize: 13, color: 'var(--muted)', lineHeight: 1.5 }}>
                  {msg}
                </li>
              ))}
            </ul>
            <div className={styles.modalFooter}>
              <button className={`${styles.btnModal} ${styles.btnPrimary}`} onClick={() => setLaunchError(null)}>
                Entendido
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
