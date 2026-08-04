import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuthContext } from '../../context/AuthContext'
import { useExperiments } from '../../hooks/useExperiments'
import { isRequired, isDateRangeValid, firstError } from '../../utils/validation'
import styles from './Dashboard.module.css'

/* ─── SVG icons ─── */
const IconExperiments = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M9 3H5a2 2 0 0 0-2 2v4m6-6h10a2 2 0 0 1 2 2v4M9 3v18m0 0h10a2 2 0 0 0 2-2V9M9 21H5a2 2 0 0 1-2-2V9m0 0h18"/>
  </svg>
)
const IconParticipants = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
    <circle cx="9" cy="7" r="4"/>
    <path d="M23 21v-2a4 4 0 0 0-3-3.87"/>
    <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
  </svg>
)
const IconResponses = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
  </svg>
)
const IconShield = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
  </svg>
)
const IconPlus = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="12" y1="5" x2="12" y2="19"/>
    <line x1="5" y1="12" x2="19" y2="12"/>
  </svg>
)
const IconChevronRight = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <polyline points="9 18 15 12 9 6"/>
  </svg>
)
const IconPlug = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M9 2v6M15 2v6M6 8h12l-1 5a5 5 0 0 1-10 0L6 8z"/>
    <path d="M12 17v5"/>
  </svg>
)
const IconArrowRight = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="5" y1="12" x2="19" y2="12"/>
    <polyline points="12 5 19 12 12 19"/>
  </svg>
)
const IconX = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="18" y1="6" x2="6" y2="18"/>
    <line x1="6" y1="6" x2="18" y2="18"/>
  </svg>
)
/* ─── Helpers ─── */
function getGreeting() {
  const h = new Date().getHours()
  if (h < 12) return 'Buenos días'
  if (h < 20) return 'Buenas tardes'
  return 'Buenas noches'
}

const STATUS_LABEL = {
  DRAFT:    'Borrador',
  ACTIVE:   'Activo',
  PAUSED:   'Pausado',
  FINISHED: 'Finalizado',
}
const STATUS_CLASS = {
  DRAFT:    'draft',
  ACTIVE:   'active',
  PAUSED:   'paused',
  FINISHED: 'finished',
}

/* ─── New Experiment Modal ─── */
function NewExperimentModal({ open, onClose, onCreate }) {
  const [form, setForm] = useState({
    title: '',
    design: 'PRETEST_POSTTEST',
    startDate: '',
    endDate: '',
  })
  const [loading, setLoading] = useState(false)
  const [error, setError]     = useState('')

  const handleChange = e => {
    setForm(f => ({ ...f, [e.target.name]: e.target.value }))
    setError('')
  }

  const handleSubmit = async e => {
    e.preventDefault()
    const validationError = firstError(
      isRequired(form.title, 'El título'),
      isDateRangeValid(form.startDate, form.endDate),
    )
    if (validationError) { setError(validationError); return }
    setLoading(true)
    try {
      await onCreate({
        title: form.title.trim(),
        design: form.design,
        startDate: form.startDate ? form.startDate + ':00' : undefined,
        endDate:   form.endDate   ? form.endDate   + ':00' : undefined,
      })
      setForm({ title: '', design: 'PRETEST_POSTTEST', startDate: '', endDate: '' })
      onClose()
    } catch (error) {
      console.log('Error creando experimento:', error)
      setError(error.message || 'No se pudo crear el experimento')
      setLoading(false)
    }
  }

  if (!open) return null

  return (
    <div className={styles.overlay} onClick={e => e.target === e.currentTarget && onClose()}>
      <div className={styles.modal}>
        <div className={styles.modalHead}>
          <span className={styles.modalTitle}>Nuevo experimento</span>
          <button className={styles.modalClose} onClick={onClose} aria-label="Cerrar">
            <IconX />
          </button>
        </div>
        <p className={styles.modalSub}>
          Crea un nuevo experimento y empieza a configurarlo paso a paso.
        </p>

        <form onSubmit={handleSubmit}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel} htmlFor="new-exp-title">Titulo del experimento</label>
            <input
              id="new-exp-title"
              className={styles.formInput}
              name="title"
              value={form.title}
              onChange={handleChange}
              placeholder="Ej. Efecto del ejercicio en la atencion sostenida"
              autoFocus
            />
          </div>

          <div className={styles.formGroup}>
            <label className={styles.formLabel} htmlFor="new-exp-design">Estrategia principal de ejecución</label>
            <select
              id="new-exp-design"
              className={styles.formInput}
              name="design"
              value={form.design}
              onChange={handleChange}
            >
              <option value="PRETEST_POSTTEST">Pretest-Postest</option>
              <option value="BETWEEN_SUBJECTS">Entre grupos</option>
              <option value="WITHIN_SUBJECTS">Intra sujeto</option>
              <option value="MIXED_SUBJECTS">Mixto (entre + intra sujeto)</option>
              <option value="FACTORIAL_2X2">Factorial 2×2 entre sujetos</option>
              <option value="LONGITUDINAL">Longitudinal</option>
              <option value="CROSS_SECTIONAL">Transversal</option>
            </select>
            <div style={{ marginTop: 6, color: 'var(--muted)', fontSize: 12, lineHeight: 1.45 }}>
              Si asignas participantes a brazos, elige Entre grupos aunque también haya pretest,
              postest o seguimientos; esos momentos se configuran después como fases.
            </div>
          </div>

          <div className={styles.formRow}>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="new-exp-start">Fecha y hora de inicio</label>
              <input
                id="new-exp-start"
                className={styles.formInput}
                type="datetime-local"
                name="startDate"
                value={form.startDate}
                onChange={handleChange}
              />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="new-exp-end">Fecha y hora de fin</label>
              <input
                id="new-exp-end"
                className={styles.formInput}
                type="datetime-local"
                name="endDate"
                value={form.endDate}
                onChange={handleChange}
              />
            </div>
          </div>

          {error && <p className={styles.formError}>{error}</p>}

          <div className={styles.modalFooter}>
            <button
              type="button"
              className={`${styles.btnModal} ${styles.btnGhost}`}
              onClick={onClose}
            >
              Cancelar
            </button>
            <button
              type="submit"
              className={`${styles.btnModal} ${styles.btnPrimary}`}
              disabled={loading}
            >
              {loading ? 'Creando...' : 'Crear experimento'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

/* ─── Main Dashboard component ─── */
export default function Dashboard() {
  const { user }                        = useAuthContext()
  const { experiments, loading, create } = useExperiments()
  const navigate                        = useNavigate()
  const [showModal, setShowModal]       = useState(false)
  const firstName   = user?.name?.split(' ')[0] || 'Investigador'
  const greeting    = getGreeting()

  const totalExp    = experiments.length
  const activeExps  = experiments.filter(e => e.status === 'ACTIVE').length
  const finishedExps = experiments.filter(e => e.status === 'FINISHED').length

  const draftExps   = experiments.filter(e => e.status === 'DRAFT')
  const activeDraft = draftExps[0]

  const handleCreate = async (data) => {
    await create(data)
  }

  return (
    <>
      {/* Topbar */}
      <div className={styles.topbar}>
        <div className={styles.breadcrumb}>
          <span className={`${styles.breadcrumbItem} ${styles.breadcrumbActive}`}>Dashboard</span>
        </div>
        <div className={styles.topbarActions}>
          <button
            className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
            onClick={() => setShowModal(true)}
          >
            <IconPlus />
            Nuevo experimento
          </button>
          {activeDraft && (
            <button
              className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
              onClick={() => navigate(`/experiments/${activeDraft.id}`)}
            >
              <IconChevronRight />
              Continuar borrador
            </button>
          )}
        </div>
      </div>

      {/* Scrollable content */}
      <div className={styles.contenido}>

        {/* Page header */}
        <div className={styles.pageHeader}>
          <div>
            <button className={styles.backLink} onClick={() => navigate('/')}>
              ← Volver al inicio
            </button>
            <h1 className={styles.title}>{greeting}, {firstName}</h1>
            <p className={styles.subtitulo}>Aquí tienes un resumen de tus experimentos activos</p>
          </div>
        </div>

        {/* Integración MCP — banner compacto que enlaza a la página dedicada */}
        <div
          className={styles.card}
          style={{
            borderColor: 'var(--violet)', marginBottom: 24, padding: '16px 20px',
            display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 16
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <div style={{
              width: 36, height: 36, borderRadius: 10, background: 'rgba(108,77,230,0.12)',
              color: 'var(--violet)', display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0
            }}>
              <IconPlug />
            </div>
            <div>
              <div style={{ fontSize: 13.5, fontWeight: 700, color: 'var(--text)' }}>Conecta tu asistente de IA (MCP)</div>
              <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>Diseña, audita y configura estudios rigurosos desde Claude u otro cliente compatible.</div>
            </div>
          </div>
          <button
            className={`${styles.btnSm} ${styles.btnSmPrimary}`}
            style={{ flexShrink: 0 }}
            onClick={() => navigate('/integracion-ia')}
          >
            Configurar
            <IconArrowRight />
          </button>
        </div>

        {/* Stats row */}
        <div className={styles.statsRow}>
          <div className={styles.statCard}>
            <div className={styles.statCardTop}>
              <span className={styles.statLabel}>Experimentos</span>
              <div className={`${styles.statIcon} ${styles.statIconViolet}`}>
                <IconExperiments />
              </div>
            </div>
            <div className={styles.statValue}>{totalExp}</div>
            <div className={styles.statDelta}>
              {totalExp === 0 ? 'Ningún experimento aún' : `${totalExp} en total`}
            </div>
          </div>

          <div className={styles.statCard}>
            <div className={styles.statCardTop}>
              <span className={styles.statLabel}>Activos</span>
              <div className={`${styles.statIcon} ${styles.statIconCyan}`}>
                <IconParticipants />
              </div>
            </div>
            <div className={styles.statValue}>{activeExps}</div>
            <div className={styles.statDelta}>
              {activeExps === 0 ? 'Ningún experimento activo' : 'en ejecución ahora'}
            </div>
          </div>

          <div className={styles.statCard}>
            <div className={styles.statCardTop}>
              <span className={styles.statLabel}>Finalizados</span>
              <div className={`${styles.statIcon} ${styles.statIconBlue}`}>
                <IconResponses />
              </div>
            </div>
            <div className={styles.statValue}>{finishedExps}</div>
            <div className={styles.statDelta}>
              {finishedExps === 0 ? 'Ninguno completado aún' : 'experimentos completados'}
            </div>
          </div>

          <div className={styles.statCard}>
            <div className={styles.statCardTop}>
              <span className={styles.statLabel}>Borradores</span>
              <div className={`${styles.statIcon} ${styles.statIconGray}`}>
                <IconShield />
              </div>
            </div>
            <div className={`${styles.statValue} ${styles.statValueCyan}`}>{draftExps.length}</div>
            <div className={styles.statDelta}>
              {draftExps.length === 0 ? 'Sin borradores pendientes' : 'pendientes de configurar'}
            </div>
          </div>
        </div>

        {/* Two-column layout */}
        <div>

          {/* Experiments card */}
          <div className={styles.card}>
            <div className={styles.cardHeader}>
              <span className={styles.cardTitle}>Mis experimentos</span>
            </div>

            {loading ? (
              <div className={styles.emptyState}>
                <p className={styles.emptyDesc}>Cargando...</p>
              </div>
            ) : experiments.length === 0 ? (
              <div className={styles.emptyState}>
                <div className={styles.emptyIcon}><IconPlus /></div>
                <div className={styles.emptyTitle}>Crea tu primer experimento</div>
                <div className={styles.emptyDesc}>
                  Todavia no tienes ningun experimento. Empieza creando uno ahora.
                </div>
                <button
                  className={`${styles.btnSm} ${styles.btnSmPrimary}`}
                  onClick={() => setShowModal(true)}
                >
                  <IconPlus />
                  Nuevo experimento
                </button>
              </div>
            ) : (
              <>
                {experiments.map(exp => (
                  <div
                    key={exp.id}
                    className={styles.expItem}
                    onClick={() => navigate(`/experiments/${exp.id}`)}
                  >
                    <div
                      className={styles.expColor}
                      style={{
                        background: exp.status === 'ACTIVE' ? 'var(--cyan)' : 'var(--violet)',
                      }}
                    />
                    <div className={styles.expInfo}>
                      <div className={styles.expTitle}>{exp.title}</div>
                      <div className={styles.expMeta}>
                        <span>{exp.designType || 'Sin diseño'}</span>
                        {exp.startDate && (
                          <>
                            <span className={styles.expMetaSep}>·</span>
                            <span>{new Date(exp.startDate).toLocaleDateString('es-ES')}</span>
                          </>
                        )}
                      </div>
                    </div>
                    <div className={styles.expRight}>
                      <span className={`${styles.statusBadge} ${styles[STATUS_CLASS[exp.status] || 'draft']}`}>
                        {STATUS_LABEL[exp.status] || exp.status}
                      </span>
                    </div>
                  </div>
                ))}
              </>
            )}
          </div>

        </div>
      </div>

      {/* New experiment modal */}
      <NewExperimentModal
        open={showModal}
        onClose={() => setShowModal(false)}
        onCreate={handleCreate}
      />
    </>
  )
}
