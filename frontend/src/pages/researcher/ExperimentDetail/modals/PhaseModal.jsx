import { useState, useEffect } from 'react'
import styles from '../ExperimentDetail.module.css'
import { isRequired, isDateRangeValid, firstError } from '../../../../utils/validation'

const IcoX = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" style={{ width: 16, height: 16 }}>
    <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
  </svg>
)

function toDatetimeLocal(dt) {
  if (!dt) return ''
  return dt.slice(0, 16)
}

function toISODateTime(dt) {
  if (!dt) return null
  if (dt.length === 16) return dt + ':00'
  return dt
}

export default function PhaseModal({ open, initial, designType, groups, phases = [], onClose, onSave }) {
  const [form, setForm] = useState({ name: '', phaseOrder: 1, startDate: '', endDate: '', groupId: '', measurementRole: '', measurementKey: '', prerequisitePhaseIds: [] })
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const isBetween = designType === 'BETWEEN_SUBJECTS' || designType === 'MIXED_SUBJECTS' || designType === 'FACTORIAL_2X2'

  useEffect(() => {
    if (open) {
      setForm({
        name: initial?.name || '',
        phaseOrder: initial?.phaseOrder || (() => {
          const knownOrders = phases.map(p => Number(p.phaseOrder)).filter(Number.isFinite)
          return knownOrders.length > 0 ? Math.max(...knownOrders) + 1 : phases.length + 1
        })(),
        startDate: toDatetimeLocal(initial?.startDate),
        endDate: toDatetimeLocal(initial?.endDate),
        groupId: initial?.groupId != null ? String(initial.groupId) : '',
        measurementRole: initial?.measurementRole || '',
        measurementKey: initial?.measurementKey || '',
        prerequisitePhaseIds: initial?.prerequisitePhaseIds || [],
      })
      setError('')
    }
  }, [open, initial, phases])

  const handleSubmit = async e => {
    e.preventDefault()
    const validationError = firstError(
      isRequired(form.name, 'El nombre'),
      isDateRangeValid(form.startDate, form.endDate),
    )
    if (validationError) { setError(validationError); return }
    setLoading(true); setError('')
    try {
      const payload = {
        name: form.name.trim(),
        phaseOrder: Number(form.phaseOrder),
        startDate: toISODateTime(form.startDate),
        endDate: toISODateTime(form.endDate),
        measurementRole: form.measurementRole || null,
        measurementKey: form.measurementKey.trim() || null,
        clearMeasurementRole: !form.measurementRole,
        clearMeasurementKey: !form.measurementKey.trim(),
        prerequisitePhaseIds: form.prerequisitePhaseIds,
      }
      if (isBetween) {
        payload.groupId = form.groupId ? parseInt(form.groupId) : null
      }
      await onSave(payload)
      onClose()
    }
    catch (err) { setError(err.message || 'Error al guardar') }
    finally { setLoading(false) }
  }

  if (!open) return null
  return (
    <div className={styles.overlay} onClick={e => e.target === e.currentTarget && onClose()}>
      <div className={styles.modal}>
        <div className={styles.modalHead}>
          <span className={styles.modalTitle}>{initial?.id ? 'Editar fase' : 'Nueva fase'}</span>
          <button className={styles.modalClose} onClick={onClose}><IcoX /></button>
        </div>
        <p className={styles.modalSub}>Define el nombre y el periodo temporal de esta fase. La fecha y hora determinan cuándo aparecen las preguntas al participante.</p>
        <form onSubmit={handleSubmit}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel} htmlFor="phase-name">Nombre de la fase</label>
            <input id="phase-name" className={styles.formInput} value={form.name} onChange={e => { setForm(f => ({...f, name: e.target.value})); setError('') }} placeholder="Ej. Pretest, Intervencion, Postest..." autoFocus />
          </div>
          <div className={styles.formRow}>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="phase-order">Orden / visita</label>
              <input id="phase-order" className={styles.formInput} type="number" min="1" value={form.phaseOrder} onChange={e => setForm(f => ({...f, phaseOrder: e.target.value}))} />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="measurement-role">Rol de medicion <span className={styles.opt}>(opcional)</span></label>
              <select id="measurement-role" className={styles.formInput} value={form.measurementRole} onChange={e => setForm(f => ({...f, measurementRole: e.target.value}))}>
                <option value="">Sin especificar</option>
                <option value="BASELINE">Linea base</option>
                <option value="POST_INTERVENTION">Postintervencion</option>
                <option value="FOLLOW_UP">Seguimiento</option>
                <option value="INTERMEDIATE">Intermedia</option>
                <option value="OTHER">Otra</option>
              </select>
            </div>
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel} htmlFor="measurement-key">Clave de medicion <span className={styles.opt}>(opcional)</span></label>
            <input id="measurement-key" className={styles.formInput} maxLength="100" value={form.measurementKey} onChange={e => setForm(f => ({...f, measurementKey: e.target.value}))} placeholder="Ej. BASELINE, POST, MONTH_6" />
            <div className={styles.opt} style={{ marginTop: 5 }}>Usa la misma clave en los brazos que deban compararse en el mismo momento.</div>
          </div>
          <div className={styles.formRow}>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="phase-start">Inicio <span className={styles.opt}>(opcional)</span></label>
              <input id="phase-start" className={styles.formInput} type="datetime-local" value={form.startDate} onChange={e => setForm(f => ({...f, startDate: e.target.value}))} />
            </div>
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="phase-end">Fin <span className={styles.opt}>(opcional)</span></label>
              <input id="phase-end" className={styles.formInput} type="datetime-local" value={form.endDate} onChange={e => setForm(f => ({...f, endDate: e.target.value}))} />
            </div>
          </div>
          {isBetween && (
            <div className={styles.formGroup}>
              <label className={styles.formLabel} htmlFor="phase-group">Grupo asignado <span className={styles.opt}>(opcional — dejar vacío para fase común)</span></label>
              <select id="phase-group" className={styles.formInput} value={form.groupId} onChange={e => setForm(f => ({...f, groupId: e.target.value}))}>
                <option value="">Todos los participantes (fase común)</option>
                {groups.map(g => <option key={g.id} value={String(g.id)}>{g.name}</option>)}
              </select>
            </div>
          )}
          {phases.some(p => p.id !== initial?.id && p.phaseOrder < Number(form.phaseOrder)) && (
            <div className={styles.formGroup}>
              <div className={styles.formLabel}>Fases requeridas <span className={styles.opt}>(opcional)</span></div>
              <div style={{ display: 'grid', gap: 7, marginTop: 6 }}>
                {phases.filter(p => p.id !== initial?.id && p.phaseOrder < Number(form.phaseOrder)).map(p => {
                  const selectedGroup = form.groupId ? Number(form.groupId) : null
                  const compatible = p.groupId == null || (selectedGroup != null && p.groupId === selectedGroup)
                  return (
                    <label key={p.id} style={{ display: 'flex', gap: 8, alignItems: 'center', opacity: compatible ? 1 : 0.45 }}>
                      <input type="checkbox" disabled={!compatible} checked={form.prerequisitePhaseIds.includes(p.id)} onChange={e => setForm(f => ({ ...f, prerequisitePhaseIds: e.target.checked ? [...f.prerequisitePhaseIds, p.id] : f.prerequisitePhaseIds.filter(id => id !== p.id) }))} />
                      <span>{p.name} (orden {p.phaseOrder})</span>
                    </label>
                  )
                })}
              </div>
            </div>
          )}
          {error && <p className={styles.formError}>{error}</p>}
          <div className={styles.modalFooter}>
            <button type="button" className={`${styles.btnModal} ${styles.btnGhost}`} onClick={onClose}>Cancelar</button>
            <button type="submit" className={`${styles.btnModal} ${styles.btnPrimary}`} disabled={loading}>{loading ? 'Guardando...' : 'Guardar fase'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}
