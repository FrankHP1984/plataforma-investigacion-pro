import { useState, useEffect } from 'react'
import { useParams, Link } from 'react-router-dom'
import * as experimentsApi from '../../api/experiments'
import * as phasesApi      from '../../api/phases'
import * as groupsApi      from '../../api/groups'
import * as enrollmentsApi from '../../api/enrollments'
import * as questionsApi   from '../../api/questions'
import * as responsesApi   from '../../api/responses'
import * as statsApi       from '../../api/stats'
import * as factorialApi   from '../../api/factorialDesigns'
import styles from './ResponsesAnalytics.module.css'

const COLORS = ['#6C4DE6', '#00D4AA', '#60A5FA', '#F472B6']

/* ─── Media (+ mediana, DE, n): calculada en el backend, esto solo la pinta ─── */
function ComparisonStats({ qStats, groups, selectedGroupName }) {
  if (!qStats) return <p className={styles.empty}>Sin respuestas aún</p>

  const datos = (groups.length > 0 && !selectedGroupName)
    ? groups.map((g, i) => {
        const resumen = qStats.numericByGroup?.[g.name] || null
        return { label: g.name, color: g.color || COLORS[i % COLORS.length], resumen }
      })
    : [{
        label: selectedGroupName || 'Todos',
        color: COLORS[0],
        resumen: selectedGroupName ? (qStats.numericByGroup?.[selectedGroupName] || null) : qStats.overallNumeric,
      }]

  const maxMedia = Math.max(...datos.map(d => d.resumen?.mean || 0), 1)

  if (datos.every(d => !d.resumen || d.resumen.n === 0)) {
    return <p className={styles.empty}>Sin respuestas aún</p>
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14, padding: '4px 0' }}>
      {datos.map((d, i) => (
        <div key={i}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <div style={{ width: 8, height: 8, borderRadius: '50%', background: d.color, flexShrink: 0 }} />
              <span style={{ fontSize: 13, color: 'var(--muted)' }}>{d.label}</span>
            </div>
            <span style={{ fontSize: 13, fontWeight: 600, color: 'var(--fg)' }}>
              {d.resumen && d.resumen.mean !== null ? d.resumen.mean : '—'}
              {d.resumen?.stdDev != null && (
                <span style={{ fontWeight: 400, color: 'var(--muted)' }}> ± {d.resumen.stdDev}</span>
              )}
              <span style={{ fontWeight: 400, color: 'var(--muted)', fontSize: 11, marginLeft: 5 }}>
                ({d.resumen?.n || 0} resp.{d.resumen?.median != null ? ` · mediana ${d.resumen.median}` : ''}
                {d.resumen?.outlierCount > 0 ? ` · ${d.resumen.outlierCount} atípico(s)` : ''})
              </span>
            </span>
          </div>
          <div style={{ height: 6, background: 'rgba(255,255,255,0.07)', borderRadius: 4 }}>
            <div style={{ height: '100%', width: `${d.resumen?.mean != null ? Math.min((d.resumen.mean / maxMedia) * 100, 100) : 0}%`, background: d.color, borderRadius: 4, transition: 'width 0.4s ease' }} />
          </div>
        </div>
      ))}
    </div>
  )
}

/* ─── Frecuencias de opción múltiple/booleana: calculadas en el backend ─── */
function MultipleChoiceStats({ qStats, selectedGroupName }) {
  if (!qStats) return <p className={styles.empty}>Sin respuestas aún</p>

  const frecuencias = selectedGroupName
    ? (qStats.frequenciesByGroup?.[selectedGroupName] || {})
    : (qStats.overallFrequencies || {})

  const datos = Object.entries(frecuencias).map(([opcion, count]) => ({ opcion, count }))
  datos.sort((a, b) => b.count - a.count)
  const total = datos.reduce((s, d) => s + d.count, 0)

  if (datos.length === 0) return <p className={styles.empty}>Sin respuestas aún</p>

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: '4px 0' }}>
      {datos.map((d, i) => (
        <div key={i}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
            <span style={{ fontSize: 13, color: 'var(--muted)', flex: 1, marginRight: 12 }}>{d.opcion}</span>
            <span style={{ fontSize: 13, fontWeight: 600, color: 'var(--fg)', whiteSpace: 'nowrap' }}>
              {d.count}
              <span style={{ fontWeight: 400, color: 'var(--muted)', fontSize: 11, marginLeft: 5 }}>({Math.round((d.count / total) * 100)}%)</span>
            </span>
          </div>
          <div style={{ height: 6, background: 'rgba(255,255,255,0.07)', borderRadius: 4 }}>
            <div style={{ height: '100%', width: `${(d.count / total) * 100}%`, background: '#00D4AA', borderRadius: 4, transition: 'width 0.4s ease' }} />
          </div>
        </div>
      ))}
    </div>
  )
}

/* ─── Equivalencia de línea base: solo se pinta si el backend la marca como aplicable ─── */
function BaselineEquivalenceCard({ baseline }) {
  if (!baseline || !baseline.applicable) return null

  return (
    <div className={styles.chartCard}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Validez del diseño</div>
          <div className={styles.chartSub}>Equivalencia de línea base entre grupos</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 4 }}>
        {baseline.comparisons.map((c, i) => {
          const color = c.balanced ? '#00D4AA' : '#F5A623'
          const label = c.balanced ? 'Equilibrado' : 'Revisar'
          return (
            <div key={i} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 13 }}>
              <span style={{ color: 'var(--muted)' }}>
                {c.questionText} — {c.groupA} ({c.meanA}) vs {c.groupB} ({c.meanB})
              </span>
              <span style={{ fontWeight: 600, color, whiteSpace: 'nowrap', marginLeft: 12 }}>{label}</span>
            </div>
          )
        })}
      </div>
    </div>
  )
}

/* ─── Comparaciones (Bloque III): t-test/ANOVA/TOST, calculados en el backend según designType ─── */
function ComparisonsCard({ comparisons }) {
  if (!comparisons || !comparisons.applicable) return null

  const dfLabel = (c) => {
    if (c.comparisonType === 'ONE_WAY_ANOVA') return `(${c.df1}, ${c.df2})`
    return `(${c.df1})`
  }
  const statLabel = (c) => (c.comparisonType === 'ONE_WAY_ANOVA' ? 'F' : 't')

  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Comparaciones</div>
          <div className={styles.chartSub}>Contraste de hipótesis según el diseño del experimento</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 16, marginTop: 4 }}>
        {comparisons.comparisons.map((c, i) => (
          <div key={i} style={{ borderTop: i > 0 ? '1px solid rgba(255,255,255,0.08)' : 'none', paddingTop: i > 0 ? 14 : 0 }}>
            <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 4 }}>
              {c.questionText}{c.measurementKey ? ` · ${c.measurementKey}` : ''}
            </div>
            <div style={{ fontSize: 12, color: 'var(--muted)', marginBottom: 6 }}>
              {c.groupNames.map((g, gi) => `${g} (M=${c.means[gi]})`).join(' vs. ')}
            </div>
            <div style={{ fontFamily: 'monospace', fontSize: 13 }}>
              {statLabel(c)}{dfLabel(c)} = {c.testStatistic != null ? c.testStatistic : 'n/d'}, p {c.pValue < 0.001 ? '< .001' : `= ${c.pValue}`}
              {c.effectSize != null && (
                <>, {c.effectSizeType === 'COHEN_D' ? 'd' : 'η²p'} = {c.effectSize}
                  {c.effectSizeCiLower != null ? ` [${c.effectSizeCiLower}, ${c.effectSizeCiUpper}]` : ''}
                </>
              )}
            </div>
            {c.tost && (
              <div style={{ fontSize: 12, color: c.tost.equivalent ? '#00D4AA' : 'var(--muted)', marginTop: 4 }}>
                TOST (límite d={c.tost.bound}): {c.tost.equivalent ? 'equivalencia confirmada' : 'sin evidencia de equivalencia'} (p={Math.max(c.tost.pLower, c.tost.pUpper)})
              </div>
            )}
            {c.outlierWarning && (
              <div style={{ fontSize: 12, color: '#F5A623', marginTop: 4 }}>⚠ {c.outlierWarning}</div>
            )}
          </div>
        ))}
      </div>
    </div>
  )
}

function MixedAnalysisCard({ analysis }) {
  if (!analysis?.applicable) return null
  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Interacción del diseño mixto</div>
          <div className={styles.chartSub}>Descriptivos grupo × condición × momento. La diferencia de diferencias no incluye todavía inferencia.</div>
        </div>
      </div>
      <div style={{ display: 'grid', gap: 10, marginTop: 12 }}>
        {analysis.interactions.map((item, index) => (
          <div key={index} style={{ padding: 12, border: '1px solid var(--border)', borderRadius: 8 }}>
            <div style={{ fontWeight: 600 }}>{item.questionText} · {item.measurementKey}</div>
            <div style={{ color: 'var(--muted)', marginTop: 4, fontSize: 13 }}>
              {item.groupNames.join(' vs. ')} · {item.conditionCodes.join(' vs. ')} · diferencia de diferencias = {item.differenceInDifferences}
            </div>
          </div>
        ))}
        {analysis.interactions.length === 0 && <div className={styles.chartSub}>Aún no hay una matriz 2 × 2 completa para calcular el contraste de interacción.</div>}
      </div>
    </div>
  )
}

function FactorialAnalysisCard({ analysis }) {
  if (!analysis?.applicable) return null
  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Efectos factoriales descriptivos</div>
          <div className={styles.chartSub}>Medias marginales con el mismo peso para cada celda e interacciones entre pares de factores.</div>
        </div>
      </div>
      <div style={{ display: 'grid', gap: 10, marginTop: 12 }}>
        {analysis.mainEffects.map((item, index) => (
          <div key={index} style={{ padding: 12, border: '1px solid var(--border)', borderRadius: 8 }}>
            <div style={{ fontWeight: 600 }}>{item.questionText} · {item.measurementKey}</div>
            <div style={{ color: 'var(--muted)', marginTop: 4, fontSize: 13 }}>
              {item.factorName}: {Object.entries(item.levelMeans).map(([code, mean]) => `${code}=${mean}`).join(' · ')} · diferencia máxima: {item.maximumMeanDifference}
            </div>
          </div>
        ))}
        {analysis.interactions.map((item, index) => (
          <div key={`interaction-${index}`} style={{ padding: 12, border: '1px solid var(--border)', borderRadius: 8 }}>
            <div style={{ fontWeight: 600 }}>{item.questionText} · {item.measurementKey}</div>
            <div style={{ color: 'var(--muted)', marginTop: 4, fontSize: 13 }}>
              Interacción {item.factorAName} × {item.factorBName}: no aditividad máxima {item.maximumDifferenceInDifferences}
              {' · '}{Object.entries(item.marginalCellMeans).map(([cell, mean]) => `${cell}=${mean}`).join(' · ')}
            </div>
          </div>
        ))}
        {analysis.mainEffects.length === 0 && <div className={styles.chartSub}>Aún no hay respuestas para el mismo resultado en todas las celdas.</div>}
      </div>
      <div className={styles.chartSub} style={{ marginTop: 12 }}>{analysis.note}</div>
    </div>
  )
}

/* ─── Red de correlaciones (Fase 10, "network psychometrics" simplificado) ───
   Reutiliza /stats/relationships (Fase 5): mismo r/p ya calculados en el backend, aquí solo se
   visualizan como grafo los pares con |r| por encima de un umbral. No es un modelo de red
   psicométrico completo (glasso/EBICglasso ni correlaciones parciales): es una vista de la misma
   matriz de correlaciones ya calculada. */
function NetworkCard({ relationships }) {
  if (!relationships || !relationships.applicable) return null

  const threshold = 0.3
  const edges = relationships.relationships.filter(r => Math.abs(r.r) >= threshold)
  if (edges.length === 0) return null

  const nodeNames = []
  for (const e of relationships.relationships) {
    if (!nodeNames.includes(e.variableAText)) nodeNames.push(e.variableAText)
    if (!nodeNames.includes(e.variableBText)) nodeNames.push(e.variableBText)
  }

  const size = 320
  const center = size / 2
  const radius = size / 2 - 60
  const positions = {}
  nodeNames.forEach((name, i) => {
    const angle = (2 * Math.PI * i) / nodeNames.length - Math.PI / 2
    positions[name] = { x: center + radius * Math.cos(angle), y: center + radius * Math.sin(angle) }
  })

  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Red de correlaciones</div>
          <div className={styles.chartSub}>Pares con |r| ≥ {threshold} · verde = correlación positiva, rojo = negativa</div>
        </div>
      </div>
      <svg viewBox={`0 0 ${size} ${size}`} style={{ width: '100%', maxWidth: 420, display: 'block', margin: '8px auto' }}>
        {edges.map((e, i) => {
          const a = positions[e.variableAText]
          const b = positions[e.variableBText]
          const positive = e.r >= 0
          return (
            <line key={i} x1={a.x} y1={a.y} x2={b.x} y2={b.y}
              stroke={positive ? '#00D4AA' : '#F0605A'}
              strokeWidth={Math.max(Math.abs(e.r) * 4, 1)}
              opacity={0.7} />
          )
        })}
        {nodeNames.map((name, i) => {
          const p = positions[name]
          return (
            <g key={i}>
              <circle cx={p.x} cy={p.y} r={8} fill="#6C4DE6" />
              <text x={p.x} y={p.y - 14} textAnchor="middle" fontSize="10" fill="var(--muted)">
                {name.length > 18 ? name.slice(0, 18) + '…' : name}
              </text>
            </g>
          )
        })}
      </svg>
    </div>
  )
}

/* ─── Relaciones (Fase 5): correlación de Pearson + regresión bivariada entre pares numéricos ─── */
function RelationshipsCard({ relationships }) {
  if (!relationships || !relationships.applicable) return null

  const fuerza = (r) => {
    const abs = Math.abs(r)
    if (abs >= 0.5) return { label: 'Fuerte', color: '#00D4AA' }
    if (abs >= 0.3) return { label: 'Moderada', color: '#F5A623' }
    return { label: 'Débil', color: 'var(--muted)' }
  }

  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Relaciones entre variables</div>
          <div className={styles.chartSub}>Correlación de Pearson y regresión lineal simple entre cada par numérico/escala</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14, marginTop: 4 }}>
        {relationships.relationships.map((rel, i) => {
          const est = fuerza(rel.r)
          return (
            <div key={i} style={{ borderTop: i > 0 ? '1px solid rgba(255,255,255,0.08)' : 'none', paddingTop: i > 0 ? 14 : 0 }}>
              <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 4 }}>{rel.variableAText} ↔ {rel.variableBText}</div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 10, fontFamily: 'monospace', fontSize: 13 }}>
                <span style={{ fontWeight: 700, color: est.color }}>r = {rel.r}</span>
                <span style={{ color: 'var(--muted)', fontWeight: 400, fontSize: 11 }}>({est.label} · n={rel.n})</span>
                {rel.pValue != null && (
                  <span style={{ color: 'var(--muted)' }}>p {rel.pValue < 0.001 ? '< .001' : `= ${rel.pValue}`}</span>
                )}
              </div>
              {rel.slope != null && (
                <div style={{ fontSize: 12, color: 'var(--muted)', marginTop: 4 }}>
                  Regresión: {rel.variableBText} ≈ {rel.intercept} + {rel.slope} × {rel.variableAText} (R² = {rel.rSquared})
                </div>
              )}
            </div>
          )
        })}
      </div>
    </div>
  )
}

/* ─── Fiabilidad (Fase 4): alfa de Cronbach por cada escala definida en la pestaña "Escalas" ─── */
function ReliabilityCard({ reliability }) {
  if (!reliability || !reliability.applicable) return null

  const nivel = (alpha) => {
    if (alpha == null) return { label: 'Sin datos suficientes', color: 'var(--muted)' }
    if (alpha >= 0.8) return { label: 'Buena', color: '#00D4AA' }
    if (alpha >= 0.7) return { label: 'Aceptable', color: '#F5A623' }
    return { label: 'Baja', color: '#F0605A' }
  }

  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Fiabilidad</div>
          <div className={styles.chartSub}>Alfa de Cronbach y correlación ítem-total por escala definida</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 18, marginTop: 4 }}>
        {reliability.scales.map((s, i) => {
          const est = nivel(s.cronbachAlpha)
          return (
            <div key={s.scaleId} style={{ borderTop: i > 0 ? '1px solid rgba(255,255,255,0.08)' : 'none', paddingTop: i > 0 ? 14 : 0 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                <div style={{ fontSize: 13, fontWeight: 600 }}>{s.scaleName}</div>
                <div style={{ fontSize: 13, fontWeight: 700, color: est.color }}>
                  {s.cronbachAlpha != null ? `α = ${s.cronbachAlpha}` : 'α no disponible'}
                  <span style={{ fontWeight: 400, color: 'var(--muted)', fontSize: 11, marginLeft: 6 }}>
                    ({est.label} · n={s.n})
                  </span>
                </div>
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                {s.items.map(item => (
                  <div key={item.questionId} style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, color: 'var(--muted)' }}>
                    <span>{item.questionText}{item.reversed ? ' (invertida)' : ''}</span>
                    <span>{item.itemTotalCorrelation != null ? `r = ${item.itemTotalCorrelation}` : '—'}</span>
                  </div>
                ))}
              </div>
              {s.compositeScore?.n > 0 && (
                <div style={{ fontSize: 12, color: 'var(--muted)', marginTop: 6 }}>
                  Puntuación compuesta: M = {s.compositeScore.mean}
                  {s.compositeScore.stdDev != null ? ` (±${s.compositeScore.stdDev})` : ''}
                </div>
              )}
            </div>
          )
        })}
      </div>
    </div>
  )
}

/* ─── Potencia (Fase 8): tamaño recomendado (aprox. de Cohen) vs. actual, por comparación ─── */
function PowerCard({ power }) {
  if (!power || !power.applicable) return null

  return (
    <div className={styles.chartCard}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Potencia estadística</div>
          <div className={styles.chartSub}>Tamaño de muestra recomendado (α=.05, potencia=.80) vs. actual</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 4 }}>
        {power.items.map((item, i) => (
          <div key={i} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 13 }}>
            <span style={{ color: 'var(--muted)' }}>{item.questionText}</span>
            <span style={{ fontWeight: 600, color: item.underpowered ? '#F0605A' : '#00D4AA', whiteSpace: 'nowrap', marginLeft: 12 }}>
              {item.underpowered ? 'Subpotenciado' : 'Suficiente'}
              <span style={{ fontWeight: 400, color: 'var(--muted)', fontSize: 11, marginLeft: 5 }}>
                (n={item.currentN} · recomendado ≈ {Math.ceil(item.recommendedN)})
              </span>
            </span>
          </div>
        ))}
      </div>
    </div>
  )
}

/* ─── Longitudinal (Fase 7): serie por oleada + tendencia, solo para designType LONGITUDINAL ─── */
function LongitudinalCard({ longitudinal }) {
  if (!longitudinal || !longitudinal.applicable) return null

  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Evolución longitudinal</div>
          <div className={styles.chartSub}>Media por oleada y tendencia a lo largo del tiempo</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 18, marginTop: 4 }}>
        {longitudinal.questions.map(q => {
          const maxMedia = Math.max(...q.timepoints.map(t => t.summary?.mean ?? 0), 1)
          return (
            <div key={q.questionId}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
                <div style={{ fontSize: 13, fontWeight: 600 }}>{q.questionText}</div>
                {q.trendSlope != null && (
                  <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                    Tendencia: {q.trendSlope > 0 ? '↑' : q.trendSlope < 0 ? '↓' : '→'} {q.trendSlope} / fase
                    {q.trendPValue != null ? ` (p ${q.trendPValue < 0.001 ? '< .001' : `= ${q.trendPValue}`})` : ''}
                  </div>
                )}
              </div>
              <div style={{ display: 'flex', gap: 10, alignItems: 'flex-end', height: 90 }}>
                {q.timepoints.map(t => (
                  <div key={t.phaseId} style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 6 }}>
                    <div style={{ fontSize: 12, fontWeight: 600 }}>{t.summary?.mean ?? '—'}</div>
                    <div style={{
                      width: '100%',
                      height: `${t.summary?.mean != null ? Math.max((t.summary.mean / maxMedia) * 60, 4) : 4}px`,
                      background: '#6C4DE6',
                      borderRadius: 4,
                    }} />
                    <div style={{ fontSize: 11, color: 'var(--muted)', textAlign: 'center' }}>{t.phaseName}</div>
                  </div>
                ))}
              </div>
            </div>
          )
        })}
      </div>
    </div>
  )
}

/* ─── Cualitativo (Fase 6): frecuencia de palabras calculada en el backend, no en el cliente ─── */
function QualitativeCard({ qualitative }) {
  if (!qualitative || !qualitative.applicable) return null

  return (
    <div className={`${styles.chartCard} ${styles.full}`}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Palabras más frecuentes</div>
          <div className={styles.chartSub}>Frecuencia de palabras (sin artículos ni preposiciones) por pregunta de texto libre</div>
        </div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 16, marginTop: 4 }}>
        {qualitative.questions.map(q => (
          <div key={q.questionId}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
              <div style={{ fontSize: 13, fontWeight: 600 }}>{q.questionText}</div>
              <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                {q.responseCount} respuestas{q.avgWordCount != null ? ` · ${q.avgWordCount} palabras clave/resp.` : ''}
              </div>
            </div>
            {q.topWords.length === 0 ? (
              <p className={styles.empty}>Sin respuestas aún</p>
            ) : (
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
                {q.topWords.map((w, i) => (
                  <span key={i} style={{
                    fontSize: 11 + Math.min(w.count, 6),
                    padding: '4px 10px',
                    borderRadius: 20,
                    background: 'rgba(108,77,230,0.12)',
                    color: 'var(--fg)',
                  }}>
                    {w.word} <span style={{ color: 'var(--muted)', fontSize: 11 }}>({w.count})</span>
                  </span>
                ))}
              </div>
            )}
          </div>
        ))}
      </div>
    </div>
  )
}

/* ─── Calidad de dato: explota attentionCheck/expectedAnswer, antes sin usar ─── */
function AttentionCheckSummary({ attentionChecks }) {
  if (!attentionChecks || attentionChecks.totalAttentionCheckQuestions === 0) return null

  const nivel = attentionChecks.overallPassRate >= 90 ? 'ok' : attentionChecks.overallPassRate >= 70 ? 'warn' : 'bad'
  const color = nivel === 'ok' ? '#00D4AA' : nivel === 'warn' ? '#F5A623' : '#F0605A'

  return (
    <div className={styles.chartCard}>
      <div className={styles.chartHeader}>
        <div>
          <div className={styles.chartTitle}>Calidad de atención</div>
          <div className={styles.chartSub}>{attentionChecks.totalAttentionCheckQuestions} pregunta(s) de control · {attentionChecks.totalResponses} respuestas evaluadas</div>
        </div>
        <div style={{ fontSize: 22, fontWeight: 700, color }}>{attentionChecks.overallPassRate}%</div>
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 8 }}>
        {attentionChecks.byQuestion.map(q => (
          <div key={q.questionId} style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
            <span style={{ color: 'var(--muted)' }}>{q.questionText}</span>
            <span style={{ fontWeight: 600 }}>{q.correct}/{q.responses} ({q.passRate}%)</span>
          </div>
        ))}
      </div>
    </div>
  )
}

/* ══════════════════════════════════════════════════════════════
   COMPONENTE PRINCIPAL
══════════════════════════════════════════════════════════════ */
export default function ResponsesAnalytics() {
  const { id } = useParams()

  const [loading,     setLoading]     = useState(true)
  const [error,       setError]       = useState('')
  const [experiment,  setExperiment]  = useState(null)
  const [phases,      setPhases]      = useState([])
  const [groups,      setGroups]      = useState([])
  const [enrollments, setEnrollments] = useState([])
  const [responses,   setResponses]   = useState([])
  const [questionMap, setQuestionMap] = useState({})
  const [overview,    setOverview]    = useState(null)
  const [comparisons, setComparisons] = useState(null)
  const [mixedAnalysis, setMixedAnalysis] = useState(null)
  const [factorialAnalysis, setFactorialAnalysis] = useState(null)
  const [factorialDesign, setFactorialDesign] = useState(null)
  const [reliability, setReliability] = useState(null)
  const [relationships, setRelationships] = useState(null)
  const [qualitative, setQualitative] = useState(null)
  const [longitudinal, setLongitudinal] = useState(null)
  const [power, setPower] = useState(null)
  const [filterPhase, setFilterPhase] = useState('all')
  const [filterGroup, setFilterGroup] = useState('all')
  const [exportMsg,   setExportMsg]   = useState('')

  useEffect(() => {
    async function cargarDatos() {
      try {
        const exp        = await experimentsApi.getExperiment(id)
        const phasesData = await phasesApi.getPhases(id)
        const groupsData = await groupsApi.getGroups(id)
        const enrollData = await enrollmentsApi.getEnrollments(id)
        const respData   = await responsesApi.getExperimentResponses(id)
        const overviewData = await statsApi.getExperimentOverviewStats(id)
        const comparisonsData = await statsApi.getExperimentComparisons(id)
        const mixedData = exp.designType === 'MIXED_SUBJECTS' ? await statsApi.getMixedAnalysis(id) : null
        const factorialData = exp.designType === 'FACTORIAL' ? await factorialApi.getFactorialAnalysis(id) : null
        const factorialConfig = exp.designType === 'FACTORIAL' ? await factorialApi.getFactorialDesign(id) : null
        const reliabilityData = await statsApi.getExperimentReliability(id)
        const relationshipsData = await statsApi.getExperimentRelationships(id)
        const qualitativeData = await statsApi.getExperimentQualitative(id)
        const longitudinalData = await statsApi.getExperimentLongitudinal(id)
        const powerData = await statsApi.getExperimentPower(id)

        setExperiment(exp)
        setPhases(phasesData)
        setGroups(groupsData)
        setOverview(overviewData)
        setComparisons(comparisonsData)
        setMixedAnalysis(mixedData)
        setFactorialAnalysis(factorialData)
        setFactorialDesign(factorialConfig)
        setReliability(reliabilityData)
        setRelationships(relationshipsData)
        setQualitative(qualitativeData)
        setLongitudinal(longitudinalData)
        setPower(powerData)

        const listaEnrollments = []
        if (enrollData && enrollData.content) {
          for (const e of enrollData.content) {
            listaEnrollments.push({ ...e, group_id: e.groupId })
          }
        }
        setEnrollments(listaEnrollments)

        const listaRespuestas = []
        for (const r of respData) {
          let valor = null
          if (r.numericValue !== null && r.numericValue !== undefined) {
            valor = r.numericValue
          } else if (r.textValue !== null && r.textValue !== undefined) {
            valor = r.textValue
          } else if (r.booleanValue !== null && r.booleanValue !== undefined) {
            valor = r.booleanValue
          }
          listaRespuestas.push({
            ...r,
            enrollment_id: r.enrollmentId,
            question_id:   r.questionId,
            study_event_id: r.studyEventId,
            condition_code: r.conditionCode,
            condition_name: r.conditionName,
            value:         valor,
          })
        }
        setResponses(listaRespuestas)

        const mapaPreguntas = {}
        for (const fase of phasesData) {
          const preguntas = await questionsApi.getQuestions(fase.id)
          for (const q of preguntas) {
            mapaPreguntas[q.id] = { ...q, phase_id: fase.id, phase_name: fase.name }
          }
        }
        setQuestionMap(mapaPreguntas)

      } catch (err) {
        console.error('Error cargando analytics:', err)
        setError('No se pudo cargar el análisis')
      } finally {
        setLoading(false)
      }
    }
    cargarDatos()
  }, [id])

  async function exportarInforme() {
    try {
      const report = await statsApi.getExperimentReport(id)
      const partes = [`Informe estadístico — ${report.experimentTitle}`, `Generado: ${report.generatedAt}`, '']
      for (const seccion of report.sections) {
        partes.push(seccion.title.toUpperCase())
        for (const linea of seccion.lines) partes.push(`- ${linea}`)
        partes.push('')
      }
      const texto = partes.join('\n')
      const blob   = new Blob([texto], { type: 'text/plain;charset=utf-8' })
      const url    = URL.createObjectURL(blob)
      const enlace = document.createElement('a')
      enlace.href     = url
      enlace.download = `informe-${id}.txt`
      enlace.click()
      URL.revokeObjectURL(url)
      setExportMsg('Informe exportado correctamente')
      setTimeout(() => setExportMsg(''), 2500)
    } catch (err) {
      console.error('Error exportando informe:', err)
      setExportMsg('No se pudo exportar el informe')
      setTimeout(() => setExportMsg(''), 2500)
    }
  }

  function exportarCSV() {
    const mixed = experiment?.designType === 'MIXED_SUBJECTS'
    const factorial = experiment?.designType === 'FACTORIAL'
    const filas = [[
      'Participante', 'Grupo', 'Pregunta', 'Fase',
      ...(mixed ? ['Evento', 'Condicion', 'Codigo condicion'] : []),
      ...(factorial ? (factorialDesign?.factors || []).flatMap(factor => [factor.name, `Codigo ${factor.name}`]) : []),
      'Tipo', 'Respuesta',
    ]]

    if (mixed) {
      const enrollmentById = Object.fromEntries(enrollments.map(e => [e.id, e]))
      for (const r of responses) {
        const e = enrollmentById[r.enrollment_id] || {}
        const grupo = groupMap[e.group_id] || {}
        const q = questionMap[r.question_id] || {}
        filas.push([
          `Participante #${e.participantId ?? r.enrollment_id}`,
          grupo.name || '', q.text || `Pregunta #${r.question_id}`, q.phase_name || '',
          r.study_event_id || '', r.condition_name || '', r.condition_code || '',
          q.type || '', r.value,
        ])
      }
    } else {

      const respuestasIndex = {}
      const factorialCellByGroup = Object.fromEntries((factorialDesign?.cells || []).map(cell => [cell.groupId, cell]))
      for (const r of responses) {
        respuestasIndex[`${r.enrollment_id}_${r.question_id}`] = r
      }

      for (const e of enrollments) {
        const grupo  = groupMap[e.group_id] || {}
        const nombre = `Participante #${e.participantId}`
        for (const q of Object.values(questionMap)) {
          const r = respuestasIndex[`${e.id}_${q.id}`]
          if (r) {
            const cell = factorialCellByGroup[e.group_id]
            const levelsByFactor = Object.fromEntries((cell?.levels || []).map(level => [level.factorId, level]))
            filas.push([
              nombre, grupo.name || '', q.text, q.phase_name || '',
              ...(factorial ? (factorialDesign?.factors || []).flatMap(factor => {
                const level = levelsByFactor[factor.id]
                return [level?.levelName || '', level?.levelCode || '']
              }) : []),
              q.type || '', r.value,
            ])
          }
        }
      }
    }

    const csv    = filas.map(fila => fila.map(c => `"${String(c).replace(/"/g, '""')}"`).join(',')).join('\n')
    const blob   = new Blob(['﻿' + csv], { type: 'text/csv;charset=utf-8' })
    const url    = URL.createObjectURL(blob)
    const enlace = document.createElement('a')
    enlace.href     = url
    enlace.download = `respuestas-${id}.csv`
    enlace.click()
    URL.revokeObjectURL(url)
    setExportMsg('CSV exportado correctamente')
    setTimeout(() => setExportMsg(''), 2500)
  }

  if (loading) return <div className={styles.loading}>Cargando análisis…</div>
  if (error)   return <div className={styles.loading}>{error}</div>

  const enrollmentMap = {}
  for (const e of enrollments) {
    enrollmentMap[e.id] = e
  }

  const groupMap = {}
  for (const g of groups) {
    groupMap[g.id] = g
  }
  const selectedGroupName = filterGroup !== 'all' ? (groupMap[filterGroup]?.name || null) : null

  const filteredResponses = []
  for (const r of responses) {
    const inscripcion = enrollmentMap[r.enrollment_id]
    if (!inscripcion) continue
    if (filterGroup !== 'all' && String(inscripcion.group_id) !== filterGroup) continue
    if (filterPhase !== 'all') {
      const pregunta = questionMap[r.question_id]
      if (!pregunta || String(pregunta.phase_id) !== filterPhase) continue
    }
    filteredResponses.push(r)
  }

  let participantesActivos = 0
  for (const e of enrollments) {
    if (e.status === 'ACTIVE' || e.status === 'COMPLETED') participantesActivos++
  }

  const totalQuestions = Object.values(questionMap).length
  const totalRespuestas = responses.length
  const totalEsperado   = enrollments.length * totalQuestions

  let tasaCompletado = 0
  if (totalEsperado > 0) {
    tasaCompletado = Math.round((totalRespuestas / totalEsperado) * 100)
  }

  // Los stats "de verdad" (media, DE, mediana, frecuencias) vienen del backend (overview),
  // ya no se recalculan aquí. questionMap se sigue usando para lo que aún es solo de UI:
  // texto libre y la tabla de estado por participante.
  const overviewByQuestionId = {}
  for (const q of overview?.questions || []) {
    overviewByQuestionId[q.questionId] = q
  }

  const scaleQs    = []
  const multipleQs = []
  const textQs     = []

  for (const q of Object.values(questionMap)) {
    if (filterPhase !== 'all' && String(q.phase_id) !== filterPhase) continue
    if (q.type === 'SCALE' || q.type === 'NUMBER') {
      scaleQs.push(q)
    } else if (q.type === 'MULTIPLE_CHOICE') {
      multipleQs.push(q)
    } else if (q.type === 'TEXT') {
      textQs.push(q)
    }
  }

  const idsTextQs = new Set()
  for (const q of textQs) {
    idsTextQs.add(q.id)
  }

  const textResponses = []
  for (const r of filteredResponses) {
    if (!idsTextQs.has(r.question_id) || !r.value) continue
    const inscripcion = enrollmentMap[r.enrollment_id] || {}
    const grupo       = groupMap[inscripcion.group_id] || {}
    textResponses.push({
      ...r,
      participantName: `Participante #${inscripcion.participantId || r.enrollment_id}`,
      groupName: grupo.name || '—',
    })
  }

  return (
    <div className={styles.page}>

      <div className={styles.topbar}>
        <nav className={styles.breadcrumb}>
          <Link to="/dashboard" className={styles.breadcrumbLink}>Dashboard</Link>
          <span className={styles.breadcrumbSep}>/</span>
          <Link to={`/experiments/${id}`} className={styles.breadcrumbLink}>
            {experiment?.title || 'Experimento'}
          </Link>
          <span className={styles.breadcrumbSep}>/</span>
          <span className={styles.breadcrumbCurrent}>Análisis de respuestas</span>
        </nav>
        <button className={styles.btnCyan} onClick={exportarInforme} style={{ marginRight: 10 }}>Exportar informe (APA)</button>
        <button className={styles.btnCyan} onClick={exportarCSV}>Exportar CSV</button>
      </div>

      {exportMsg && (
        <div className={styles.toast}>
          <span className={styles.toastDot} />{exportMsg}
        </div>
      )}

      <div className={styles.content}>

        <div className={styles.filterBar}>
          <span className={styles.filterLabel}>Filtrar por:</span>
          <select className={styles.filterSelect} value={filterPhase} onChange={e => setFilterPhase(e.target.value)}>
            <option value="all">Todas las fases</option>
            {phases.map(ph => <option key={ph.id} value={ph.id}>{ph.name}</option>)}
          </select>
          <select className={styles.filterSelect} value={filterGroup} onChange={e => setFilterGroup(e.target.value)}>
            <option value="all">Todos los grupos</option>
            {groups.map(g => <option key={g.id} value={g.id}>{g.name}</option>)}
          </select>
        </div>

        <div className={styles.statGrid}>
          <div className={styles.statCard}>
            <div className={styles.statVal}>{participantesActivos}</div>
            <div className={styles.statLabel}>Participantes activos</div>
            <div className={styles.statDelta}>{enrollments.length} inscritos en total</div>
          </div>
          <div className={styles.statCard}>
            <div className={`${styles.statVal} ${styles.valCyan}`}>{totalRespuestas}</div>
            <div className={styles.statLabel}>Respuestas totales</div>
            <div className={styles.statDelta}>{filteredResponses.length} en el filtro actual</div>
          </div>
          <div className={styles.statCard}>
            <div className={`${styles.statVal} ${styles.valViolet}`}>{tasaCompletado}%</div>
            <div className={styles.statLabel}>Tasa de completación</div>
            <div className={styles.statDelta}>{totalQuestions} preguntas · {enrollments.length} participantes</div>
          </div>
          <div className={styles.statCard}>
            <div className={`${styles.statVal} ${styles.valWarn}`}>{Math.max(0, totalEsperado - totalRespuestas)}</div>
            <div className={styles.statLabel}>Respuestas pendientes</div>
            <div className={styles.statDelta}>Estimado según fases activas</div>
          </div>
        </div>

        {totalQuestions === 0 ? (
          <div className={styles.emptyState}>
            <div className={styles.emptyTitle}>Sin preguntas configuradas</div>
            <div className={styles.emptyDesc}>Define preguntas en las fases del experimento para ver el análisis aquí.</div>
            <Link to={`/experiments/${id}`} className={styles.emptyLink}>Ir al experimento →</Link>
          </div>
        ) : (
          <div className={styles.analysisGrid}>

            <ComparisonsCard comparisons={comparisons} />
            <MixedAnalysisCard analysis={mixedAnalysis} />
            <FactorialAnalysisCard analysis={factorialAnalysis} />
            <LongitudinalCard longitudinal={longitudinal} />
            <PowerCard power={power} />
            <RelationshipsCard relationships={relationships} />
            <NetworkCard relationships={relationships} />
            <ReliabilityCard reliability={reliability} />
            <BaselineEquivalenceCard baseline={overview?.baselineEquivalence} />
            <AttentionCheckSummary attentionChecks={overview?.attentionChecks} />

            {scaleQs.map(q => (
              <div key={q.id} className={styles.chartCard}>
                <div className={styles.chartHeader}>
                  <div>
                    <div className={styles.chartTitle}>{q.text}</div>
                    <div className={styles.chartSub}>
                      {q.type === 'SCALE' ? 'Escala 1-10' : 'Numérica'} · Media (± DE) por grupo · {q.phase_name}
                      {overviewByQuestionId[q.id]?.missingCount > 0
                        ? ` · ${overviewByQuestionId[q.id].missingCount} sin responder (${overviewByQuestionId[q.id].missingRate}%)`
                        : ''}
                    </div>
                  </div>
                </div>
                <ComparisonStats qStats={overviewByQuestionId[q.id]} groups={groups} selectedGroupName={selectedGroupName} />
              </div>
            ))}

            {multipleQs.map(q => (
              <div key={q.id} className={styles.chartCard}>
                <div className={styles.chartHeader}>
                  <div>
                    <div className={styles.chartTitle}>{q.text}</div>
                    <div className={styles.chartSub}>Opción múltiple · {q.phase_name} · n={filteredResponses.filter(r => r.question_id === q.id).length}</div>
                  </div>
                </div>
                <MultipleChoiceStats qStats={overviewByQuestionId[q.id]} selectedGroupName={selectedGroupName} />
              </div>
            ))}

            <QualitativeCard qualitative={qualitative} />

            {textQs.length > 0 && (
              <div className={styles.chartCard}>
                <div className={styles.chartHeader}>
                  <div>
                    <div className={styles.chartTitle}>Comentarios cualitativos</div>
                    <div className={styles.chartSub}>Texto libre · {textResponses.length} respuestas</div>
                  </div>
                </div>
                {textResponses.length === 0 ? (
                  <p className={styles.empty}>Sin respuestas de texto aún</p>
                ) : (
                  <div className={styles.textResponseList}>
                    {textResponses.slice(0, 10).map((r, i) => (
                      <div key={r.id || i} className={styles.textResponseItem}>
                        <div className={styles.textRespMeta}>
                          <span className={styles.textRespName}>{r.participantName}</span>
                          <span className={styles.textRespGroup}>{r.groupName}</span>
                        </div>
                        <div className={styles.textRespBody}>{'"'}{r.value}{'"'}</div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            <div className={`${styles.chartCard} ${styles.full}`}>
              <div className={styles.chartHeader}>
                <div>
                  <div className={styles.chartTitle}>Estado de participantes</div>
                  <div className={styles.chartSub}>Progreso individual por estado de inscripción</div>
                </div>
              </div>
              {enrollments.length === 0 ? (
                <p className={styles.empty}>Sin participantes inscritos aún</p>
              ) : (
                <table className={styles.partTable}>
                  <thead>
                    <tr>
                      <th>Participante</th>
                      <th>Grupo</th>
                      <th>Respuestas</th>
                      <th>Estado</th>
                    </tr>
                  </thead>
                  <tbody>
                    {enrollments.map(e => {
                      const grupo = groupMap[e.group_id] || {}
                      let respondidasTotal = 0
                      for (const r of responses) {
                        if (r.enrollment_id === e.id) respondidasTotal++
                      }
                      return (
                        <tr key={e.id}>
                          <td>Participante #{e.participantId}</td>
                          <td>
                            {grupo.name && (
                              <>
                                <span className={styles.groupDot} style={{ background: grupo.color || '#A78BF9' }} />
                                {grupo.name}
                              </>
                            )}
                            {!grupo.name && '—'}
                          </td>
                          <td>{respondidasTotal} / {totalQuestions}</td>
                          <td>
                            <span className={
                              e.status === 'COMPLETED' ? styles.spComplete :
                              e.status === 'ACTIVE'    ? styles.spActive :
                              styles.spPending}>
                              {e.status === 'COMPLETED' ? 'Completado' :
                               e.status === 'ACTIVE'    ? 'Activo' : 'Inactivo'}
                            </span>
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              )}
            </div>

          </div>
        )}
      </div>
    </div>
  )
}
