import { useState, useEffect } from 'react'
import { useParams } from 'react-router-dom'
import styles from '../ExperimentDetail.module.css'
import { IcoPlus, IcoTrash, IcoDoc } from '../icons'
import * as questionsApi from '../../../../api/questions'
import * as scalesApi from '../../../../api/scales'

// Fase 4 (escalas y fiabilidad): agrupar preguntas tipo SCALE de este experimento en una escala
// psicométrica (p.ej. una subescala de un cuestionario validado) para poder ver su alfa de
// Cronbach en la pestaña de Análisis. Como el resto de la "estructura" del experimento (grupos,
// fases, preguntas), solo puede definirse mientras el experimento está en borrador — el backend
// lo exige y aquí solo se refleja esa misma regla en la UI.
export default function ScalesTab({ detail }) {
  const { id } = useParams()
  const { exp, phases } = detail

  const [scales, setScales] = useState([])
  const [scaleQuestions, setScaleQuestions] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [formOpen, setFormOpen] = useState(false)
  const [formName, setFormName] = useState('')
  const [formSelection, setFormSelection] = useState({})
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')

  const isDraft = exp?.status === 'DRAFT'

  async function cargarTodo() {
    setLoading(true)
    setError('')
    try {
      const scalesData = await scalesApi.getScales(id)
      setScales(scalesData)

      const preguntasEscala = []
      for (const phase of phases) {
        const preguntas = await questionsApi.getQuestions(phase.id)
        for (const q of preguntas) {
          if (q.type === 'SCALE') {
            preguntasEscala.push({ ...q, phaseName: phase.name })
          }
        }
      }
      setScaleQuestions(preguntasEscala)
    } catch (err) {
      console.error('Error cargando escalas:', err)
      setError('No se pudieron cargar las escalas')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (phases.length > 0) cargarTodo()
    else setLoading(false)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phases.length, id])

  function toggleSeleccion(questionId) {
    setFormSelection(prev => ({
      ...prev,
      [questionId]: prev[questionId] ? { ...prev[questionId], checked: !prev[questionId].checked } : { checked: true, reversed: false },
    }))
  }

  function toggleInvertido(questionId) {
    setFormSelection(prev => ({
      ...prev,
      [questionId]: { ...(prev[questionId] || { checked: true }), reversed: !prev[questionId]?.reversed },
    }))
  }

  async function crearEscala(e) {
    e.preventDefault()
    const items = Object.entries(formSelection)
      .filter(([, v]) => v.checked)
      .map(([questionId, v]) => ({ questionId: Number(questionId), reversed: !!v.reversed }))

    if (!formName.trim()) { setFormError('El nombre de la escala es obligatorio'); return }
    if (items.length < 2) { setFormError('Selecciona al menos 2 preguntas para formar una escala'); return }

    setSaving(true)
    setFormError('')
    try {
      await scalesApi.createScale(id, { name: formName.trim(), items })
      setFormOpen(false)
      setFormName('')
      setFormSelection({})
      await cargarTodo()
    } catch (err) {
      setFormError(err?.response?.data?.message || 'No se pudo crear la escala')
    } finally {
      setSaving(false)
    }
  }

  async function borrarEscala(scale) {
    if (!window.confirm(`¿Eliminar la escala "${scale.name}"?`)) return
    try {
      await scalesApi.deleteScale(scale.id)
      await cargarTodo()
    } catch (err) {
      console.error('Error al borrar escala:', err)
      setError('No se pudo eliminar la escala')
    }
  }

  const seleccionadas = Object.values(formSelection).filter(v => v.checked).length

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Escalas de fiabilidad</div>
          <div className={styles.sectionDesc}>
            Agrupa preguntas de escala (SCALE) que midan el mismo constructo para calcular su
            alfa de Cronbach en la pestaña de Análisis.
          </div>
        </div>
        {isDraft && (
          <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
            onClick={() => setFormOpen(o => !o)}>
            <IcoPlus />
            {formOpen ? 'Cancelar' : 'Añadir escala'}
          </button>
        )}
      </div>

      {!isDraft && (
        <div style={{ marginBottom: 20, padding: '12px 16px', background: '#F59E0B10', borderRadius: 10, border: '1px solid #F59E0B33', fontSize: 13, color: 'var(--muted)' }}>
          Las escalas solo pueden crearse o eliminarse mientras el experimento está en borrador.
          Las ya definidas se siguen usando para calcular fiabilidad con los datos recogidos.
        </div>
      )}

      {loading && <p className={styles.empty}>Cargando…</p>}
      {error && <p className={styles.formError}>{error}</p>}

      {!loading && formOpen && isDraft && (
        <form onSubmit={crearEscala} style={{ marginBottom: 24, padding: 18, border: '1px solid var(--border)', borderRadius: 10 }}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel} htmlFor="scale-name">Nombre de la escala</label>
            <input id="scale-name" className={styles.formInput} value={formName}
              onChange={e => { setFormName(e.target.value); setFormError('') }}
              placeholder="Ej. Satisfacción con el servicio" autoFocus />
          </div>

          {scaleQuestions.length === 0 ? (
            <p className={styles.empty}>No hay preguntas tipo SCALE en este experimento todavía.</p>
          ) : (
            <div className={styles.formGroup}>
              <label className={styles.formLabel}>Preguntas de la escala ({seleccionadas} seleccionadas)</label>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 4 }}>
                {scaleQuestions.map(q => (
                  <div key={q.id} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10, padding: '8px 10px', borderRadius: 8, background: 'rgba(255,255,255,0.03)' }}>
                    <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 13, cursor: 'pointer', flex: 1 }}>
                      <input type="checkbox" checked={!!formSelection[q.id]?.checked} onChange={() => toggleSeleccion(q.id)} />
                      <span>{q.text} <span style={{ color: 'var(--muted)', fontSize: 11 }}>({q.phaseName})</span></span>
                    </label>
                    <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 12, color: 'var(--muted)', cursor: formSelection[q.id]?.checked ? 'pointer' : 'default', opacity: formSelection[q.id]?.checked ? 1 : 0.4 }}>
                      <input type="checkbox" disabled={!formSelection[q.id]?.checked}
                        checked={!!formSelection[q.id]?.reversed} onChange={() => toggleInvertido(q.id)} />
                      Invertida
                    </label>
                  </div>
                ))}
              </div>
            </div>
          )}

          {formError && <p className={styles.formError}>{formError}</p>}
          <div className={styles.modalFooter}>
            <button type="submit" className={`${styles.btnModal} ${styles.btnPrimary}`} disabled={saving}>
              {saving ? 'Guardando...' : 'Guardar escala'}
            </button>
          </div>
        </form>
      )}

      {!loading && scales.length === 0 && (
        <div className={styles.emptyState} style={{ marginTop: 0 }}>
          <div className={styles.emptyIcon}><IcoDoc /></div>
          <div className={styles.emptyTitle}>Sin escalas todavía</div>
          <div className={styles.emptyDesc}>Define una escala para poder ver su fiabilidad (alfa de Cronbach) en el análisis.</div>
        </div>
      )}

      {!loading && scales.length > 0 && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          {scales.map(scale => (
            <div key={scale.id} style={{ padding: '14px 16px', border: '1px solid var(--border)', borderRadius: 10 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
                <div style={{ fontWeight: 600, fontSize: 14 }}>{scale.name}</div>
                {isDraft && (
                  <button className={`${styles.iconBtn} ${styles.iconBtnRed}`} onClick={() => borrarEscala(scale)}>
                    <IcoTrash />
                  </button>
                )}
              </div>
              <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                {scale.items.map(i => `${i.questionText}${i.reversed ? ' (invertida)' : ''}`).join(' · ')}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
