import styles from '../ExperimentWizard.module.css'
import { IcoCheck, IcoX, IcoBolt } from './icons'
import { DESIGN_LABELS, fmtDate } from './helpers'

export default function StepReview({ wizard }) {
  const {
    basic, phases, groups, questions, totalQuestions, fasesOk, hintFases,
    goTo, saving, handleActivate, handleFinish,
  } = wizard

  // Punto débil corregido al extraer este componente: "needsGroups" se usaba en la lista de
  // verificación sin estar definido en ese ámbito (solo existía dentro del IIFE de más abajo),
  // lo que lanzaba un ReferenceError en tiempo de ejecución al renderizar este paso.
  const needsGroups = basic.design === 'BETWEEN_SUBJECTS'
  const groupsOk = !needsGroups || groups.length >= 2
  const allOk = fasesOk && groupsOk && totalQuestions > 0

  return (
    <>
      <div className={styles.stepHeader}>
        <div className={styles.stepEyebrow}>Paso 5 de 5</div>
        <h1 className={styles.stepTitle}>Revision y publicacion</h1>
        <p className={styles.stepDesc}>Revisa la configuracion antes de guardar o activar el experimento.</p>
      </div>

      <div className={styles.summarySection}>
        <div className={styles.summaryHeader}>
          <div className={styles.summarySectionTitle}>Configuracion basica</div>
          <button className={styles.summaryEditBtn} onClick={() => goTo(1)}>Editar</button>
        </div>
        <div className={styles.summaryRow}><span className={styles.summaryLabel}>Titulo</span><span className={styles.summaryVal}>{basic.title || '—'}</span></div>
        <div className={styles.summaryRow}><span className={styles.summaryLabel}>Diseno</span><span className={styles.summaryVal}>{DESIGN_LABELS[basic.design] || basic.design}</span></div>
        <div className={styles.summaryRow}><span className={styles.summaryLabel}>Periodo</span><span className={styles.summaryVal}>{basic.startDate ? `${fmtDate(basic.startDate)} — ${fmtDate(basic.endDate)}` : '—'}</span></div>
      </div>

      <div className={styles.summarySection}>
        <div className={styles.summaryHeader}>
          <div className={styles.summarySectionTitle}>Fases ({phases.length})</div>
          <button className={styles.summaryEditBtn} onClick={() => goTo(2)}>Editar</button>
        </div>
        {phases.length === 0
          ? <div className={styles.summaryEmpty}>Sin fases configuradas</div>
          : phases.map((p, i) => (
            <div key={p.id} className={styles.summaryRow}>
              <span className={styles.summaryLabel}>Fase {i + 1}</span>
              <span className={styles.summaryVal}>{p.name}{p.startDate ? ` · ${fmtDate(p.startDate)}` : ''}</span>
            </div>
          ))
        }
      </div>

      <div className={styles.summarySection}>
        <div className={styles.summaryHeader}>
          <div className={styles.summarySectionTitle}>Grupos ({groups.length})</div>
          <button className={styles.summaryEditBtn} onClick={() => goTo(3)}>Editar</button>
        </div>
        {groups.length === 0
          ? <div className={styles.summaryEmpty}>Sin grupos configurados</div>
          : groups.map(g => (
            <div key={g.id} className={styles.summaryRow}>
              <span className={styles.summaryLabel} style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                <span style={{ width: 8, height: 8, borderRadius: '50%', background: g.color, display: 'inline-block', flexShrink: 0 }} />
                {g.name}
              </span>
              <span className={styles.summaryVal}>{g.description || '—'}</span>
            </div>
          ))
        }
      </div>

      <div className={styles.summarySection}>
        <div className={styles.summaryHeader}>
          <div className={styles.summarySectionTitle}>Preguntas ({totalQuestions})</div>
          <button className={styles.summaryEditBtn} onClick={() => goTo(4)}>Editar</button>
        </div>
        {phases.map(p => (
          <div key={p.id} className={styles.summaryRow}>
            <span className={styles.summaryLabel}>{p.name}</span>
            <span className={styles.summaryVal}>{(questions[p.id] || []).length} pregunta(s)</span>
          </div>
        ))}
      </div>

      <div className={styles.summarySection}>
        <div className={styles.summarySectionTitle} style={{ marginBottom: 16 }}>Lista de verificacion</div>
        <div className={styles.checklist}>
          {[
            { ok: basic.title.length > 0, text: 'Titulo del experimento' },
            { ok: fasesOk,                 text: `${phases.length} fase(s) definida(s)`, hint: hintFases },
            { ok: !needsGroups || groups.length >= 2, text: `${groups.length} grupo(s) configurado(s)`, hint: needsGroups && groups.length < 2 ? 'Entre-sujetos necesita al menos 2 grupos' : '' },
            { ok: totalQuestions > 0,      text: `${totalQuestions} pregunta(s) en total`, hint: totalQuestions === 0 ? 'Añade preguntas en el paso anterior' : '' },
          ].map((c, i) => (
            <div key={i} className={styles.checkItem}>
              <div className={`${styles.checkCircle} ${c.ok ? styles.checkOk : styles.checkErr}`}>
                {c.ok ? <IcoCheck /> : <IcoX />}
              </div>
              <div>
                <div className={styles.checkText}>{c.text}</div>
                {c.hint && <div className={styles.checkHint}>{c.hint}</div>}
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className={styles.launchBox}>
        <div className={styles.launchIcon}><IcoBolt /></div>
        <div className={styles.launchText}>
          <div className={styles.launchTitle}>{allOk ? 'Listo para activar' : 'Guardar como borrador'}</div>
          <div className={styles.launchSub}>
            {allOk
              ? 'El experimento cumple todos los requisitos. Puedes activarlo ahora o guardarlo como borrador.'
              : 'Completa los pasos pendientes para poder activar el experimento.'}
          </div>
        </div>
        <div className={styles.launchActions}>
          <button className={styles.btnCyan} onClick={handleActivate} disabled={saving}>
            {allOk ? 'Activar experimento' : 'Guardar borrador'}
          </button>
          {allOk && (
            <button className={styles.btnGhostSm} onClick={handleFinish} disabled={saving}>
              Solo guardar borrador
            </button>
          )}
        </div>
      </div>
    </>
  )
}
