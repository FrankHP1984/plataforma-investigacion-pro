import { useState, useEffect, useRef } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { Helmet } from 'react-helmet-async'
import { useAuth } from '../../hooks/useAuth'
import { useAuthContext } from '../../context/AuthContext'
import styles from './Landing.module.css'
import iconParticipantes from '../../assets/icons/01_participantes.svg'
import iconExperimentos from '../../assets/icons/02_experimentos.svg'
import iconDatos from '../../assets/icons/03_datos.svg'
import iconColaboracion from '../../assets/icons/04_colaboracion.svg'
import iconAnalisis from '../../assets/icons/05_analisis.svg'
import iconEtica from '../../assets/icons/06_etica.svg'
import iconPublicaciones from '../../assets/icons/07_publicaciones.svg'
import iconValidacion from '../../assets/icons/08_validacion.svg'
import logoFullClean from '../../assets/epistelaris-logo-full-clean.png'
import heroConstellation from '../../assets/hero-constellation.png'
import sparkleAccent from '../../assets/sparkle-accent.png'
import bgConstellation from '../../assets/bg-constellation.png'
import bgSpiral from '../../assets/bg-spiral.png'
import { sendContactMessage } from '../../api/contact'

// ─── Iconografía de marca (set ilustrado, brand board) ─────────
const ICON_FILES = {
  participantes: iconParticipantes,
  experimentos: iconExperimentos,
  datos: iconDatos,
  colaboracion: iconColaboracion,
  analisis: iconAnalisis,
  etica: iconEtica,
  publicaciones: iconPublicaciones,
  validacion: iconValidacion,
}

function Icon({ name, className }) {
  return <img src={ICON_FILES[name]} alt="" className={className} />
}

// ─── Conector MCP: URL copiable + guía rápida ─────────────────
const MCP_URL = 'https://plataforma-investigacion-pro.onrender.com/mcp'

function McpConnectBox() {
  const [copied, setCopied] = useState(false)

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(MCP_URL)
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    } catch {
      // Portapapeles no disponible (permisos del navegador); el usuario puede seleccionar el texto a mano.
    }
  }

  return (
    <div className={styles.mcpConnectBox}>
      <div className={styles.mcpConnectLabel}>URL del conector MCP</div>
      <div className={styles.mcpConnectRow}>
        <code className={styles.mcpConnectCode}>{MCP_URL}</code>
        <button type="button" className={styles.mcpConnectCopy} onClick={handleCopy}>
          {copied ? 'Copiado' : 'Copiar'}
        </button>
      </div>
      <ol className={styles.mcpConnectSteps}>
        <li>En Claude, ve a Ajustes → Conectores → Añadir conector personalizado.</li>
        <li>Pega ahí la URL de arriba.</li>
        <li>Inicia sesión con tu email y contraseña de Epistelaris cuando te lo pida — es el mismo login OAuth que usas en la plataforma.</li>
      </ol>
    </div>
  )
}

// ─── Formulario de contacto ────────────────────────────────────
function ContactForm() {
  const [form, setForm] = useState({ name: '', email: '', subject: '', message: '' })
  const [status, setStatus] = useState('idle') // idle | sending | sent | error
  const [errorMsg, setErrorMsg] = useState('')

  const handleChange = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setStatus('sending')
    setErrorMsg('')
    try {
      await sendContactMessage(form)
      setStatus('sent')
      setForm({ name: '', email: '', subject: '', message: '' })
    } catch (err) {
      setStatus('error')
      setErrorMsg(err.message || 'No se pudo enviar el mensaje. Inténtalo de nuevo en unos minutos.')
    }
  }

  if (status === 'sent') {
    return (
      <div className={styles.contactForm}>
        <p className={styles.contactSentMsg}>¡Gracias! Hemos recibido tu mensaje y te responderemos pronto.</p>
      </div>
    )
  }

  return (
    <form className={styles.contactForm} onSubmit={handleSubmit}>
      <div className={styles.formGroup}>
        <label className={styles.formLabel} htmlFor="contact-name">Nombre</label>
        <input id="contact-name" className={styles.formInput} type="text" placeholder="Tu nombre completo" value={form.name} onChange={handleChange('name')} required />
      </div>
      <div className={styles.formGroup}>
        <label className={styles.formLabel} htmlFor="contact-email">Email institucional</label>
        <input id="contact-email" className={styles.formInput} type="email" placeholder="nombre@universidad.edu" value={form.email} onChange={handleChange('email')} required />
      </div>
      <div className={styles.formGroup}>
        <label className={styles.formLabel} htmlFor="contact-subject">Sobre qué nos escribes</label>
        <select id="contact-subject" className={styles.formInput} value={form.subject} onChange={handleChange('subject')} required>
          <option value="">Selecciona un tema...</option>
          <option>Plan institucional</option>
          <option>Soporte técnico</option>
          <option>Propuesta de colaboración</option>
          <option>Otro</option>
        </select>
      </div>
      <div className={styles.formGroup}>
        <label className={styles.formLabel} htmlFor="contact-message">Mensaje</label>
        <textarea id="contact-message" className={`${styles.formInput} ${styles.textarea}`} placeholder="Cuéntanos tu caso de uso o pregunta..." value={form.message} onChange={handleChange('message')} required />
      </div>
      {status === 'error' && <p className={styles.contactErrorMsg}>{errorMsg}</p>}
      <button className={styles.btnFilled} type="submit" disabled={status === 'sending'}>
        {status === 'sending' ? 'Enviando...' : 'Enviar mensaje'}
      </button>
    </form>
  )
}

// ─── Scroll fade-in hook ──────────────────────────────────────
function useFadeIn() {
  const ref = useRef(null)
  useEffect(() => {
    const el = ref.current
    if (!el) return
    const observer = new IntersectionObserver(
      ([entry]) => { if (entry.isIntersecting) el.classList.add(styles.visible) },
      { threshold: 0.12 }
    )
    observer.observe(el)
    return () => observer.disconnect()
  }, [])
  return ref
}

// ─── Auth Modal ───────────────────────────────────────────────
// Mensajes para los errores con los que AuthCallback devuelve al usuario a la landing
const AUTH_REDIRECT_NOTICES = {
  'confirmation-failed': 'El enlace de confirmación no es válido o ha caducado. Si ya confirmaste tu email, inicia sesión; si no, regístrate de nuevo para recibir otro enlace.',
  'signup-incomplete': 'Tu email está confirmado, pero no pudimos terminar de crear tu cuenta. Inicia sesión para completarla.',
}

function AuthModal({ isOpen, initialTab, onClose, notice }) {
  const [tab, setTab]                 = useState(initialTab)
  const [name, setName]               = useState('')
  const [email, setEmail]             = useState('')
  const [password, setPassword]       = useState('')
  const [institution, setInstitution] = useState('')
  const { login, register, loading, error, clearError, registeredEmail, clearRegisteredEmail } = useAuth()

  useEffect(() => { setTab(initialTab) }, [initialTab])
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { if (!isOpen) { clearError(); clearRegisteredEmail(); setEmail(''); setPassword(''); setName(''); setInstitution('') } }, [isOpen])

  if (!isOpen) return null

  const handleOverlay = (e) => { if (e.target === e.currentTarget) onClose() }

  const handleSignup = async (e) => {
    e.preventDefault()
    await register({ email, password, name, institution })
  }

  const handleLogin = async (e) => {
    e.preventDefault()
    await login({ email, password })
  }

  if (registeredEmail) {
    return (
      <div className={styles.modalOverlay} onClick={handleOverlay}>
        <div className={styles.modal}>
          <div className={styles.modalHeader}>
            <div>
              <div className={styles.modalTitle}>¡Registro exitoso!</div>
            </div>
            <button className={styles.modalClose} onClick={onClose}>&#x00D7;</button>
          </div>
          <p className={styles.modalSubtitle}>
            Hemos enviado un enlace de confirmación a <strong>{registeredEmail}</strong>.
            Revisa tu bandeja de entrada (y la carpeta de spam) y haz clic en el enlace para activar tu cuenta.
          </p>
          <button className={styles.btnFilled} onClick={onClose}>Entendido</button>
        </div>
      </div>
    )
  }

  return (
    <div className={styles.modalOverlay} onClick={handleOverlay}>
      <div className={styles.modal}>
        <div className={styles.modalHeader}>
          <div>
            <div className={styles.modalTitle}>
              {tab === 'signup' ? 'Únete a Epistelaris' : 'Bienvenido de nuevo'}
            </div>
          </div>
          <button className={styles.modalClose} onClick={onClose}>&#x00D7;</button>
        </div>
        <p className={styles.modalSubtitle}>
          {tab === 'signup'
            ? 'Crea tu cuenta de investigador de forma gratuita.'
            : 'Accede a tu panel de investigación.'}
        </p>

        <div className={styles.modalTabs}>
          <button
            className={`${styles.modalTab} ${tab === 'signup' ? styles.modalTabActive : ''}`}
            onClick={() => setTab('signup')}
          >Registrarse</button>
          <button
            className={`${styles.modalTab} ${tab === 'login' ? styles.modalTabActive : ''}`}
            onClick={() => setTab('login')}
          >Iniciar sesión</button>
        </div>

        {(error || notice) && <div className={styles.formError} role="alert">{error || notice}</div>}

        {tab === 'signup' ? (
          <form onSubmit={handleSignup}>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="register-name">Nombre completo</label>
              <input id="register-name" className={styles.formInput} type="text" placeholder="Dra. Elena Montiel" value={name} onChange={(e) => setName(e.target.value)} required />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="register-email">Email institucional</label>
              <input id="register-email" className={styles.formInput} type="email" placeholder="nombre@universidad.edu" value={email} onChange={(e) => setEmail(e.target.value)} required />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="register-password">Contraseña</label>
              <input id="register-password" className={styles.formInput} type="password" placeholder="Mínimo 8 caracteres" value={password} onChange={(e) => setPassword(e.target.value)} required minLength={8} />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="register-institution">Institución / Universidad</label>
              <input id="register-institution" className={styles.formInput} type="text" placeholder="Instituto Veltris de Ciencias del Comportamiento" value={institution} onChange={(e) => setInstitution(e.target.value)} />
            </div>
            <button className={styles.btnFilled} disabled={loading}>
              {loading ? 'Creando cuenta...' : 'Crear cuenta gratuita →'}
            </button>
            <p className={styles.formLegal}>
              Al registrarte aceptas nuestros <span className={styles.linkViolet}>Términos de uso</span> y <span className={styles.linkViolet}>Política de privacidad</span>.
            </p>
          </form>
        ) : (
          <form onSubmit={handleLogin}>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="login-email">Email</label>
              <input id="login-email" className={styles.formInput} type="email" placeholder="tu@email.com" value={email} onChange={(e) => setEmail(e.target.value)} required />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="login-password">Contrasena</label>
              <input id="login-password" className={styles.formInput} type="password" placeholder="••••••••" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </div>
            <div className={styles.forgotRow}>
              <span className={styles.linkViolet}>¿Olvidaste tu contraseña?</span>
            </div>
            <button className={styles.btnFilled} disabled={loading}>
              {loading ? 'Entrando...' : 'Entrar →'}
            </button>
          </form>
        )}
      </div>
    </div>
  )
}

// ─── Landing Page ─────────────────────────────────────────────
export default function Landing() {
  // ?login=1 abre directamente el acceso (lo usan, p.ej., los participantes que vuelven desde su invitación)
  const [searchParams, setSearchParams] = useSearchParams()
  const [modalOpen, setModalOpen] = useState(() => searchParams.get('login') === '1')
  const [modalTab, setModalTab]   = useState(() => (searchParams.get('login') === '1' ? 'login' : 'signup'))
  const [authNotice, setAuthNotice] = useState(null)
  const { user, isAuthenticated, logout } = useAuthContext()
  const navigate = useNavigate()

  const openModal = (tab) => { setModalTab(tab); setModalOpen(true) }
  const closeModal = () => { setModalOpen(false); setAuthNotice(null) }

  // AuthCallback redirige aquí con ?error=... cuando falla la confirmación del email
  useEffect(() => {
    const notice = AUTH_REDIRECT_NOTICES[searchParams.get('error')]
    if (!notice) return
    setAuthNotice(notice)
    openModal('login')
    const rest = new URLSearchParams(searchParams)
    rest.delete('error')
    setSearchParams(rest, { replace: true })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const handleLogout = async () => {
    await logout()
  }

  const goToDashboard = () => {
    const dest = user?.role === 'PARTICIPANT' ? '/participant/dashboard' : '/dashboard'
    navigate(dest)
  }

  const scrollTo = (id) => document.getElementById(id)?.scrollIntoView({ behavior: 'smooth' })

  const heroLeftRef  = useFadeIn()
  const statsRef     = useFadeIn()
  const featuresRef  = useFadeIn()
  const howRef       = useFadeIn()
  const mcpRef       = useFadeIn()
  const whyRef       = useFadeIn()
  const plansRef     = useFadeIn()
  const aboutRef     = useFadeIn()
  const aboutStatsRef = useFadeIn()
  const contactRef   = useFadeIn()
  const contactFormRef = useFadeIn()

  return (
    <div className={styles.page}>
      <Helmet>
        <title>Epistelaris — Plataforma de investigación científica</title>
        <meta name="description" content="Epistelaris es la plataforma de investigación científica para diseñar experimentos estructurados, gestionar participantes y recoger datos rigurosos — con integración nativa para asistentes de IA." />
        <link rel="canonical" href="https://epistelaris.com/" />
      </Helmet>

      {/* ─── NAV ─── */}
      <nav className={styles.nav}>
        <a href="#" className={styles.navLogo}>
          <img src={logoFullClean} alt="Epistelaris — Estrella del conocimiento" className={styles.navLogoImg} />
        </a>
        <ul className={styles.navLinks}>
          <li><button onClick={() => scrollTo('que-hacemos')}>Qué hacemos</button></li>
          <li><button onClick={() => scrollTo('como-funciona')}>Cómo funciona</button></li>
          <li><button onClick={() => scrollTo('integracion-ia')}>Integración con IA</button></li>
          <li><button onClick={() => scrollTo('planes')}>Planes</button></li>
          <li><button onClick={() => scrollTo('contacto')}>Contacto</button></li>
        </ul>
        <div className={styles.navActions}>
          {isAuthenticated && user ? (
            <>
              <button className={styles.btnGhost} onClick={handleLogout}>Cerrar sesión</button>
              <button className={styles.btnPrimary} onClick={goToDashboard}>Ir al panel →</button>
            </>
          ) : (
            <>
              <button className={styles.btnGhost} onClick={() => openModal('login')}>Acceder</button>
              <button className={styles.btnPrimary} onClick={() => openModal('signup')}>Registrarse gratis</button>
            </>
          )}
        </div>
      </nav>

      {/* ─── HERO ─── */}
      <section className={styles.hero} id="hero">
        <div className={styles.heroInner}>
          <div className={`${styles.fadeIn}`} ref={heroLeftRef}>
            <div className={styles.heroTag}>
              <span className={styles.heroTagDot} />
              Plataforma de investigación
            </div>
            <h1 className={styles.heroTitle}>
              <span className="sr-only">Epistelaris — </span>
              Diseña estudios.<br />
              Recoge datos.<br />
              <span className={styles.heroHighlight}>Haz ciencia.</span>
            </h1>
            <p className={styles.heroSubtitle}>
              Epistelaris es la plataforma que permite a investigadores diseñar experimentos estructurados,
              gestionar participantes y recoger datos de forma rigurosa — sin fricción técnica.
            </p>
            <div className={styles.heroCtas}>
              <button className={`${styles.btnLg} ${styles.btnViolet}`} onClick={() => openModal('signup')}>
                Empieza gratis →
              </button>
              <button className={`${styles.btnLg} ${styles.btnOutline}`} onClick={() => scrollTo('como-funciona')}>
                Ver cómo funciona
              </button>
            </div>
            <p className={styles.heroNote}>
              <span>Sin tarjeta de crédito.</span> Gratis para el plan investigador individual.
            </p>
          </div>

          <div className={styles.heroVisual}>
            <img
              src={heroConstellation}
              alt=""
              aria-hidden="true"
              className={styles.heroConstellation}
            />
            <div className={styles.heroCard}>
              <div className={styles.heroCardHeader}>
                <span className={styles.heroCardTitle}>Estudio de ejemplo</span>
                <span className={styles.heroCardBadge}>Vista previa</span>
              </div>
              <div className={styles.heroMetricRow}>
                <div className={styles.heroMetric}>
                  <div className={styles.heroMetricValue}>128</div>
                  <div className={styles.heroMetricLabel}>Participantes</div>
                </div>
                <div className={styles.heroMetric}>
                  <div className={`${styles.heroMetricValue} ${styles.valueCyan}`}>85%</div>
                  <div className={styles.heroMetricLabel}>Tasa de retención</div>
                </div>
              </div>
              <div className={styles.heroChart}>
                <div className={styles.heroChartLabel}>Tiempo medio de respuesta por condición</div>
                <div className={styles.heroBars}>
                  {[38, 52, 44, 68, 30, 58, 46, 62, 40, 70, 50, 34].map((h, i) => (
                    <div
                      key={i}
                      className={`${styles.heroBar} ${i % 2 === 0 ? styles.heroBarViolet : styles.heroBarCyan}`}
                      style={{ height: `${h}%` }}
                    />
                  ))}
                </div>
              </div>
              <div className={styles.heroParticipants}>
                <div className={styles.heroAvatars}>
                  {['EM', 'JR', 'AL'].map((i) => (
                    <div key={i} className={`${styles.heroAvatar} ${styles.heroAvatarSm}`}>{i}</div>
                  ))}
                </div>
                <span className={styles.heroAvatarText}>3 investigadores colaborando en este estudio</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* ─── STATS ─── */}
      <section className={styles.statsSection} id="stats">
        <div className={styles.container}>
          <div className={`${styles.fadeIn} ${styles.statsGrid}`} ref={statsRef}>
            {[
              { pre: '', num: '100', post: '%', label: 'Gratuito durante el periodo beta' },
              { pre: '', num: '0',   post: '€', label: 'Coste actual para investigadores' },
              { pre: '', num: '99',  post: '%', label: 'Disponibilidad del servicio' },
              { pre: '', num: '0',   post: '',  label: 'Datos vendidos a terceros' },
            ].map(({ pre, num, post, label }) => (
              <div key={label} className={styles.statItem}>
                <div className={styles.statValue}>{pre}<span>{num}</span>{post}</div>
                <div className={styles.statLabel}>{label}</div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ─── QUE HACEMOS ─── */}
      <section className={styles.section} id="que-hacemos">
        <div className={styles.container}>
          <div className={`${styles.fadeIn}`} ref={featuresRef}>
            <div className={styles.sectionTag}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Qué hacemos</div>
            <h2 className={styles.sectionTitle}>Una plataforma completa<br />para la investigación moderna</h2>
            <p className={styles.sectionSubtitle}>Desde el diseño del protocolo hasta la exportación de datos, Epistelaris gestiona cada etapa de tu estudio.</p>
          </div>
          <div className={styles.featuresGrid}>
            {[
              { color: 'violet', icon: 'experimentos',   title: 'Diseño experimental estructurado', desc: 'Define la estrategia principal —por brazos, intra-sujeto o por calendario— y usa las fases para construir pretest, postest y seguimientos.' },
              { color: 'cyan',   icon: 'publicaciones',  title: 'Cuestionarios dinámicos',           desc: 'Crea formularios con preguntas de texto, escala, opción múltiple, numéricas o booleanas. Cada fase puede tener su propio conjunto de preguntas.' },
              { color: 'mixed',  icon: 'participantes',  title: 'Gestión de participantes',          desc: 'Invita participantes mediante enlace único. Asignalos a grupos de forma manual o automática y monitoriza su progreso en tiempo real.' },
              { color: 'violet', icon: 'datos',           title: 'Recogida de datos rigurosa',        desc: 'Valida el tipo de cada respuesta automáticamente. Los datos se almacenan con trazabilidad completa: participante, fase, fecha y grupo.' },
              { color: 'cyan',   icon: 'validacion',      title: 'Exportación a CSV',                 desc: 'Descarga todos los datos de tu experimento en formato CSV, listo para importar en SPSS, R, Python o cualquier herramienta de análisis.' },
              { color: 'mixed',  icon: 'etica',           title: 'Seguridad y control de acceso',     desc: 'Autenticación robusta con control de roles. Solo el investigador propietario puede acceder a los datos de su experimento.' },
            ].map(({ color, icon, title, desc }) => (
              <div key={title} className={styles.featureCard}>
                <div className={`${styles.featureIcon} ${styles[`fi_${color}`]}`}><Icon name={icon} className={styles.featureIconImg} /></div>
                <div className={styles.featureTitle}>{title}</div>
                <div className={styles.featureDesc}>{desc}</div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ─── COMO FUNCIONA ─── */}
      <section className={styles.sectionGradient} id="como-funciona">
        <div className={styles.container}>
          <img src={bgConstellation} alt="" aria-hidden="true" className={styles.howConstellation} />
          <div className={`${styles.fadeIn}`} ref={howRef}>
            <div className={styles.sectionTag}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Cómo funciona</div>
            <h2 className={styles.sectionTitle}>De la hipótesis<br />a los datos en minutos</h2>
          </div>
          <div className={styles.howInner}>
            <div className={styles.steps}>
              {[
                { n: '1', title: 'Crea tu experimento',                  desc: 'Define el título, la estrategia de ejecución y las fechas. El experimento empieza en borrador — puedes configurarlo antes de activarlo.' },
                { n: '2', title: 'Configura fases, grupos y preguntas',  desc: 'Estructura tu protocolo: crea fases temporales, define grupos de participantes y diseña los cuestionarios de cada fase.' },
                { n: '3', title: 'Invita a los participantes',            desc: 'Genera un enlace único de invitación. Los participantes rellenan sus datos y quedan inscritos al estudio directamente.' },
                { n: '4', title: 'Recoge y exporta los datos',            desc: 'Monitoriza las respuestas en tiempo real. Cuando el estudio termina, exporta todo a CSV y analiza con tus herramientas habituales.' },
              ].map(({ n, title, desc }, i, arr) => (
                <div key={n}>
                  <div className={styles.step}>
                    <div className={styles.stepNum}>{n}</div>
                    <div>
                      <div className={styles.stepTitle}>{title}</div>
                      <div className={styles.stepDesc}>{desc}</div>
                    </div>
                  </div>
                  {i < arr.length - 1 && <div className={styles.stepConnector} />}
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* ─── INTEGRACIÓN MCP ─── */}
      <section className={styles.sectionVioletTint} id="integracion-ia">
        <div className={styles.container}>
          <div className={`${styles.fadeIn}`} ref={mcpRef}>
            <div className={styles.sectionTag}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Integración con IA</div>
            <h2 className={styles.sectionTitle}>Tu investigación, accesible<br />desde cualquier IA compatible con MCP</h2>
            <p className={styles.sectionSubtitle}>Epistelaris expone un servidor MCP (Model Context Protocol) para consultar tus estudios, convertir una idea en un protocolo riguroso y configurar experimentos en borrador desde tu asistente de IA.</p>
          </div>
          <div className={styles.featuresGrid}>
            {[
              { color: 'violet', icon: 'analisis',     title: 'Protocolo metodológico guiado', desc: 'Estructura pregunta, hipótesis, muestra, mediciones, sesgos, análisis, ética y datos antes de crear el estudio.' },
              { color: 'cyan',   icon: 'etica',         title: 'Escritura bajo tu control',    desc: 'Puede crear y editar borradores cuando se lo pidas, pero no elimina datos y confirma contigo las acciones irreversibles.' },
              { color: 'mixed',  icon: 'datos',         title: 'Compatible con Claude y más',  desc: 'Conecta Epistelaris a Claude o a cualquier cliente compatible con el estándar abierto Model Context Protocol.' },
            ].map(({ color, icon, title, desc }) => (
              <div key={title} className={styles.featureCard}>
                <div className={`${styles.featureIcon} ${styles[`fi_${color}`]}`}><Icon name={icon} className={styles.featureIconImg} /></div>
                <div className={styles.featureTitle}>{title}</div>
                <div className={styles.featureDesc}>{desc}</div>
              </div>
            ))}
          </div>
          <McpConnectBox />
        </div>
      </section>

      {/* ─── POR QUE ─── */}
      <section className={styles.section} id="por-que">
        <div className={styles.container}>
          <div className={`${styles.fadeIn}`} ref={whyRef}>
            <div className={styles.sectionTag}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Por qué Epistelaris</div>
            <h2 className={styles.sectionTitle}>Construida por y para<br />investigadores</h2>
            <p className={styles.sectionSubtitle}>No es una herramienta de encuestas genérica. Epistelaris está diseñada entendiendo la lógica del método científico.</p>
          </div>
          <div className={styles.reasonsGrid}>
            {[
              { icon: 'analisis',      title: 'Diseño metodológico real',                desc: 'Soporta los principales diseños experimentales usados en ciencias del comportamiento, educación y salud.' },
              { icon: 'colaboracion',  title: 'Sin fricción para los participantes',      desc: 'Los participantes acceden mediante un enlace, sin necesidad de crear una cuenta previa. La experiencia es fluida y clara.' },
              { icon: 'publicaciones', title: 'Formularios configurables por experimento', desc: 'El investigador define qué datos recoger en cada fase. Los cuestionarios se adaptan al diseño del estudio, no al revés.' },
              { icon: 'datos',         title: 'Datos listos para analizar',               desc: 'Exportación a CSV estructurado compatible con SPSS, R, Python y Excel desde el primer clic.' },
            ].map(({ icon, title, desc }) => (
              <div key={title} className={styles.reasonCard}>
                <div className={styles.reasonIcon}><Icon name={icon} className={styles.reasonIconImg} /></div>
                <div>
                  <div className={styles.reasonTitle}>{title}</div>
                  <div className={styles.reasonDesc}>{desc}</div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ─── PLANES ─── */}
      <section className={styles.sectionVioletTint} id="planes">
        <div className={styles.container}>
          <div className={`${styles.fadeIn} ${styles.textCenter}`} ref={plansRef}>
            <div className={`${styles.sectionTag} ${styles.tagCenter}`}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Planes</div>
            <h2 className={styles.sectionTitle}>Actualmente gratuito.<br />Planes de pago, próximamente.</h2>
            <p className={`${styles.sectionSubtitle} ${styles.subtitleCenter}`}>Durante la fase beta, Epistelaris es completamente gratuita. Los planes de pago llegarán más adelante — te avisaremos con tiempo.</p>
          </div>
          <div className={styles.plansGrid}>
            <div className={`${styles.planCard} ${styles.planCardFeatured}`}>
              <div className={styles.planBadge}>Plan actual</div>
              <div className={styles.planName}>Gratuito</div>
              <div className={styles.planPrice}>0€ <span>/ mes</span></div>
              <div className={styles.planDesc}>Acceso completo durante la fase beta, sin límites artificiales ni tarjeta de crédito.</div>
              <div className={styles.planDivider} />
              <ul className={styles.planFeatures}>
                {['Hasta 3 experimentos activos', 'Hasta 50 participantes por experimento', 'Todos los tipos de pregunta', 'Exportación a CSV', 'Invitaciones por enlace'].map(f => <li key={f}>{f}</li>)}
                {['Análisis estadístico básico', 'Colaboración en equipo', 'Soporte prioritario'].map(f => <li key={f} className={styles.planFeatDisabled}>{f}</li>)}
              </ul>
              <button className={`${styles.btnPlan} ${styles.btnPlanOutline}`} onClick={() => openModal('signup')}>Empezar gratis</button>
            </div>

            <div className={styles.planCard}>
              <div className={styles.planBadge}>Proximamente</div>
              <div className={styles.planName}>Researcher</div>
              <div className={styles.planPrice}>— <span>/ mes</span></div>
              <div className={styles.planDesc}>Para investigadores activos con estudios más grandes y complejos.</div>
              <div className={styles.planDivider} />
              <ul className={styles.planFeatures}>
                {['Experimentos ilimitados', 'Participantes ilimitados', 'Todos los tipos de pregunta', 'Exportación a CSV', 'Invitaciones por enlace y email', 'Análisis estadístico básico'].map(f => <li key={f}>{f}</li>)}
                {['Colaboración en equipo', 'Soporte prioritario'].map(f => <li key={f} className={styles.planFeatDisabled}>{f}</li>)}
              </ul>
              <button className={`${styles.btnPlan} ${styles.btnPlanGhost}`} disabled>Disponible pronto</button>
            </div>

            <div className={styles.planCard}>
              <div className={styles.planBadge}>Proximamente</div>
              <div className={styles.planName}>Institution</div>
              <div className={styles.planPrice}>A medida</div>
              <div className={styles.planDesc}>Para universidades, centros de investigación y equipos multidisciplinares.</div>
              <div className={styles.planDivider} />
              <ul className={styles.planFeatures}>
                {['Todo del plan Researcher', 'Múltiples investigadores', 'Roles y permisos por equipo', 'Exportación avanzada', 'Análisis estadístico completo', 'Integración con sistemas externos', 'Soporte dedicado', 'SLA garantizado'].map(f => <li key={f}>{f}</li>)}
              </ul>
              <button className={`${styles.btnPlan} ${styles.btnPlanGhost}`} disabled>Disponible pronto</button>
            </div>
          </div>
        </div>
      </section>

      {/* ─── SOBRE NOSOTROS ─── */}
      <section className={styles.section} id="sobre-nosotros">
        <img src={bgSpiral} alt="" aria-hidden="true" className={`${styles.sectionBgTexture} ${styles.bgSobre}`} />
        <div className={styles.container}>
          <div className={styles.aboutInner}>
            <div className={`${styles.fadeIn} ${styles.aboutText}`} ref={aboutRef}>
              <div className={styles.sectionTag}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Sobre nosotros</div>
              <h2 className={styles.sectionTitle}>Un proyecto con vocación<br />científica, en expansión</h2>
              <p className={styles.aboutPara}>Epistelaris nace de un afán genuino de investigación: la convicción de que el rigor metodológico y la filosofía de la ciencia no deberían ser privilegio de unos pocos, sino una herramienta accesible para cualquier persona con curiosidad e interés científico.</p>
              <p className={styles.aboutPara}>Actualmente el proyecto se encuentra en fase de pruebas, y evoluciona con cada estudio que se diseña en la plataforma. Nuestro horizonte es de expansión constante: aspiramos a construir una auténtica mancomunidad científica — una comunidad de investigadores e instituciones que comparten protocolos, datos y conocimiento bajo un mismo compromiso con el método experimental.</p>
              <div className={styles.aboutValues}>
                {['Vocación investigadora', 'Filosofía de la ciencia aplicada', 'Actualmente en fase de pruebas', 'Comunidad científica en expansión'].map(v => (
                  <div key={v} className={styles.aboutValue}>{v}</div>
                ))}
              </div>
            </div>
            <div className={`${styles.fadeIn} ${styles.aboutStats}`} style={{ transitionDelay: '0.2s' }} ref={aboutStatsRef}>
              {[
                { val: 'Beta', sup: '', label: 'Fase actual del proyecto' },
                { val: '2026', sup: '', label: 'Año de origen' },
                { val: 'Abierta', sup: '', label: 'A la comunidad científica' },
                { val: '∞', sup: '', label: 'Vocación de expansión' },
              ].map(({ val, sup, label }) => (
                <div key={label} className={styles.aboutStatCard}>
                  <div className={styles.aboutStatValue}>{val}<span>{sup}</span></div>
                  <div className={styles.aboutStatLabel}>{label}</div>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* ─── CONTACTO ─── */}
      <section className={styles.sectionContactTint} id="contacto">
        <div className={styles.container}>
          <div className={styles.contactInner}>
            <div className={`${styles.fadeIn} ${styles.contactInfo}`} ref={contactRef}>
              <div className={styles.sectionTag}><img src={sparkleAccent} alt="" className={styles.tagSparkle} /> Contacto</div>
              <h2 className={styles.sectionTitle}>¿Hablamos?</h2>
              <p className={styles.contactInfoPara}>Si tienes preguntas sobre la plataforma, quieres un plan institucional o simplemente quieres compartir tu caso de uso, estamos aqui.</p>
              {[
                { icon: '@', text: 'info@epistelaris.com' },
                { icon: '#', text: 'Disponible para instituciones académicas en toda España y Latinoamérica' },
                { icon: '~', text: 'Respondemos en menos de 24h en días laborables' },
              ].map(({ icon, text }) => (
                <div key={text} className={styles.contactDetail}>
                  <div className={styles.contactDetailIcon}>{icon}</div>
                  <span>{text}</span>
                </div>
              ))}
            </div>
            <div className={`${styles.fadeIn}`} style={{ transitionDelay: '0.2s' }} ref={contactFormRef}>
              <ContactForm />
            </div>
          </div>
        </div>
      </section>

      {/* ─── FOOTER ─── */}
      <footer className={styles.footer}>
        <div className={styles.container}>
          <div className={styles.footerGrid}>
            <div className={styles.footerBrand}>
              <div className={styles.navLogo}>
                <img src={logoFullClean} alt="Epistelaris — Estrella del conocimiento" className={`${styles.navLogoImg} ${styles.footerLogoImg}`} />
              </div>
              <p className={styles.footerTagline}>Plataforma de investigación científica</p>
            </div>
            <div className={styles.footerCol}>
              <h4>Contacto</h4>
              <ul>
                <li><a href="#contacto">info@epistelaris.com</a></li>
              </ul>
            </div>
            <div className={styles.footerCol}>
              <h4>Legal</h4>
              <ul>
                <li><a href="/aviso-legal">Aviso Legal</a></li>
                <li><a href="/politica-cookies">Política de Cookies</a></li>
              </ul>
            </div>
          </div>
          <div className={styles.footerBottom}>
            <p>© 2026 Epistelaris. Todos los derechos reservados.</p>
          </div>
        </div>
      </footer>

      {/* ─── AUTH MODAL ─── */}
      <AuthModal isOpen={modalOpen} initialTab={modalTab} onClose={closeModal} notice={authNotice} />
    </div>
  )
}
