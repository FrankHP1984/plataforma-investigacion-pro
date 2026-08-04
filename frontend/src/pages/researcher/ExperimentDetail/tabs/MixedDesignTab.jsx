import { useEffect, useState } from 'react'
import * as mixedApi from '../../../../api/mixedDesigns'
import styles from '../ExperimentDetail.module.css'

export default function MixedDesignTab({ detail }) {
  const { exp, groups, phases } = detail
  const editable = exp.status === 'DRAFT'
  const [config, setConfig] = useState(null)
  const [form, setForm] = useState({ betweenFactorName: 'Brazo', withinFactorName: 'Condicion', levels: 'A\nB', sequenceMethod: 'WILLIAMS', seed: '20260804' })
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')

  useEffect(() => {
    mixedApi.getMixedDesign(exp.id).then(data => {
      setConfig(data)
      setForm({
        betweenFactorName: data.betweenFactor.name,
        withinFactorName: data.withinFactor.name,
        levels: data.withinFactor.levels.map(l => `${l.code}: ${l.name}`).join('\n'),
        sequenceMethod: data.sequenceMethod,
        seed: String(data.seed),
      })
    }).catch(() => {}).finally(() => setLoading(false))
  }, [exp.id])

  const parseLevels = () => form.levels.split('\n').map(line => line.trim()).filter(Boolean).map((line, index) => {
    const separator = line.indexOf(':')
    if (separator < 0) return { code: `C${index + 1}`, name: line }
    return { code: line.slice(0, separator).trim(), name: line.slice(separator + 1).trim() }
  })

  const save = async e => {
    e.preventDefault()
    setSaving(true); setMessage('')
    try {
      const data = await mixedApi.configureMixedDesign(exp.id, {
        betweenFactorName: form.betweenFactorName,
        withinFactorName: form.withinFactorName,
        withinLevels: parseLevels(),
        sequenceMethod: form.sequenceMethod,
        seed: Number(form.seed),
      })
      setConfig(data)
      setMessage('Diseño mixto configurado y matriz de eventos regenerada.')
    } catch (error) {
      setMessage(error.message || 'No se pudo configurar el diseño mixto.')
    } finally { setSaving(false) }
  }

  if (loading) return <div className={styles.emptyState}>Cargando configuración mixta...</div>
  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Diseño mixto</div>
          <div className={styles.sectionDesc}>Un factor entre sujetos (grupos) y uno intra-sujeto (condiciones), repetidos en las fases de medición.</div>
        </div>
      </div>
      {(groups.length < 2 || phases.length < 1) && (
        <div className={styles.formError}>Crea al menos dos grupos y una fase antes de generar el diseño.</div>
      )}
      {!editable && (
        <div className={styles.sectionDesc}>La configuraciÃ³n y las secuencias quedan bloqueadas al activar el experimento.</div>
      )}
      <form onSubmit={save} style={{ maxWidth: 760, display: 'grid', gap: 16 }}>
        <div className={styles.formRow}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Factor entre sujetos</label>
            <input className={styles.formInput} disabled={!editable} value={form.betweenFactorName} onChange={e => setForm(f => ({...f, betweenFactorName: e.target.value}))} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Factor intra-sujeto</label>
            <input className={styles.formInput} disabled={!editable} value={form.withinFactorName} onChange={e => setForm(f => ({...f, withinFactorName: e.target.value}))} />
          </div>
        </div>
        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Condiciones, una por línea <span className={styles.opt}>(CODIGO: Nombre)</span></label>
          <textarea className={styles.formInput} disabled={!editable} rows="5" value={form.levels} onChange={e => setForm(f => ({...f, levels: e.target.value}))} />
        </div>
        <div className={styles.formRow}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Contrabalanceo</label>
            <select className={styles.formInput} disabled={!editable} value={form.sequenceMethod} onChange={e => setForm(f => ({...f, sequenceMethod: e.target.value}))}>
              <option value="WILLIAMS">Williams (recomendado)</option>
              <option value="LATIN_SQUARE">Cuadrado latino</option>
              <option value="FIXED">Orden fijo</option>
            </select>
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Semilla reproducible</label>
            <input className={styles.formInput} disabled={!editable} type="number" value={form.seed} onChange={e => setForm(f => ({...f, seed: e.target.value}))} />
          </div>
        </div>
        <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`} disabled={!editable || saving || groups.length < 2 || phases.length < 1}>
          {saving ? 'Generando...' : config ? 'Regenerar matriz de eventos' : 'Crear diseño mixto'}
        </button>
        {message && <div className={message.startsWith('No') ? styles.formError : styles.sectionDesc}>{message}</div>}
      </form>
      {config && (
        <div style={{ marginTop: 28 }}>
          <div className={styles.sectionTitle}>Matriz generada: {config.events.length} eventos</div>
          <div className={styles.sectionDesc} style={{ marginTop: 6 }}>
            {config.betweenFactor.levels.length} brazos × {config.withinFactor.levels.length} condiciones × {phases.length} fases. Las secuencias se equilibran separadamente dentro de cada brazo.
          </div>
        </div>
      )}
    </div>
  )
}
