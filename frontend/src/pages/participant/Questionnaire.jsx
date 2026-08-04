import { useParams, useNavigate } from 'react-router-dom'
import { useQuestionnaire } from '../../hooks/useQuestionnaire'
import styles from './Questionnaire.module.css'

const IconCheckCircle = () => (
  <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--cyan)" strokeWidth="2">
    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/>
    <polyline points="22 4 12 14.01 9 11.01"/>
  </svg>
)

const IconClock = () => (
  <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="var(--muted)" strokeWidth="1.5">
    <circle cx="12" cy="12" r="10"/>
    <polyline points="12 6 12 12 16 14"/>
  </svg>
)

function fmtDatetime(isoStr) {
  if (!isoStr) return ''
  const d = new Date(isoStr)
  return d.toLocaleString('es-ES', {
    weekday: 'long', day: 'numeric', month: 'long',
    year: 'numeric', hour: '2-digit', minute: '2-digit'
  })
}

export default function Questionnaire() {
  const { enrollmentId } = useParams()
  const navigate = useNavigate()

  const {
    loading, enrollment, questions, currentIndex, setCurrentIndex, answers,
    completed, submitting, error,
    waitingFor, nextPhase, designType,
    mostrarConsentimiento, textoConsentimiento, consentLeido, setConsentLeido, firmandoConsentimiento,
    debriefingText,
    currentQuestion, progress,
    handleAnswer, handleNext, handlePrevious, handleAceptarConsentimiento,
    getTypeBadgeClass, getTypeLabel,
  } = useQuestionnaire(enrollmentId)

  const renderInput = () => {
    if (!currentQuestion) return null
    const val = answers[currentQuestion.responseKey || String(currentQuestion.id)]

    switch (currentQuestion.type) {
      case 'NUMBER':
        return (
          <div className={styles.numberInputWrap}>
            <input
              type="number"
              className={styles.numberInput}
              value={val || ''}
              onChange={e => handleAnswer(e.target.value)}
              placeholder="0"
            />
            {currentQuestion.unit && <span className={styles.numberUnit}>{currentQuestion.unit}</span>}
          </div>
        )

      case 'SCALE': {
        const min = currentQuestion.minValue ?? 1
        const max = currentQuestion.maxValue ?? 10
        const values = []
        for (let v = min; v <= max; v++) values.push(v)
        return (
          <div className={styles.scaleWrap}>
            <div className={styles.scaleLabels}>
              <span>{min}</span>
              <span>{max}</span>
            </div>
            <div className={styles.scaleTrack}>
              {values.map(v => (
                <button
                  key={v}
                  type="button"
                  className={`${styles.scaleBtn} ${val === v ? styles.selected : ''}`}
                  onClick={() => handleAnswer(v)}
                >
                  {v}
                </button>
              ))}
            </div>
          </div>
        )
      }

      case 'TEXT':
        return (
          <textarea
            className={styles.textInput}
            value={val || ''}
            onChange={e => handleAnswer(e.target.value)}
            placeholder="Escribe tu respuesta aquí..."
          />
        )

      case 'BOOLEAN':
        return (
          <div className={styles.booleanOptions}>
            <button
              type="button"
              className={`${styles.booleanBtn} ${val === true ? styles.selected : ''}`}
              onClick={() => handleAnswer(true)}
            >
              Sí
            </button>
            <button
              type="button"
              className={`${styles.booleanBtn} ${val === false ? styles.selected : ''}`}
              onClick={() => handleAnswer(false)}
            >
              No
            </button>
          </div>
        )

      case 'MULTIPLE_CHOICE':
        return (
          <div className={styles.multipleOptions} role="radiogroup" aria-label="Opciones de respuesta">
            {(currentQuestion.options || []).map((option, idx) => (
              <button
                key={idx}
                type="button"
                role="radio"
                aria-checked={val === option}
                className={`${styles.multipleOption} ${val === option ? styles.selected : ''}`}
                onClick={() => handleAnswer(option)}
              >
                <div className={styles.optionRadio}></div>
                <span>{option}</span>
              </button>
            ))}
          </div>
        )

      default:
        return <div>Tipo de pregunta no soportado</div>
    }
  }

  if (loading) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'var(--text)' }}>
        Cargando cuestionario...
      </div>
    )
  }

  if (error && !enrollment) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'var(--text)', flexDirection: 'column', gap: '1rem' }}>
        <p>{error}</p>
        <button className={styles.btnPrimary} onClick={() => navigate('/participant/dashboard')}>Volver al panel</button>
      </div>
    )
  }

  // Pantalla de espera temporal
  if (waitingFor) {
    return (
      <div className={styles.container}>
        <div className={styles.header}>
          <div className={styles.logo}>Epistelaris</div>
          <div className={styles.headerActions}>
            <button className={styles.btnGhostSm} onClick={() => navigate('/participant/dashboard')}>Salir</button>
          </div>
        </div>
        <div className={styles.main}>
          <div className={styles.qWrapper}>
            <div className={styles.qCard}>
              <div className={styles.completionCard}>
                <div className={styles.completionIcon}><IconClock /></div>
                <div className={styles.completionTitle}>
                  {waitingFor.reason === 'experiment'
                    ? 'El estudio aún no ha comenzado'
                    : `La fase "${waitingFor.label}" aún no ha comenzado`}
                </div>
                <div className={styles.completionDesc}>
                  Podrás acceder a las preguntas a partir del<br />
                  <strong>{fmtDatetime(waitingFor.startDate)}</strong>
                </div>
                <button className={styles.btnPrimary} onClick={() => navigate('/participant/dashboard')}>
                  Volver al panel
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    )
  }

  if (mostrarConsentimiento) {
    return (
      <div className={styles.container}>
        <div className={styles.header}>
          <div className={styles.logo}>Epistelaris</div>
          <div className={styles.headerActions}>
            <button className={styles.btnGhostSm} onClick={() => navigate('/participant/dashboard')}>Salir</button>
          </div>
        </div>
        <div className={styles.main}>
          <div className={styles.qWrapper}>
            <div className={styles.qCard}>
              <div style={{ marginBottom: 8 }}>
                <div style={{ fontSize: 11, fontWeight: 600, color: 'var(--cyan)', textTransform: 'uppercase', letterSpacing: '0.08em', marginBottom: 8 }}>
                  Consentimiento informado
                </div>
                <div style={{ fontSize: 18, fontWeight: 700, color: 'var(--text)', marginBottom: 16 }}>
                  Antes de continuar, lee y acepta el consentimiento
                </div>
              </div>

              <div style={{
                maxHeight: 320, overflowY: 'auto', padding: '14px 16px',
                background: 'rgba(255,255,255,0.04)', borderRadius: 8,
                border: '1px solid rgba(255,255,255,0.08)',
                fontSize: 14, lineHeight: 1.7, color: 'var(--muted)',
                marginBottom: 20, whiteSpace: 'pre-wrap'
              }}>
                {textoConsentimiento}
              </div>

              <label htmlFor="consentimiento-checkbox" style={{ display: 'flex', alignItems: 'flex-start', gap: 10, cursor: 'pointer', marginBottom: 24 }}>
                <input
                  id="consentimiento-checkbox"
                  type="checkbox"
                  checked={consentLeido}
                  onChange={e => setConsentLeido(e.target.checked)}
                  style={{ marginTop: 3, accentColor: 'var(--cyan)', width: 16, height: 16, flexShrink: 0 }}
                />
                <span style={{ fontSize: 14, color: 'var(--text)' }}>
                  He leído el consentimiento informado y acepto participar en este estudio voluntariamente.
                </span>
              </label>

              <div className={styles.qNav}>
                <button className={styles.btnSecondary} onClick={() => navigate('/participant/dashboard')}>
                  Declinar y salir
                </button>
                <button
                  className={styles.btnPrimary}
                  onClick={handleAceptarConsentimiento}
                  disabled={!consentLeido || firmandoConsentimiento}
                >
                  {firmandoConsentimiento ? 'Guardando...' : 'Acepto y continúo'}
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    )
  }

  if (completed) {
    return (
      <div className={styles.container}>
        <div className={styles.header}>
          <div className={styles.logo}>Epistelaris</div>
        </div>
        <div className={styles.main}>
          <div className={styles.qWrapper}>
            <div className={styles.qCard}>
              <div className={styles.completionCard}>
                <div className={styles.completionIcon}><IconCheckCircle /></div>
                <div className={styles.completionTitle}>
                  {nextPhase ? '¡Fase completada!' : '¡Cuestionario completado!'}
                </div>
                <div className={styles.completionDesc}>
                  {nextPhase
                    ? <>Tus respuestas han sido guardadas. La siguiente fase, <strong>{nextPhase.name}</strong>, comenzará el <strong>{fmtDatetime(nextPhase.startDate)}</strong>.</>
                    : 'Gracias por completar este cuestionario. Tus respuestas han sido guardadas correctamente.'
                  }
                </div>
                {debriefingText && !nextPhase && (
                  <div style={{
                    marginTop: 24, textAlign: 'left', padding: '16px 18px',
                    background: 'rgba(0,212,170,0.06)', borderRadius: 10,
                    border: '1px solid rgba(0,212,170,0.2)', fontSize: 14,
                    lineHeight: 1.7, color: 'var(--muted)', whiteSpace: 'pre-wrap',
                    maxHeight: 280, overflowY: 'auto'
                  }}>
                    <div style={{ fontSize: 11, fontWeight: 600, color: 'var(--cyan)', textTransform: 'uppercase', letterSpacing: '0.08em', marginBottom: 10 }}>
                      Información sobre el estudio
                    </div>
                    {debriefingText}
                  </div>
                )}
                <button className={styles.btnPrimary} onClick={() => navigate('/participant/dashboard')}>
                  Volver al panel
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    )
  }

  if (questions.length === 0 && !loading) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'var(--text)', flexDirection: 'column', gap: '1rem' }}>
        <p>Esta fase no tiene preguntas todavía.</p>
        <button className={styles.btnPrimary} onClick={() => navigate('/participant/dashboard')}>Volver al panel</button>
      </div>
    )
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.logo}>Epistelaris</div>

        <div className={styles.studyContext}>
          <div className={styles.studyName}>{enrollment?.experimentTitle || 'Cuestionario'}</div>
          {currentQuestion?.phaseName && (
            <div className={styles.phaseLabel}>{currentQuestion.phaseName}</div>
          )}
        </div>

        <div className={styles.headerActions}>
          <button className={styles.btnGhostSm} onClick={() => navigate('/participant/dashboard')}>
            Salir
          </button>
        </div>
      </div>

      <div className={styles.progressBand}>
        <div className={styles.progressLabel}>
          Pregunta {currentIndex + 1} de {questions.length}
        </div>
        <div className={styles.progressTrack}>
          <div className={styles.progressFill} style={{ width: `${progress}%` }} />
        </div>
        <div className={styles.qDots}>
          {questions.map((_, idx) => (
            <button
              key={idx}
              type="button"
              aria-label={`Ir a la pregunta ${idx + 1}`}
              aria-current={idx === currentIndex ? 'step' : undefined}
              className={`${styles.qDot} ${
                idx < currentIndex ? styles.done : idx === currentIndex ? styles.active : ''
              }`}
              onClick={() => setCurrentIndex(idx)}
            />
          ))}
        </div>
      </div>

      <div className={styles.main}>
        <div className={styles.qWrapper}>

          {/* Aviso de sesión única para Cross-Sectional */}
          {designType === 'CROSS_SECTIONAL' && currentIndex === 0 && (
            <div style={{ marginBottom: 16, padding: '10px 14px', background: '#FB923C10', borderRadius: 8, border: '1px solid #FB923C33', fontSize: 13, color: '#FB923C', display: 'flex', gap: 8, alignItems: 'flex-start' }}>
              <span style={{ fontWeight: 600, flexShrink: 0 }}>Encuesta de sesión única.</span>
              <span style={{ color: 'var(--muted)' }}>Una vez enviadas tus respuestas no podrás modificarlas.</span>
            </div>
          )}

          {currentQuestion?.phaseName && (
            <div className={styles.phasePill}>
              <div className={styles.phasePillDot}></div>
              {currentQuestion.phaseName}{currentQuestion.conditionName ? ` / ${currentQuestion.conditionName}` : ''}
            </div>
          )}

          {currentQuestion && (
            <div className={styles.qCard}>
              {error && <div style={{ color: 'var(--red)', marginBottom: '1rem', fontSize: '0.875rem' }}>{error}</div>}

              <div className={styles.qMeta}>
                <div className={styles.qNumber}>Pregunta {currentIndex + 1}/{questions.length}</div>
                <div className={`${styles.qTypeBadge} ${getTypeBadgeClass(currentQuestion.type, styles)}`}>
                  {getTypeLabel(currentQuestion.type)}
                </div>
              </div>

              <div className={styles.qText}>{currentQuestion.text}</div>
              {currentQuestion.description && (
                <div className={styles.qSub}>{currentQuestion.description}</div>
              )}

              {renderInput()}

              <div className={styles.qNav}>
                <button
                  className={styles.btnSecondary}
                  onClick={handlePrevious}
                  disabled={currentIndex === 0}
                  style={{ visibility: currentIndex === 0 ? 'hidden' : 'visible' }}
                >
                  Anterior
                </button>
                <button
                  className={styles.btnPrimary}
                  onClick={handleNext}
                  disabled={submitting || answers[currentQuestion.responseKey || String(currentQuestion.id)] === undefined}
                >
                  {submitting ? 'Enviando...' : currentIndex === questions.length - 1 ? 'Finalizar' : 'Siguiente'}
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
