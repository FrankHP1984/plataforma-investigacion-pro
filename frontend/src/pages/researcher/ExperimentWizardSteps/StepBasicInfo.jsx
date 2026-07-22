import styles from '../ExperimentWizard.module.css'
import { isDateRangeValid } from '../../../utils/validation'
import { IcoCheck } from './icons'
import { DESIGN_OPTIONS } from './helpers'

export default function StepBasicInfo({ wizard }) {
  const { basic, setBasic, formError, dateError, setDateError } = wizard

  return (
    <>
      <div className={styles.stepHeader}>
        <div className={styles.stepEyebrow}>Paso 1 de 5</div>
        <h1 className={styles.stepTitle}>Configuracion basica</h1>
        <p className={styles.stepDesc}>Define el nombre, objetivo y estructura temporal del experimento.</p>
      </div>

      {formError && (
        <div style={{ marginBottom: 20, padding: '10px 14px', background: 'rgba(239,68,68,0.1)', border: '1px solid rgba(239,68,68,0.3)', borderRadius: 8, fontSize: 13, color: '#f87171' }}>
          {formError}
        </div>
      )}

      <div className={styles.formSection}>
        <div className={styles.formSectionTitle}>Identificacion</div>
        <div className={styles.field} style={{ marginBottom: 16 }}>
          <label className={`${styles.fieldLabel} ${styles.required}`} htmlFor="wiz-title">Titulo del experimento</label>
          <input
            id="wiz-title"
            className={styles.fieldInput}
            value={basic.title}
            onChange={e => setBasic(b => ({ ...b, title: e.target.value }))}
            placeholder="Escribe un titulo claro y descriptivo..."
            maxLength={120}
          />
          <div className={styles.fieldChar}>{basic.title.length} / 120</div>
        </div>
        <div className={styles.field}>
          <label className={styles.fieldLabel} htmlFor="wiz-description">Descripcion del estudio</label>
          <textarea
            id="wiz-description"
            className={styles.fieldTextarea}
            value={basic.description}
            onChange={e => setBasic(b => ({ ...b, description: e.target.value }))}
            placeholder="Explica el objetivo del estudio. Los participantes la veran al recibir la invitacion."
            rows={3}
          />
        </div>
      </div>

      <div className={styles.formSection}>
        <div className={styles.formSectionTitle}>Diseno experimental</div>
        <div className={styles.designGrid}>
          {DESIGN_OPTIONS.map(d => (
            <div
              key={d.id}
              className={`${styles.designCard} ${basic.design === d.id ? styles.designCardSelected : ''}`}
              onClick={() => setBasic(b => ({ ...b, design: d.id }))}
            >
              <div className={styles.designCheck}><IcoCheck /></div>
              <div className={styles.designIcon} style={{ background: d.color + '22', border: `1px solid ${d.color}44` }}>
                <svg viewBox="0 0 24 24" fill="none" stroke={d.color} strokeWidth="2" style={{ width: 16, height: 16 }}>
                  <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
                </svg>
              </div>
              <div className={styles.designName}>{d.name}</div>
              <div className={styles.designDesc}>{d.desc}</div>
            </div>
          ))}
        </div>
      </div>

      <div className={styles.formSection}>
        <div className={styles.formSectionTitle}>Periodo del estudio</div>
        <div className={styles.formGrid2}>
          <div className={styles.field}>
            <label className={`${styles.fieldLabel} ${styles.required}`} htmlFor="wiz-start-date">Fecha y hora de inicio</label>
            <input
              id="wiz-start-date"
              className={styles.fieldInput}
              type="datetime-local"
              value={basic.startDate}
              onChange={e => {
                const val = e.target.value
                setBasic(b => ({ ...b, startDate: val }))
                setDateError(isDateRangeValid(val, basic.endDate) || '')
              }}
            />
          </div>
          <div className={styles.field}>
            <label className={`${styles.fieldLabel} ${styles.required}`} htmlFor="wiz-end-date">Fecha y hora de fin estimada</label>
            <input
              id="wiz-end-date"
              className={styles.fieldInput}
              type="datetime-local"
              value={basic.endDate}
              onChange={e => {
                const val = e.target.value
                setBasic(b => ({ ...b, endDate: val }))
                setDateError(isDateRangeValid(basic.startDate, val) || '')
              }}
            />
          </div>
        </div>
        {dateError && <p className={styles.fieldError}>{dateError}</p>}
      </div>

      <div className={styles.formSection}>
        <div className={styles.formSectionTitle}>Textos del estudio</div>
        <div className={styles.field} style={{ marginBottom: 16 }}>
          <label className={styles.fieldLabel} htmlFor="wiz-consent-text">Texto de consentimiento informado</label>
          <textarea
            id="wiz-consent-text"
            className={styles.fieldTextarea}
            value={basic.consentText}
            onChange={e => setBasic(b => ({ ...b, consentText: e.target.value }))}
            placeholder="Explica qué datos se recopilan, cómo se usarán y cómo puede retirarse el participante..."
            rows={4}
          />
          <div className={styles.fieldHint}>Opcional. Se mostrará al participante al inscribirse.</div>
        </div>
        <div className={styles.field}>
          <label className={styles.fieldLabel} htmlFor="wiz-debriefing-text">Texto de desengaño (debriefing)</label>
          <textarea
            id="wiz-debriefing-text"
            className={styles.fieldTextarea}
            value={basic.debriefingText}
            onChange={e => setBasic(b => ({ ...b, debriefingText: e.target.value }))}
            placeholder="Explica el objetivo real del estudio una vez finalizado..."
            rows={4}
          />
          <div className={styles.fieldHint}>Opcional. Se mostrará al participante al completar todas las fases.</div>
        </div>
      </div>
    </>
  )
}
