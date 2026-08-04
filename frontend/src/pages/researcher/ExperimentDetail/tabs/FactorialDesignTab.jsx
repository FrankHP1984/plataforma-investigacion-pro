import { useEffect, useMemo, useState } from 'react'
import * as factorialApi from '../../../../api/factorialDesigns'
import * as groupsApi from '../../../../api/groups'
import styles from '../ExperimentDetail.module.css'

const initialFactors = [
  { name: 'Intervención', levels: 'CONTROL: Control\nACTIVA: Activa' },
  { name: 'Intensidad', levels: 'BAJA: Baja\nALTA: Alta' },
]

function parseLevels(value, factorIndex) {
  return value.split('\n').map(line => line.trim()).filter(Boolean).map((line, levelIndex) => {
    const separator = line.indexOf(':')
    if (separator < 0) return { code: `F${factorIndex + 1}N${levelIndex + 1}`, name: line }
    return { code: line.slice(0, separator).trim(), name: line.slice(separator + 1).trim() }
  })
}

export default function FactorialDesignTab({ detail }) {
  const { exp, groups, setGroups } = detail
  const [config, setConfig] = useState(null)
  const [factors, setFactors] = useState(initialFactors)
  const [seed, setSeed] = useState('20260804')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')
  const parsedFactors = useMemo(() => factors.map((factor, index) => ({
    name: factor.name.trim(), levels: parseLevels(factor.levels, index),
  })), [factors])
  const cellCount = parsedFactors.reduce((total, factor) => total * factor.levels.length, 1)

  useEffect(() => {
    factorialApi.getFactorialDesign(exp.id).then(setConfig).catch(() => {}).finally(() => setLoading(false))
  }, [exp.id])

  const updateFactor = (index, field, value) => setFactors(current =>
    current.map((factor, position) => position === index ? { ...factor, [field]: value } : factor))

  const addFactor = () => setFactors(current => [...current, {
    name: `Factor ${String.fromCharCode(65 + current.length)}`,
    levels: `N1: Nivel 1\nN2: Nivel 2`,
  }])

  const save = async event => {
    event.preventDefault(); setMessage('')
    if (parsedFactors.some(factor => !factor.name || factor.levels.length < 2 || factor.levels.length > 6)) {
      setMessage('Cada factor necesita un nombre y entre 2 y 6 niveles.'); return
    }
    if (cellCount > 36) { setMessage(`La combinación produciría ${cellCount} celdas; el máximo es 36.`); return }
    setSaving(true)
    try {
      const data = await factorialApi.configureFactorialDesign(exp.id, { factors: parsedFactors, seed: Number(seed) })
      setConfig(data); setGroups(await groupsApi.getGroups(exp.id))
      setMessage(`Factorial creado: ${data.cells.length} celdas experimentales generadas.`)
    } catch (error) {
      setMessage(error.message || 'No se pudo crear el factorial.')
    } finally { setSaving(false) }
  }

  if (loading) return <div className={styles.emptyState}>Cargando configuración factorial...</div>

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Factorial entre sujetos</div>
          <div className={styles.sectionDesc}>Combina de 2 a 4 factores, con 2 a 6 niveles cada uno. Se admiten hasta 36 celdas.</div>
        </div>
      </div>
      {!config && groups.length > 0 && <div className={styles.formError}>Elimina los grupos manuales antes de generar las celdas factoriales.</div>}
      {!config ? (
        <form onSubmit={save} style={{ maxWidth: 760, display: 'grid', gap: 16 }}>
          {factors.map((factor, index) => (
            <div key={index} style={{ padding: 16, border: '1px solid var(--border)', borderRadius: 10 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
                <label className={styles.formLabel}>Factor {String.fromCharCode(65 + index)}</label>
                {factors.length > 2 && <button type="button" className={styles.topbarBtn} onClick={() => setFactors(current => current.filter((_, position) => position !== index))}>Eliminar</button>}
              </div>
              <input className={styles.formInput} aria-label={`Nombre factor ${index + 1}`} value={factor.name} onChange={event => updateFactor(index, 'name', event.target.value)} />
              <textarea className={styles.formInput} aria-label={`Niveles factor ${index + 1}`} rows={Math.max(3, factor.levels.split('\n').length)} value={factor.levels} onChange={event => updateFactor(index, 'levels', event.target.value)} style={{ marginTop: 12 }} />
              <div className={styles.sectionDesc} style={{ marginTop: 6 }}>Un nivel por línea, en formato CÓDIGO: Nombre.</div>
            </div>
          ))}
          {factors.length < 4 && <button type="button" className={styles.topbarBtn} onClick={addFactor}>Añadir factor</button>}
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Semilla reproducible</label>
            <input className={styles.formInput} type="number" value={seed} onChange={event => setSeed(event.target.value)} />
          </div>
          <div className={cellCount > 36 ? styles.formError : styles.sectionDesc}>Matriz resultante: {parsedFactors.map(factor => factor.levels.length).join(' × ')} = {cellCount} celdas.</div>
          <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`} disabled={saving || groups.length > 0 || cellCount > 36}>
            {saving ? 'Generando...' : `Crear ${cellCount} celdas`}
          </button>
        </form>
      ) : (
        <div style={{ display: 'grid', gap: 16 }}>
          <div className={styles.sectionDesc}>Diseño {config.factors.map(factor => factor.levels.length).join(' × ')}. La estructura queda inmutable para proteger la asignación y la interpretación.</div>
          <div className={styles.groupsGrid}>
            {config.cells.map(cell => (
              <div key={cell.id} className={styles.groupCard}>
                <div className={styles.groupName}>{cell.groupName}</div>
                {cell.levels.map(level => <div key={level.factorId} className={styles.groupDesc}>{level.factorName}: {level.levelName}</div>)}
              </div>
            ))}
          </div>
        </div>
      )}
      {message && <div className={message.startsWith('No') || message.startsWith('Cada') || message.startsWith('La combinación') ? styles.formError : styles.sectionDesc}>{message}</div>}
    </div>
  )
}
