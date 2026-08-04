import { useEffect, useMemo, useState } from 'react'
import * as allocationApi from '../../../../api/allocation'
import styles from '../ExperimentDetail.module.css'

export default function AllocationTab({ detail }) {
  const { exp, groups } = detail
  const editable = exp.status === 'DRAFT'
  const [plan, setPlan] = useState(null)
  const [sampleSize, setSampleSize] = useState('100')
  const [weights, setWeights] = useState({})
  const [algorithm, setAlgorithm] = useState('SIMPLE')
  const [blockSizes, setBlockSizes] = useState('4, 6, 8')
  const [simulation, setSimulation] = useState(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')

  useEffect(() => {
    setWeights(current => Object.fromEntries(groups.map(group => [group.id, current[group.id] || 1])))
  }, [groups])

  useEffect(() => {
    allocationApi.getAllocationPlan(exp.id).then(data => {
      setPlan(data)
      setSampleSize(String(data.plannedSampleSize))
      setAlgorithm(data.algorithm)
      if (data.blockSizes?.length) setBlockSizes(data.blockSizes.join(', '))
      setWeights(Object.fromEntries(data.arms.map(arm => [arm.groupId, arm.weight])))
    }).catch(error => {
      if (error.status !== 404) setMessage(error.message || 'No se pudo consultar el plan de aleatorización.')
    }).finally(() => setLoading(false))
  }, [exp.id])

  const ratio = useMemo(() => groups.map(group => weights[group.id] || 1).join(':'), [groups, weights])
  const ratioUnits = useMemo(() => {
    const values = groups.map(group => Number(weights[group.id] || 1))
    const gcd = (left, right) => right === 0 ? left : gcd(right, left % right)
    const divisor = values.reduce((current, value) => gcd(current, value), values[0] || 1)
    return values.reduce((sum, value) => sum + value / divisor, 0)
  }, [groups, weights])

  const configure = async event => {
    event.preventDefault()
    setSaving(true); setMessage(''); setSimulation(null)
    try {
      const payload = {
        algorithm,
        plannedSampleSize: Number(sampleSize),
        allocationWeights: Object.fromEntries(groups.map(group => [group.id, Number(weights[group.id] || 1)])),
      }
      if (algorithm === 'PERMUTED_BLOCKS') {
        payload.blockSizes = blockSizes.split(',').map(value => Number(value.trim())).filter(Number.isFinite)
      }
      const data = await allocationApi.configureAllocationPlan(exp.id, payload)
      setPlan(data)
      setMessage(`Plan v${data.version} configurado. Simúlalo y bloquéalo antes de activar.`)
    } catch (error) {
      setMessage(error.message || 'No se pudo configurar el plan de aleatorización.')
    } finally { setSaving(false) }
  }

  const simulate = async () => {
    setSaving(true); setMessage('')
    try { setSimulation(await allocationApi.simulateAllocationPlan(exp.id)) }
    catch (error) { setMessage(error.message || 'No se pudo simular el plan.') }
    finally { setSaving(false) }
  }

  const lock = async () => {
    if (!window.confirm('Bloquear el plan genera la secuencia real y la hace inmutable. ¿Continuar?')) return
    setSaving(true); setMessage('')
    try {
      const data = await allocationApi.lockAllocationPlan(exp.id)
      setPlan(data); setSimulation(null)
      setMessage('Plan bloqueado. La secuencia real permanece oculta y ya puede consumirse al inscribir participantes.')
    } catch (error) { setMessage(error.message || 'No se pudo bloquear el plan.') }
    finally { setSaving(false) }
  }

  if (loading) return <div className={styles.emptyState}>Cargando plan de aleatorización...</div>
  if (!editable && !plan) return (
    <div className={styles.emptyState}>
      Este experimento conserva la asignación heredada. No se modifica para evitar alterar un estudio ya iniciado.
    </div>
  )

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Aleatorización entre grupos</div>
          <div className={styles.sectionDesc}>
            La secuencia central se genera una sola vez, permanece oculta y se consume de forma transaccional.
          </div>
        </div>
      </div>

      {groups.length < 2 && <div className={styles.formError}>Crea al menos dos grupos antes de configurar el plan.</div>}

      <form onSubmit={configure} style={{ maxWidth: 760, display: 'grid', gap: 16 }}>
        <div className={styles.formRow}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Muestra planificada</label>
            <input aria-label="Muestra planificada" className={styles.formInput} type="number" min="2" max="100000" disabled={!editable || plan?.status === 'LOCKED'}
              value={sampleSize} onChange={event => setSampleSize(event.target.value)} />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Algoritmo</label>
            <select aria-label="Algoritmo" className={styles.formInput} disabled={!editable || plan?.status === 'LOCKED'}
              value={algorithm} onChange={event => { setAlgorithm(event.target.value); setSimulation(null) }}>
              <option value="SIMPLE">Aleatorización simple segura</option>
              <option value="PERMUTED_BLOCKS">Bloques permutados variables</option>
            </select>
          </div>
        </div>

        {algorithm === 'PERMUTED_BLOCKS' && (
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Tamaños de bloque permitidos</label>
            <input aria-label="Tamaños de bloque permitidos" className={styles.formInput}
              disabled={!editable || plan?.status === 'LOCKED'} value={blockSizes}
              onChange={event => setBlockSizes(event.target.value)} placeholder="4, 6, 8" />
            <div className={styles.sectionDesc} style={{ marginTop: 6 }}>
              Usa al menos dos tamaños distintos, separados por comas. Con la razón {ratio}, cada tamaño debe ser divisible entre {ratioUnits}. El tamaño usado y los límites reales de cada bloque permanecerán ocultos.
            </div>
          </div>
        )}

        <div className={styles.sectionTitle}>Razón de asignación: {ratio}</div>
        <div className={styles.formRow}>
          {groups.map(group => (
            <div className={styles.formGroup} key={group.id}>
              <label className={styles.formLabel}>{group.name}</label>
              <input aria-label={group.name} className={styles.formInput} type="number" min="1" max="100"
                disabled={!editable || plan?.status === 'LOCKED'} value={weights[group.id] || 1}
                onChange={event => setWeights(current => ({ ...current, [group.id]: event.target.value }))} />
            </div>
          ))}
        </div>

        {editable && plan?.status !== 'LOCKED' && (
          <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
            <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`} disabled={saving || groups.length < 2}>
              {saving ? 'Guardando...' : plan ? 'Crear nueva versión' : 'Configurar plan'}
            </button>
            {plan && <button type="button" className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`} disabled={saving} onClick={simulate}>Simular</button>}
            {plan && <button type="button" className={`${styles.topbarBtn} ${styles.topbarBtnSuccess}`} disabled={saving} onClick={lock}>Bloquear plan</button>}
          </div>
        )}
      </form>

      {plan && (
        <div style={{ marginTop: 24 }}>
          <div className={styles.sectionTitle}>Plan v{plan.version} · {plan.status === 'LOCKED' ? 'Bloqueado' : 'Borrador'}</div>
          <div className={styles.sectionDesc} style={{ marginTop: 6 }}>
            {plan.generatedSlots} posiciones generadas · {plan.consumedSlots} consumidas · motor {plan.algorithmVersion}
          </div>
          {plan.algorithm === 'PERMUTED_BLOCKS' && <div className={styles.sectionDesc}>Tamaños permitidos: {plan.blockSizes.join(', ')}. La sucesión y las fronteras reales son secretas.</div>}
          {plan.sequenceDigest && <div className={styles.sectionDesc}>Huella de auditoría: {plan.sequenceDigest}</div>}
        </div>
      )}

      {simulation && (
        <div style={{ marginTop: 24 }}>
          <div className={styles.sectionTitle}>Simulación independiente</div>
          <div className={styles.sectionDesc} style={{ marginTop: 6 }}>
            {groups.map(group => `${group.name}: ${simulation.assignmentsByGroup[group.id] || 0}`).join(' · ')}
          </div>
          <div className={styles.sectionDesc}>Desviación absoluta máxima frente a la proporción prevista durante el reclutamiento: {simulation.maximumAbsoluteDeviation}.</div>
          <div className={styles.sectionDesc}>{simulation.note}</div>
        </div>
      )}

      {message && <div className={message.startsWith('No') ? styles.formError : styles.sectionDesc} style={{ marginTop: 16 }}>{message}</div>}
    </div>
  )
}
