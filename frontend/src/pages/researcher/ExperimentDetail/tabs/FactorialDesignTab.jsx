import { useEffect, useState } from 'react'
import * as factorialApi from '../../../../api/factorialDesigns'
import * as groupsApi from '../../../../api/groups'
import styles from '../ExperimentDetail.module.css'

const initialForm = {
  factorAName: 'Intervencion', factorALevel1: 'CONTROL: Control', factorALevel2: 'ACTIVA: Activa',
  factorBName: 'Intensidad', factorBLevel1: 'BAJA: Baja', factorBLevel2: 'ALTA: Alta', seed: '20260804',
}

function parseLevel(value, fallback) {
  const separator = value.indexOf(':')
  if (separator < 0) return { code: fallback, name: value.trim() }
  return { code: value.slice(0, separator).trim(), name: value.slice(separator + 1).trim() }
}

export default function FactorialDesignTab({ detail }) {
  const { exp, groups, setGroups } = detail
  const [config, setConfig] = useState(null)
  const [form, setForm] = useState(initialForm)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')

  useEffect(() => {
    factorialApi.getFactorialDesign(exp.id).then(setConfig).catch(() => {}).finally(() => setLoading(false))
  }, [exp.id])

  const save = async event => {
    event.preventDefault()
    setSaving(true); setMessage('')
    try {
      const data = await factorialApi.configureFactorialDesign(exp.id, {
        factorAName: form.factorAName,
        factorALevels: [parseLevel(form.factorALevel1, 'A1'), parseLevel(form.factorALevel2, 'A2')],
        factorBName: form.factorBName,
        factorBLevels: [parseLevel(form.factorBLevel1, 'B1'), parseLevel(form.factorBLevel2, 'B2')],
        seed: Number(form.seed),
      })
      setConfig(data)
      setGroups(await groupsApi.getGroups(exp.id))
      setMessage('Factorial 2×2 creado: cuatro celdas experimentales generadas.')
    } catch (error) {
      setMessage(error.message || 'No se pudo crear el factorial 2×2.')
    } finally { setSaving(false) }
  }

  if (loading) return <div className={styles.emptyState}>Cargando configuracion factorial...</div>

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Factorial 2×2 entre sujetos</div>
          <div className={styles.sectionDesc}>Dos factores de dos niveles producen cuatro celdas mutuamente excluyentes.</div>
        </div>
      </div>
      {!config && groups.length > 0 && <div className={styles.formError}>Elimina los grupos manuales antes de generar las celdas factoriales.</div>}
      {!config ? (
        <form onSubmit={save} style={{ maxWidth: 760, display: 'grid', gap: 16 }}>
          {[['A', 'factorAName', 'factorALevel1', 'factorALevel2'], ['B', 'factorBName', 'factorBLevel1', 'factorBLevel2']].map(([label, name, first, second]) => (
            <div key={label} style={{ padding: 16, border: '1px solid var(--border)', borderRadius: 10 }}>
              <div className={styles.formLabel}>Factor {label}</div>
              <input className={styles.formInput} value={form[name]} onChange={e => setForm(f => ({ ...f, [name]: e.target.value }))} />
              <div className={styles.formRow} style={{ marginTop: 12 }}>
                <input className={styles.formInput} aria-label={`Nivel 1 factor ${label}`} value={form[first]} onChange={e => setForm(f => ({ ...f, [first]: e.target.value }))} />
                <input className={styles.formInput} aria-label={`Nivel 2 factor ${label}`} value={form[second]} onChange={e => setForm(f => ({ ...f, [second]: e.target.value }))} />
              </div>
              <div className={styles.sectionDesc} style={{ marginTop: 6 }}>Formato de nivel: CODIGO: Nombre</div>
            </div>
          ))}
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Semilla reproducible</label>
            <input className={styles.formInput} type="number" value={form.seed} onChange={e => setForm(f => ({ ...f, seed: e.target.value }))} />
          </div>
          <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`} disabled={saving || groups.length > 0}>
            {saving ? 'Generando...' : 'Crear cuatro celdas'}
          </button>
        </form>
      ) : (
        <div style={{ display: 'grid', gap: 16 }}>
          <div className={styles.sectionDesc}>La estructura queda inmutable para proteger la asignacion y la interpretacion del estudio.</div>
          <div className={styles.groupsGrid}>
            {config.cells.map(cell => (
              <div key={cell.id} className={styles.groupCard}>
                <div className={styles.groupName}>{cell.groupName}</div>
                <div className={styles.groupDesc}>{config.factorA.name}: {cell.factorALevelName}</div>
                <div className={styles.groupDesc}>{config.factorB.name}: {cell.factorBLevelName}</div>
              </div>
            ))}
          </div>
        </div>
      )}
      {message && <div className={message.startsWith('No') ? styles.formError : styles.sectionDesc}>{message}</div>}
    </div>
  )
}
