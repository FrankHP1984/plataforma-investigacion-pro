import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuthContext } from '../../context/AuthContext'
import { updateMe } from '../../api/users'
import styles from './Onboarding.module.css'

/* ─── SVG Icons ─── */
const IconCheck = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round">
    <polyline points="20 6 9 17 4 12"/>
  </svg>
)

const IconArrowRight = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="5" y1="12" x2="19" y2="12"/>
    <polyline points="12 5 19 12 12 19"/>
  </svg>
)

const IconArrowLeft = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="19" y1="12" x2="5" y2="12"/>
    <polyline points="12 19 5 12 12 5"/>
  </svg>
)

/* ─── Step data ─── */
const STEPS = [
  { number: 1, title: 'Tu rol',     subtitle: 'Una última cosa antes de empezar' },
  { number: 2, title: 'Todo listo', subtitle: 'Empieza a investigar' },
]

export default function Onboarding() {
  const { user, setUser } = useAuthContext()
  const navigate          = useNavigate()

  const [step, setStep]     = useState(1)
  const [loading, setLoading] = useState(false)
  const [error, setError]   = useState('')

  const [form, setForm] = useState({
    role_title: '',
  })

  const set = (key, value) => {
    setForm(f => ({ ...f, [key]: value }))
    setError('')
  }

  /* ─── Step validations ─── */
  const canContinueStep1 = true

  /* ─── Submit final step ─── */
  const handleFinish = async () => {
    setLoading(true)
    setError('')
    try {
      const payload = {
        roleTitle: form.role_title.trim(),
      }
      const updated = await updateMe(payload)
      setUser(updated)
      navigate('/dashboard')
    } catch (err) {
      setError(err.message || 'Error al guardar tu perfil')
      setLoading(false)
    }
  }

  const handleSkip = () => navigate('/dashboard')

  return (
    <div className={styles.page}>
      {/* Background particles feel — subtle radial glow */}
      <div className={styles.glow} />

      {/* Logo */}
      <div className={styles.logoBar}>
        <div className={styles.logoIcon}>S</div>
        <span className={styles.logoText}>
          Sophe<span className={styles.logoAccent}>ron</span>
        </span>
      </div>

      {/* Step indicator */}
      <div className={styles.stepIndicator}>
        {STEPS.map((s, i) => (
          <div key={s.number} className={styles.stepIndicatorItem}>
            <div
              className={`${styles.stepDot} ${
                step > s.number  ? styles.stepDotDone   :
                step === s.number ? styles.stepDotActive :
                styles.stepDotPending
              }`}
            >
              {step > s.number ? <IconCheck /> : s.number}
            </div>
            {i < STEPS.length - 1 && (
              <div
                className={`${styles.stepLine} ${step > s.number ? styles.stepLineDone : ''}`}
              />
            )}
          </div>
        ))}
      </div>

      {/* Card */}
      <div className={styles.card}>
        <div className={styles.cardHead}>
          <h1 className={styles.cardTitle}>{STEPS[step - 1].title}</h1>
          <p className={styles.cardSubtitle}>{STEPS[step - 1].subtitle}</p>
        </div>

        {/* ── Step 1: Rol ── */}
        {step === 1 && (
          <div className={styles.stepContent}>
            <div className={styles.formGroup}>
              <label className={styles.label} htmlFor="onboarding-role">
                Tu rol  <span className={styles.optional}>(opcional)</span>
              </label>
              <input
                id="onboarding-role"
                className={styles.input}
                value={form.role_title}
                onChange={e => set('role_title', e.target.value)}
                placeholder="Ej. Investigador principal, Doctorando, Estudiante de máster..."
                autoFocus
              />
            </div>
          </div>
        )}

        {/* ── Step 2: Ready ── */}
        {step === 2 && (
          <div className={styles.stepContent}>
            <div className={styles.readyBlock}>
              <div className={styles.readyAvatar}>
                {[user?.firstName, user?.lastName].filter(Boolean).join(' ').trim().split(' ').slice(0, 2).map(w => w[0]).join('').toUpperCase()
                  || user?.email?.slice(0, 2).toUpperCase()}
              </div>
              <div className={styles.readyName}>
                {[user?.firstName, user?.lastName].filter(Boolean).join(' ') || user?.email}
              </div>
              {user?.institution && (
                <div className={styles.readyInstitution}>{user.institution}</div>
              )}
            </div>

            <div className={styles.readyFeatures}>
              {[
                'Crea experimentos con diseno flexible',
                'Gestiona participantes y grupos',
                'Recoge y analiza respuestas en tiempo real',
              ].map(feat => (
                <div key={feat} className={styles.readyFeature}>
                  <div className={styles.readyFeatureIcon}><IconCheck /></div>
                  <span>{feat}</span>
                </div>
              ))}
            </div>

            {error && <p className={styles.error}>{error}</p>}
          </div>
        )}

        {/* Footer actions */}
        <div className={styles.cardFooter}>
          <div className={styles.footerLeft}>
            {step > 1 && (
              <button
                className={styles.btnBack}
                onClick={() => setStep(s => s - 1)}
                disabled={loading}
              >
                <IconArrowLeft />
                Atrás
              </button>
            )}
            {step === 1 && (
              <button className={styles.btnSkip} onClick={handleSkip}>
                Saltar por ahora
              </button>
            )}
          </div>

          <div className={styles.footerRight}>
            {step < 2 && (
              <button
                className={styles.btnNext}
                onClick={() => setStep(s => s + 1)}
                disabled={!canContinueStep1}
              >
                Continuar
                <IconArrowRight />
              </button>
            )}
            {step === 2 && (
              <button
                className={styles.btnFinish}
                onClick={handleFinish}
                disabled={loading}
              >
                {loading ? 'Guardando...' : 'Ir al dashboard'}
                {!loading && <IconArrowRight />}
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Step label */}
      <p className={styles.stepLabel}>
        Paso {step} de {STEPS.length}
      </p>
    </div>
  )
}
