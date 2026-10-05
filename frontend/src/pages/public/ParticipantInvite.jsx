import { useState, useEffect, useCallback, useRef } from 'react'
import { useParams, useNavigate, Link } from 'react-router-dom'
import { getInvitation, acceptInvitation, declineInvitation } from '../../api/invitations'
import { supabase } from '../../api/client'
import { syncUser, fetchMe } from '../../api/users'
import { organizationLogoUrl } from '../../api/organizationVerification'
import { useAuthContext } from '../../context/AuthContext'
import { isChecked, isMinLength, isRequired, firstError } from '../../utils/validation'
import { savePendingInvite, readPendingInvite, clearPendingInvite } from '../../utils/pendingInvite'
import styles from './ParticipantInvite.module.css'

// Flujo de una persona invitada a participar en un estudio:
//   1. El estudio      -> que es, quien lo hace, como funciona participar y sus derechos
//   2. Consentimiento  -> el texto real de la version vigente, que es la que queda registrada
//   3. Tu cuenta       -> crear cuenta o entrar con la existente (se salta si ya hay sesion valida)
//   4. Todo listo      -> que pasa ahora y como seguir
// Se lee el consentimiento ANTES de pedir ningun dato personal.

const PASOS = ['El estudio', 'Consentimiento', 'Tu cuenta', 'Listo']
const MIN_PASSWORD = 8

const IconCheck = () => (
  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5">
    <polyline points="20 6 9 17 4 12"/>
  </svg>
)

const IconShield = () => (
  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
  </svg>
)

const IconCalendar = () => (
  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="var(--violet)" strokeWidth="2">
    <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/>
    <line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
  </svg>
)

const IconClock = () => (
  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="var(--violet)" strokeWidth="2">
    <circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>
  </svg>
)

const IconCheckCircle = () => (
  <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--cyan)" strokeWidth="2">
    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/>
    <polyline points="22 4 12 14.01 9 11.01"/>
  </svg>
)

const IconMail = () => (
  <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="var(--cyan)" strokeWidth="2">
    <rect x="2" y="4" width="20" height="16" rx="2"/><polyline points="22 6 12 13 2 6"/>
  </svg>
)

const formatDate = (value) => {
  if (!value) return null
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return null
  return d.toLocaleDateString('es-ES', { day: 'numeric', month: 'long', year: 'numeric' })
}

const initials = (name) =>
  (name || '').split(' ').filter(Boolean).slice(0, 2).map(n => n[0]).join('').toUpperCase() || 'E'

const sameEmail = (a, b) => (a || '').trim().toLowerCase() === (b || '').trim().toLowerCase()

// Mensajes de Supabase/servidor traducidos a algo que la persona pueda resolver.
function friendlyError(err, fallback) {
  const msg = err?.message || ''
  if (/invalid login credentials/i.test(msg)) return 'La contraseña no es correcta.'
  if (/password should be at least/i.test(msg)) return `La contraseña debe tener al menos ${MIN_PASSWORD} caracteres.`
  if (/rate limit|too many/i.test(msg)) return 'Demasiados intentos seguidos. Espera un minuto y vuelve a probar.'
  if (/already enrolled/i.test(msg)) return 'Ya estás inscrito en este estudio.'
  if (/finished/i.test(msg)) return 'Este estudio ya ha finalizado y no admite nuevas inscripciones.'
  if (/not sent to your email/i.test(msg)) return 'Esta invitación se envió a otro correo electrónico.'
  if (/expired/i.test(msg)) return 'La invitación ha caducado. Pide al equipo investigador que te envíe una nueva.'
  return fallback
}

export default function ParticipantInvite() {
  const { token } = useParams()
  const navigate = useNavigate()
  const { user, setUser, isLoading: authLoading, logout } = useAuthContext()

  const [loading, setLoading] = useState(true)
  const [invitation, setInvitation] = useState(null)
  const [loadError, setLoadError] = useState(false)

  const [step, setStep] = useState(0)
  const [screen, setScreen] = useState('flow') // flow | confirmEmail | done | declined
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [confirmingDecline, setConfirmingDecline] = useState(false)
  const [alreadyEnrolled, setAlreadyEnrolled] = useState(false)

  const [consent, setConsent] = useState(false)
  const [accountMode, setAccountMode] = useState('new') // new | existing
  const [form, setForm] = useState({ firstName: '', lastName: '', password: '', passwordRepeat: '' })
  const resumed = useRef(false)

  useEffect(() => {
    let cancelled = false
    getInvitation(token)
      .then(data => { if (!cancelled) setInvitation(data) })
      .catch(() => { if (!cancelled) setLoadError(true) })
      .finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [token])

  const invitedEmail = invitation?.invitedEmail
  const hasConsentText = Boolean(invitation?.consentContent?.trim())

  // Relacion entre la sesion actual y la invitacion.
  let session = 'anon'
  if (user) {
    if (!sameEmail(user.email, invitedEmail)) session = 'otherAccount'
    else if (user.role === 'PARTICIPANT' || user.role === 'ADMIN') session = 'ready'
    else session = 'wrongRole'
  }

  const finish = useCallback(async ({ firstName = '', lastName = '' } = {}) => {
    setSubmitting(true)
    setError(null)
    try {
      await syncUser('PARTICIPANT', firstName, lastName)
      try {
        await acceptInvitation(token, { consentAgreed: true, consentVersionId: invitation.consentVersionId })
      } catch (err) {
        if (!/already enrolled/i.test(err?.message || '')) throw err
        setAlreadyEnrolled(true)
      }
      const profile = await fetchMe()
      setUser(profile)
      clearPendingInvite()
      setStep(3)
      setScreen('done')
    } catch (err) {
      console.error('Error completando la inscripción:', err)
      setError(friendlyError(err, 'No se pudo completar la inscripción. Inténtalo de nuevo en unos minutos.'))
    } finally {
      setSubmitting(false)
    }
  }, [token, invitation, setUser])

  // Vuelta tras confirmar el correo: si ya consintio esta misma version, se completa sola.
  useEffect(() => {
    if (resumed.current || !invitation || authLoading || invitation.status !== 'PENDING') return
    const pending = readPendingInvite(token)
    if (!pending || session !== 'ready') return
    resumed.current = true
    if ((pending.consentVersionId ?? null) === (invitation.consentVersionId ?? null)) {
      setConsent(true)
      finish({ firstName: pending.firstName, lastName: pending.lastName })
    } else {
      clearPendingInvite()
      setStep(1)
      setNotice('El consentimiento del estudio se ha actualizado desde que lo leíste. Revísalo de nuevo antes de continuar.')
    }
  }, [invitation, authLoading, session, token, finish])

  const set = (field) => (e) => { setForm(f => ({ ...f, [field]: e.target.value })); setError(null) }

  const goToConsent = () => { setError(null); setStep(1) }

  const afterConsent = () => {
    const err = isChecked(consent, 'Marca la casilla para confirmar que has leído y aceptas el consentimiento.')
    if (err) { setError(err); return }
    setError(null)
    if (session === 'ready') finish()
    else setStep(2)
  }

  const createAccount = async (e) => {
    e.preventDefault()
    const err = firstError(
      isRequired(form.firstName, 'El nombre'),
      isRequired(form.lastName, 'Los apellidos'),
      isMinLength(form.password, MIN_PASSWORD, 'La contraseña'),
      form.password !== form.passwordRepeat ? 'Las contraseñas no coinciden.' : null,
    )
    if (err) { setError(err); return }

    setSubmitting(true)
    setError(null)
    const firstName = form.firstName.trim()
    const lastName = form.lastName.trim()
    try {
      const { data, error: signUpError } = await supabase.auth.signUp({
        email: invitedEmail,
        password: form.password,
        options: {
          data: { name: `${firstName} ${lastName}` },
          emailRedirectTo: `${window.location.origin}/auth/callback?invite=${encodeURIComponent(token)}`,
        },
      })

      // Cuenta ya existente: Supabase responde con error o, si oculta la enumeracion, sin identidades.
      const exists = /already registered/i.test(signUpError?.message || '')
        || (data?.user && Array.isArray(data.user.identities) && data.user.identities.length === 0)
      if (exists) {
        setAccountMode('existing')
        setForm(f => ({ ...f, password: '', passwordRepeat: '' }))
        setNotice('Ya tienes una cuenta con este correo. Entra con tu contraseña para continuar.')
        setSubmitting(false)
        return
      }
      if (signUpError) throw signUpError

      if (data?.session) {
        await finish({ firstName, lastName })
        return
      }

      // Hay que confirmar el correo: guardamos el progreso para retomarlo al volver.
      savePendingInvite({ token, firstName, lastName, consentVersionId: invitation.consentVersionId })
      setScreen('confirmEmail')
      setSubmitting(false)
    } catch (err) {
      console.error('Error creando la cuenta:', err)
      setError(friendlyError(err, 'No se pudo crear la cuenta. Inténtalo de nuevo.'))
      setSubmitting(false)
    }
  }

  const signIn = async (e) => {
    e.preventDefault()
    if (!form.password) { setError('Introduce tu contraseña.'); return }
    setSubmitting(true)
    setError(null)
    try {
      const { error: signInError } = await supabase.auth.signInWithPassword({
        email: invitedEmail, password: form.password,
      })
      if (signInError) {
        if (/email not confirmed/i.test(signInError.message || '')) {
          savePendingInvite({ token, firstName: '', lastName: '', consentVersionId: invitation.consentVersionId })
          setScreen('confirmEmail')
          setSubmitting(false)
          return
        }
        throw signInError
      }

      let profile = null
      try { profile = await fetchMe() } catch { /* aun sin perfil en el backend: finish lo crea */ }
      if (profile && !['PARTICIPANT', 'ADMIN'].includes(profile.role)) {
        setUser(profile)
        setSubmitting(false)
        return // se mostrara el aviso de cuenta de investigador
      }
      await finish()
    } catch (err) {
      console.error('Error iniciando sesión:', err)
      setError(friendlyError(err, 'No se pudo iniciar sesión. Inténtalo de nuevo.'))
      setSubmitting(false)
    }
  }

  const resendConfirmation = async () => {
    setNotice(null)
    const { error: resendError } = await supabase.auth.resend({
      type: 'signup',
      email: invitedEmail,
      options: { emailRedirectTo: `${window.location.origin}/auth/callback?invite=${encodeURIComponent(token)}` },
    })
    setNotice(resendError
      ? friendlyError(resendError, 'No se pudo reenviar el correo. Inténtalo más tarde.')
      : 'Te hemos enviado de nuevo el correo de confirmación.')
  }

  const decline = async () => {
    setSubmitting(true)
    try {
      await declineInvitation(token)
      setScreen('declined')
    } catch (err) {
      setError(friendlyError(err, 'No se pudo registrar el rechazo. Inténtalo de nuevo.'))
    } finally {
      setSubmitting(false)
      setConfirmingDecline(false)
    }
  }

  const switchAccount = async () => {
    await logout()
    setStep(s => Math.min(s, 2))
  }

  // ---------- Pantallas completas ----------

  if (loading) {
    return <div className={styles.centered}>Cargando invitación...</div>
  }

  if (loadError || !invitation) {
    return (
      <StatusScreen title="No encontramos esta invitación">
        <p>El enlace no es válido. Comprueba que lo has copiado completo desde el correo o pide al
          equipo investigador que te lo envíe de nuevo.</p>
      </StatusScreen>
    )
  }

  if (screen === 'declined') {
    return (
      <StatusScreen title="Has rechazado la invitación">
        <p>Gracias por responder. No se ha creado ninguna cuenta ni se ha guardado ningún dato tuyo
          para este estudio. Si cambias de opinión, pide al equipo investigador una nueva invitación.</p>
      </StatusScreen>
    )
  }

  if (screen === 'flow' && invitation.status !== 'PENDING') {
    if (invitation.status === 'ACCEPTED') {
      return (
        <StatusScreen title="Ya estás inscrito en este estudio">
          <p>Esta invitación ya se aceptó. Entra con tu correo ({invitedEmail}) y tu contraseña para ver tus tareas.</p>
          <button className={styles.btnPrimary} onClick={() => navigate(user ? '/participant/dashboard' : '/?login=1')}>
            {user ? 'Ir a mi panel' : 'Iniciar sesión'}
          </button>
        </StatusScreen>
      )
    }
    if (invitation.status === 'DECLINED') {
      return (
        <StatusScreen title="Esta invitación fue rechazada">
          <p>Si quieres participar, pide al equipo investigador que te envíe una nueva invitación.</p>
        </StatusScreen>
      )
    }
    return (
      <StatusScreen title="La invitación ha caducado">
        <p>Las invitaciones son válidas durante 7 días. Pide al equipo investigador que te envíe una nueva.</p>
      </StatusScreen>
    )
  }

  // ---------- Flujo principal ----------

  const startDate = formatDate(invitation.experimentStartDate)
  const endDate = formatDate(invitation.experimentEndDate)
  const expires = formatDate(invitation.expiresAt)
  const studyTitle = invitation.experimentTitle || 'Estudio de investigación'
  const accountStepDone = session === 'ready' || step > 2

  return (
    <div className={styles.layout}>
      <aside className={styles.left}>
        <div className={styles.logo}>
          <div className={styles.logoIcon}>E</div>
          <div className={styles.logoText}>Epistelaris</div>
        </div>

        <div className={styles.studyTag}>
          <div className={styles.studyTagDot}></div>
          Invitación a participar
        </div>

        <h1 className={styles.studyTitle}>{studyTitle}</h1>

        <p className={styles.studyDesc}>
          {invitation.studySummary || 'Has recibido una invitación para participar en este estudio de investigación.'}
        </p>

        {invitation.researcherName && (
          <div className={styles.researcherCard}>
            <div className={styles.researcherAvatar}>{initials(invitation.researcherName)}</div>
            <div>
              <div className={styles.researcherLabel}>Investigador responsable</div>
              <div className={styles.researcherName}>{invitation.researcherName}</div>
              {/* Texto libre del perfil: lo declara el investigador, Epistelaris no lo avala. */}
              {invitation.researcherInstitution && (
                <div className={styles.researcherInst} title="Institución declarada por el investigador">
                  {invitation.researcherInstitution} <span className={styles.declared}>(declarada)</span>
                </div>
              )}
            </div>
          </div>
        )}

        {/* Lo que sí está avalado: entidades cuyo representante, autorizado por Epistelaris con un
            documento firmado, ha aprobado este estudio. */}
        {invitation.verifiedOrganizations?.length > 0 && (
          <div className={styles.verifiedOrgs}>
            {invitation.verifiedOrganizations.map((org) => (
              <div key={org.id} className={styles.verifiedOrg}>
                {organizationLogoUrl(org) && (
                  <img className={styles.verifiedOrgLogo} src={organizationLogoUrl(org)} alt={`Logo de ${org.name}`} />
                )}
                <div>
                  <div className={styles.verifiedOrgName}>{org.name}</div>
                  <div className={styles.verifiedBadge}>
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" aria-hidden="true">
                      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                      <path d="m9 12 2 2 4-4" />
                    </svg>
                    Entidad verificada
                  </div>
                </div>
              </div>
            ))}
            <p className={styles.verifiedNote}>
              Un representante de la entidad, acreditado ante Epistelaris, ha confirmado que respalda este estudio.
            </p>
          </div>
        )}

        <div className={styles.studyDetails}>
          {(startDate || endDate) && (
            <div className={styles.studyDetail}>
              <div className={styles.studyDetailIcon}><IconCalendar /></div>
              <span>
                {startDate && <>Inicio: <strong>{startDate}</strong></>}
                {startDate && endDate && ' · '}
                {endDate && <>Fin previsto: <strong>{endDate}</strong></>}
              </span>
            </div>
          )}
          {expires && (
            <div className={styles.studyDetail}>
              <div className={styles.studyDetailIcon}><IconClock /></div>
              <span>Invitación válida hasta el <strong>{expires}</strong></span>
            </div>
          )}
        </div>

        <div className={styles.trustBadges}>
          <div className={styles.trustBadge}><IconShield /> Voluntario</div>
          <div className={styles.trustBadge}><IconShield /> Puedes retirarte cuando quieras</div>
          <div className={styles.trustBadge}><IconShield /> Datos confidenciales</div>
        </div>
      </aside>

      <main className={styles.right}>
        <ol className={styles.stepper} aria-label="Progreso de la inscripción">
          {PASOS.map((label, i) => {
            const done = i < step || (i === 2 && accountStepDone && step >= 2)
            const state = done ? 'done' : i === step ? 'active' : 'pending'
            return (
              <li key={label} className={`${styles.stepperItem} ${styles[state]}`} aria-current={i === step ? 'step' : undefined}>
                <span className={styles.stepDot}>{done ? <IconCheck /> : i + 1}</span>
                <span className={styles.stepperLabel}>{label}</span>
              </li>
            )
          })}
        </ol>

        {screen === 'confirmEmail' && (
          <div className={styles.formCard}>
            <div className={styles.successCard}>
              <div className={styles.successIcon}><IconMail /></div>
              <div className={styles.successTitle}>Confirma tu correo</div>
              <div className={styles.successDesc}>
                Te hemos enviado un correo a <strong>{invitedEmail}</strong>. Pulsa el enlace que contiene
                y volverás aquí para terminar tu inscripción automáticamente.
              </div>
              <p className={styles.formHint}>¿No lo encuentras? Mira en la carpeta de spam o promociones.</p>
              {notice && <div className={styles.noticeMessage}>{notice}</div>}
              <div className={styles.formActions}>
                <button className={styles.btnGhost} onClick={resendConfirmation}>Reenviar correo</button>
              </div>
            </div>
          </div>
        )}

        {screen === 'done' && (
          <div className={styles.formCard}>
            <div className={styles.successCard}>
              <div className={styles.successIcon}><IconCheckCircle /></div>
              <div className={styles.successTitle}>
                {alreadyEnrolled ? 'Ya estabas inscrito' : '¡Ya formas parte del estudio!'}
              </div>
              <div className={styles.successDesc}>
                {invitation.experimentStatus === 'ACTIVE'
                  ? 'El estudio está en marcha: tu primera tarea ya te espera en tu panel.'
                  : `El estudio todavía no ha empezado${startDate ? ` (inicio previsto: ${startDate})` : ''}. Cuando comience, verás tus tareas en tu panel.`}
              </div>
            </div>
            <div className={styles.formBody}>
              <div className={styles.guideTitle}>Qué pasa a partir de ahora</div>
              <ul className={styles.guideList}>
                <li>Entra cuando quieras en Epistelaris con <strong>{invitedEmail}</strong> y tu contraseña.</li>
                <li>En tu panel verás las tareas del estudio (por ejemplo, cuestionarios) cuando estén disponibles.</li>
                <li>Puedes retirar tu consentimiento en cualquier momento desde el propio panel.</li>
              </ul>
              <button className={styles.btnPrimary} onClick={() => navigate('/participant/dashboard?bienvenida=1')}>
                Ir a mi panel
              </button>
            </div>
          </div>
        )}

        {screen === 'flow' && step === 0 && (
          <div className={styles.formCard}>
            <div className={styles.formCardHeader}>
              <div className={styles.formCardTitle}>Cómo funciona participar</div>
              <div className={styles.formCardSub}>Tres pasos, y puedes pararte en cualquiera de ellos</div>
            </div>
            <div className={styles.formBody}>
              <ol className={styles.howList}>
                <li><strong>Lee el consentimiento informado.</strong> Explica en detalle el estudio, qué datos se recogen y cómo se tratan.</li>
                <li><strong>Crea tu cuenta</strong> con este correo ({invitedEmail}), o entra con la que ya tengas.</li>
                <li><strong>Participa desde tu panel.</strong> Allí aparecerán las tareas del estudio cuando estén disponibles.</li>
              </ol>
              <div className={styles.rightsBox}>
                Participar es <strong>voluntario</strong>. Puedes negarte ahora o retirarte más adelante sin dar
                explicaciones y sin ninguna consecuencia para ti.
              </div>

              {confirmingDecline ? (
                <div className={styles.declineConfirm}>
                  <p>¿Seguro que no quieres participar? El equipo investigador verá que has rechazado la invitación.</p>
                  <div className={styles.formActions}>
                    <button className={styles.btnGhost} onClick={() => setConfirmingDecline(false)} disabled={submitting}>Volver</button>
                    <button className={styles.btnDanger} onClick={decline} disabled={submitting}>
                      {submitting ? 'Enviando...' : 'Sí, rechazar'}
                    </button>
                  </div>
                </div>
              ) : (
                <div className={styles.formActions}>
                  <button className={styles.btnGhost} onClick={() => setConfirmingDecline(true)}>No me interesa</button>
                  <button className={styles.btnPrimary} onClick={goToConsent}>Leer el consentimiento</button>
                </div>
              )}
              {error && <div className={styles.errorMessage}>{error}</div>}
            </div>
          </div>
        )}

        {screen === 'flow' && step === 1 && (
          <div className={styles.formCard}>
            <div className={styles.formCardHeader}>
              <div className={styles.formCardTitle}>{invitation.consentTitle || 'Consentimiento informado'}</div>
              <div className={styles.formCardSub}>
                Léelo con calma{invitation.consentVersionNumber ? ` · versión ${invitation.consentVersionNumber}` : ''}
              </div>
            </div>
            <div className={styles.formBody}>
              {notice && <div className={styles.noticeMessage}>{notice}</div>}
              {hasConsentText ? (
                <>
                  <div className={styles.consentBox} tabIndex={0} aria-label="Texto del consentimiento informado">
                    {invitation.consentContent}
                  </div>
                  <div className={styles.checkbox}>
                    <input
                      id="pi-consent"
                      type="checkbox"
                      checked={consent}
                      onChange={(e) => { setConsent(e.target.checked); setError(null) }}
                    />
                    <label className={styles.checkboxLabel} htmlFor="pi-consent">
                      He leído el consentimiento informado, he podido resolver mis dudas y acepto participar
                      voluntariamente. Conozco la{' '}
                      <a href="/politica-privacidad" target="_blank" rel="noopener noreferrer">política de privacidad</a>
                      {' '}y sé que puedo retirarme en cualquier momento.
                    </label>
                  </div>
                  <p className={styles.formHint}>
                    ¿Tienes dudas? Contacta con el equipo investigador antes de aceptar.
                  </p>
                </>
              ) : (
                <div className={styles.errorMessage}>
                  El equipo investigador aún no ha publicado el consentimiento informado de este estudio, así
                  que todavía no es posible inscribirse. Vuelve a abrir este enlace más adelante.
                </div>
              )}
              {error && <div className={styles.errorMessage}>{error}</div>}
              <div className={styles.formActions}>
                <button className={styles.btnGhost} onClick={() => { setError(null); setStep(0) }}>Volver</button>
                <button
                  className={styles.btnPrimary}
                  onClick={afterConsent}
                  disabled={!hasConsentText || !consent || submitting || session === 'wrongRole' || session === 'otherAccount'}
                >
                  {submitting ? 'Inscribiendo...' : session === 'ready' ? 'Aceptar y participar' : 'Acepto, continuar'}
                </button>
              </div>
              {session === 'ready' && (
                <p className={styles.formHint}>Participarás con tu cuenta {user.email}.</p>
              )}
              <SessionWarning session={session} user={user} invitedEmail={invitedEmail} onSwitch={switchAccount} />
            </div>
          </div>
        )}

        {screen === 'flow' && step === 2 && session !== 'ready' && (
          <div className={styles.formCard}>
            <div className={styles.formCardHeader}>
              <div className={styles.formCardTitle}>Tu cuenta</div>
              <div className={styles.formCardSub}>La usarás para entrar y completar las tareas del estudio</div>
            </div>
            <div className={styles.formBody}>
              <SessionWarning session={session} user={user} invitedEmail={invitedEmail} onSwitch={switchAccount} />

              {session === 'anon' && (
                <>
                  <div className={styles.tabs} role="tablist">
                    <button
                      role="tab"
                      aria-selected={accountMode === 'new'}
                      className={`${styles.tab} ${accountMode === 'new' ? styles.tabActive : ''}`}
                      onClick={() => { setAccountMode('new'); setError(null); setNotice(null) }}
                    >
                      Soy nuevo
                    </button>
                    <button
                      role="tab"
                      aria-selected={accountMode === 'existing'}
                      className={`${styles.tab} ${accountMode === 'existing' ? styles.tabActive : ''}`}
                      onClick={() => { setAccountMode('existing'); setError(null); setNotice(null) }}
                    >
                      Ya tengo cuenta
                    </button>
                  </div>

                  {notice && <div className={styles.noticeMessage}>{notice}</div>}

                  <form onSubmit={accountMode === 'new' ? createAccount : signIn} noValidate>
                    <div className={styles.formGroup}>
                      <label className={styles.formLabel} htmlFor="pi-email">Correo electrónico</label>
                      <input id="pi-email" type="email" className={styles.formInput} value={invitedEmail} readOnly
                        aria-describedby="pi-email-hint" />
                      <div id="pi-email-hint" className={styles.formHint}>
                        La invitación está asociada a este correo y no se puede cambiar.
                      </div>
                    </div>

                    {accountMode === 'new' && (
                      <div className={styles.formRow}>
                        <div className={styles.formGroup}>
                          <label className={styles.formLabel} htmlFor="pi-first-name">Nombre</label>
                          <input id="pi-first-name" type="text" className={styles.formInput} value={form.firstName}
                            onChange={set('firstName')} autoComplete="given-name" />
                        </div>
                        <div className={styles.formGroup}>
                          <label className={styles.formLabel} htmlFor="pi-last-name">Apellidos</label>
                          <input id="pi-last-name" type="text" className={styles.formInput} value={form.lastName}
                            onChange={set('lastName')} autoComplete="family-name" />
                        </div>
                      </div>
                    )}

                    <div className={styles.formGroup}>
                      <label className={styles.formLabel} htmlFor="pi-password">
                        {accountMode === 'new' ? 'Elige una contraseña' : 'Contraseña'}
                      </label>
                      <input id="pi-password" type="password" className={styles.formInput} value={form.password}
                        onChange={set('password')}
                        autoComplete={accountMode === 'new' ? 'new-password' : 'current-password'}
                        placeholder={accountMode === 'new' ? `Mínimo ${MIN_PASSWORD} caracteres` : ''} />
                    </div>

                    {accountMode === 'new' && (
                      <div className={styles.formGroup}>
                        <label className={styles.formLabel} htmlFor="pi-password-repeat">Repite la contraseña</label>
                        <input id="pi-password-repeat" type="password" className={styles.formInput}
                          value={form.passwordRepeat} onChange={set('passwordRepeat')} autoComplete="new-password" />
                      </div>
                    )}

                    {error && <div className={styles.errorMessage}>{error}</div>}

                    <div className={styles.formActions}>
                      <button type="button" className={styles.btnGhost} onClick={() => { setError(null); setStep(1) }}>Volver</button>
                      <button type="submit" className={styles.btnPrimary} disabled={submitting}>
                        {submitting
                          ? 'Un momento...'
                          : accountMode === 'new' ? 'Crear cuenta y participar' : 'Entrar y participar'}
                      </button>
                    </div>
                  </form>
                </>
              )}
            </div>
          </div>
        )}
      </main>
    </div>
  )
}

function SessionWarning({ session, user, invitedEmail, onSwitch }) {
  if (session === 'otherAccount') {
    return (
      <div className={styles.noticeMessage}>
        Has iniciado sesión como <strong>{user.email}</strong>, pero esta invitación es para{' '}
        <strong>{invitedEmail}</strong>.{' '}
        <button type="button" className={styles.linkButton} onClick={onSwitch}>Cerrar sesión y continuar</button>
      </div>
    )
  }
  if (session === 'wrongRole') {
    return (
      <div className={styles.errorMessage}>
        Tu cuenta ({user.email}) es de investigador y no puede inscribirse como participante. Pide al
        equipo investigador que te invite con otro correo.
      </div>
    )
  }
  return null
}

function StatusScreen({ title, children }) {
  return (
    <div className={styles.centered}>
      <div className={styles.statusCard}>
        <div className={styles.logo}>
          <div className={styles.logoIcon}>E</div>
          <div className={styles.logoText}>Epistelaris</div>
        </div>
        <h2 className={styles.statusTitle}>{title}</h2>
        <div className={styles.statusBody}>{children}</div>
        <Link to="/" className={styles.statusLink}>Ir a la página de inicio</Link>
      </div>
    </div>
  )
}
