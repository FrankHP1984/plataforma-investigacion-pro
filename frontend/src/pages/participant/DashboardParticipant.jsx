import { useState, useEffect } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import Sidebar from '../../components/layout/Sidebar'
import { getMyEnrollments, withdrawConsent } from '../../api/enrollments'
import { getEnrollmentResponses } from '../../api/responses'
import styles from './DashboardParticipant.module.css'

const IconBell = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
    <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/>
    <path d="M13.73 21a2 2 0 0 1-3.46 0"/>
  </svg>
)

const IconArrowRight = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
    <line x1="5" y1="12" x2="19" y2="12"/>
    <polyline points="12 5 19 12 12 19"/>
  </svg>
)

const IconActivity = () => (
  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
    <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
  </svg>
)

const WELCOME_KEY = 'epistelaris.participantWelcomeSeen'

export default function DashboardParticipant() {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  // Guía de primeros pasos: se muestra al llegar desde una invitación recién aceptada.
  const [showWelcome, setShowWelcome] = useState(() => {
    if (searchParams.get('bienvenida') !== '1') return false
    try { return localStorage.getItem(WELCOME_KEY) !== '1' } catch { return true }
  })
  const dismissWelcome = () => {
    setShowWelcome(false)
    try { localStorage.setItem(WELCOME_KEY, '1') } catch { /* solo afecta a volver a verla */ }
    setSearchParams({}, { replace: true })
  }
  const [loading, setLoading] = useState(true)
  const [enrichedEnrollments, setEnrichedEnrollments] = useState([])
  const [withdrawTarget, setWithdrawTarget] = useState(null)
  const [withdrawalForm, setWithdrawalForm] = useState({ dataDispositionDeclaration: 'RETAIN_AS_PER_PROTOCOL', reason: '' })
  const [withdrawalError, setWithdrawalError] = useState('')
  const [withdrawing, setWithdrawing] = useState(false)

  useEffect(() => {
    const loadData = async () => {
      try {
        setLoading(true)
        const enrollmentsData = await getMyEnrollments()
        const enrollmentsList = enrollmentsData.content || enrollmentsData

        // Enriquecer con respuestas
        const enriched = await Promise.all(
          enrollmentsList.map(async (enrollment) => {
            try {
              const responses = await getEnrollmentResponses(enrollment.id).catch(() => [])
              return {
                ...enrollment,
                responseCount: responses.length || 0
              }
            } catch {
              return { ...enrollment, responseCount: 0 }
            }
          })
        )
        setEnrichedEnrollments(enriched)
      } catch (error) {
        console.error('Error loading enrollments:', error)
      } finally {
        setLoading(false)
      }
    }
    loadData()
  }, [])

  const getGreeting = () => {
    const hour = new Date().getHours()
    if (hour < 12) return 'Buenos días'
    if (hour < 20) return 'Buenas tardes'
    return 'Buenas noches'
  }

  const getStatusClass = (status) => {
    if (status === 'ACTIVE') return 'active'
    if (status === 'COMPLETED') return 'finished'
    return 'pending'
  }

  const getStatusLabel = (status) => {
    if (status === 'ACTIVE') return 'Activo'
    if (status === 'COMPLETED') return 'Finalizado'
    if (status === 'WITHDRAWN') return 'Retirado'
    return 'Pendiente'
  }

  const pendingEnrollments = enrichedEnrollments.filter(e => e.status === 'ACTIVE')

  const submitWithdrawal = async event => {
    event.preventDefault(); setWithdrawing(true); setWithdrawalError('')
    try {
      await withdrawConsent(withdrawTarget.id, withdrawalForm)
      setEnrichedEnrollments(current => current.map(item => item.id === withdrawTarget.id && ['ACTIVE', 'PENDING'].includes(item.status) ? { ...item, status: 'WITHDRAWN' } : item))
      setWithdrawTarget(null)
      setWithdrawalForm({ dataDispositionDeclaration: 'RETAIN_AS_PER_PROTOCOL', reason: '' })
    } catch (error) {
      setWithdrawalError(error.response?.data?.message || error.message || 'No se pudo registrar la retirada.')
    } finally { setWithdrawing(false) }
  }

  if (loading) {
    return (
      <div className={styles.container}>
        <Sidebar />
        <div className={styles.mainArea}>
          <div style={{ padding: '2rem', color: 'var(--text)' }}>
            Cargando estudios...
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className={styles.container}>
      <Sidebar />
      
      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Panel principal</div>
        </div>

        <div className={styles.content}>
          <div className={styles.greeting}>
            <div className={styles.greetingTitle}>
              {getGreeting()}
            </div>
            <div className={styles.greetingSub}>
              Aquí puedes ver tus estudios activos y completar cuestionarios pendientes.
            </div>
          </div>

          {showWelcome && (
            <div className={styles.welcomeCard} role="region" aria-label="Primeros pasos">
              <div className={styles.welcomeHead}>
                <div className={styles.welcomeTitle}>Te damos la bienvenida a tu panel</div>
                <button className={styles.welcomeClose} onClick={dismissWelcome} aria-label="Cerrar la guía">×</button>
              </div>
              <ol className={styles.welcomeList}>
                <li><strong>Tus estudios</strong> aparecen abajo con su estado: <em>Pendiente</em> si aún no han empezado y <em>Activo</em> cuando ya puedes participar.</li>
                <li><strong>Cuando haya una tarea</strong> (por ejemplo, un cuestionario), verás un aviso destacado arriba. Púlsalo para responder.</li>
                <li><strong>Puedes retirarte</strong> de un estudio en cualquier momento con el botón «Retirar consentimiento».</li>
              </ol>
            </div>
          )}

          {pendingEnrollments.length > 0 && (
            <div 
              className={styles.pendingAlert}
              onClick={() => navigate(`/participant/study/${pendingEnrollments[0].id}/questionnaire`)}
            >
              <div className={styles.pendingAlertLeft}>
                <div className={styles.pendingIcon}>
                  <IconBell />
                </div>
                <div>
                  <div className={styles.pendingTitle}>
                    Tienes {pendingEnrollments.length} cuestionario{pendingEnrollments.length > 1 ? 's' : ''} pendiente{pendingEnrollments.length > 1 ? 's' : ''}
                  </div>
                  <div className={styles.pendingDesc}>
                    Completa tus respuestas para continuar con el estudio
                  </div>
                </div>
              </div>
              <div className={styles.pendingArrow}>
                <IconArrowRight />
              </div>
            </div>
          )}

          <div className={styles.sectionHead}>
            <div className={styles.sectionTitle}>Mis estudios</div>
          </div>

          {enrichedEnrollments.length === 0 ? (
            <div className={styles.emptyState}>
              <h3>No tienes estudios activos</h3>
              <p>Para participar en un estudio necesitas una invitación del equipo investigador. Abre el enlace que te enviaron por correo y, cuando la aceptes, el estudio aparecerá aquí.</p>
            </div>
          ) : (
            <div className={styles.studiesList}>
              {enrichedEnrollments.map((enrollment) => (
                <div key={enrollment.id} className={styles.studyCard}>
                  <div className={styles.studyCardHeader}>
                    <div className={styles.studyCardLeft}>
                      <div className={styles.studyMeta}>
                        <span className={`${styles.studyStatus} ${styles[getStatusClass(enrollment.status)]}`}>
                          {getStatusLabel(enrollment.status)}
                        </span>
                      </div>
                      <div className={styles.studyName}>
                        {enrollment.experimentTitle || 'Estudio sin nombre'}
                      </div>
                      {enrollment.status === 'PENDING' && (
                        <div className={styles.studyHint}>
                          Estás inscrito, pero el estudio aún no ha empezado. Tus tareas aparecerán aquí en cuanto comience.
                        </div>
                      )}
                    </div>
                  </div>

                  <div className={styles.studyCardFooter}>
                    <div className={styles.studyCardFooterLeft}>
                      <div className={styles.footerStat}>
                        <IconActivity />
                        <strong>{enrollment.responseCount || 0}</strong> respuestas
                      </div>
                    </div>
                    {enrollment.status !== 'WITHDRAWN' && <button className={styles.btnWithdraw} onClick={() => { setWithdrawalError(''); setWithdrawTarget(enrollment) }}>
                      Retirar consentimiento
                    </button>}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {withdrawTarget && <div className={styles.modalOverlay} onClick={() => !withdrawing && setWithdrawTarget(null)}>
        <form className={styles.withdrawModal} onSubmit={submitWithdrawal} onClick={event => event.stopPropagation()}>
          <h2>Retirar consentimiento</h2>
          <p>La retirada detiene tu participación futura. No elimina automáticamente los datos ya recogidos: tu declaración será revisada según el protocolo y la normativa aplicable.</p>
          <label>Qué solicitas respecto a los datos ya recogidos</label>
          <select value={withdrawalForm.dataDispositionDeclaration} onChange={event => setWithdrawalForm(current => ({ ...current, dataDispositionDeclaration: event.target.value }))}>
            <option value="RETAIN_AS_PER_PROTOCOL">Conservarlos según el protocolo</option>
            <option value="STOP_FUTURE_USE">Detener su uso futuro cuando corresponda</option>
            <option value="REQUEST_DELETION_REVIEW">Solicitar revisión de eliminación</option>
          </select>
          <label>Motivo <span>(opcional)</span></label>
          <textarea maxLength={1000} value={withdrawalForm.reason} onChange={event => setWithdrawalForm(current => ({ ...current, reason: event.target.value }))} />
          {withdrawalError && <div className={styles.withdrawError}>{withdrawalError}</div>}
          <div className={styles.modalActions}>
            <button type="button" onClick={() => setWithdrawTarget(null)} disabled={withdrawing}>Cancelar</button>
            <button type="submit" className={styles.confirmWithdraw} disabled={withdrawing}>{withdrawing ? 'Registrando...' : 'Confirmar retirada'}</button>
          </div>
        </form>
      </div>}
    </div>
  )
}
