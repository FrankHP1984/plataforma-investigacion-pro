import { useEffect, useMemo, useState } from 'react'
import * as complianceApi from '../../../../api/complianceEvaluations'
import * as protocolApi from '../../../../api/researchProtocol'
import * as standardsApi from '../../../../api/standards'
import common from '../ExperimentDetail.module.css'
import styles from './ComplianceTab.module.css'

const statusLabels = { PENDING: 'Pendiente', COVERED: 'Cubierto', NOT_APPLICABLE: 'No aplicable', NOT_EVALUABLE: 'No evaluable' }
const applicabilityLabels = { AUTO: 'Automática', MANUAL: 'Manual' }
const emptyRevision = { status: 'COVERED', applicabilityDecision: 'MANUAL', applicabilityJustification: '', changeReason: '', entityType: '', entityId: '', uri: '', description: '' }

export default function ComplianceTab({ detail }) {
  const experimentId = detail.exp.id
  const [standards, setStandards] = useState([])
  const [protocol, setProtocol] = useState(null)
  const [evaluations, setEvaluations] = useState([])
  const [selectedId, setSelectedId] = useState(null)
  const [standardId, setStandardId] = useState('')
  const [protocolVersionId, setProtocolVersionId] = useState('')
  const [editingItem, setEditingItem] = useState(null)
  const [revision, setRevision] = useState(emptyRevision)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  const selected = evaluations.find(item => item.evaluationId === selectedId) || evaluations.find(item => item.current) || evaluations[0]
  const frozenVersions = useMemo(() => (protocol?.versions || []).filter(version => version.status === 'FROZEN'), [protocol])

  useEffect(() => {
    Promise.all([
      standardsApi.getStandards(),
      protocolApi.getResearchProtocol(experimentId).catch(() => null),
      complianceApi.getEvaluations(experimentId),
    ]).then(([standardData, protocolData, evaluationData]) => {
      setStandards(standardData || []); setProtocol(protocolData); setEvaluations(evaluationData || [])
      if (standardData?.[0]) setStandardId(String(standardData[0].id))
      const frozen = protocolData?.versions?.find(version => version.status === 'FROZEN')
      if (frozen) setProtocolVersionId(String(frozen.id))
      const current = evaluationData?.find(item => item.current) || evaluationData?.[0]
      if (current) setSelectedId(current.evaluationId)
    }).catch(requestError => setError(requestError.message || 'No se pudo cargar la matriz.'))
      .finally(() => setLoading(false))
  }, [experimentId])

  const create = async event => {
    event.preventDefault(); setSaving(true); setError('')
    try {
      const matrix = await complianceApi.createEvaluation(experimentId, { protocolVersionId: Number(protocolVersionId), standardDefinitionId: Number(standardId) })
      setEvaluations(current => [matrix, ...current.map(item => ({ ...item, current: false }))])
      setSelectedId(matrix.evaluationId)
    } catch (requestError) { setError(requestError.message || 'No se pudo crear la evaluación.') }
    finally { setSaving(false) }
  }

  const submitRevision = async event => {
    event.preventDefault(); setSaving(true); setError('')
    try {
      const evidence = (revision.entityType || revision.entityId || revision.uri || revision.description) ? [{
        entityType: revision.entityType || null, entityId: revision.entityId || null,
        uri: revision.uri || null, description: revision.description || null,
      }] : []
      const matrix = await complianceApi.reviseItem(experimentId, selected.evaluationId, editingItem.id, {
        status: revision.status, applicabilityDecision: revision.applicabilityDecision,
        applicabilityJustification: revision.applicabilityJustification || null,
        changeReason: revision.changeReason, evidence,
      })
      setEvaluations(current => [matrix, ...current.map(item => ({ ...item, current: false }))])
      setSelectedId(matrix.evaluationId); setEditingItem(null); setRevision(emptyRevision)
    } catch (requestError) { setError(requestError.message || 'No se pudo revisar el ítem.') }
    finally { setSaving(false) }
  }

  if (loading) return <div className={common.emptyState}>Cargando matriz de evidencia...</div>
  return <div className={styles.page}>
    <section className={styles.toolbar}>
      <div><h3>Matriz SPIRIT/CONSORT</h3><p>Evalúa cobertura y evidencia; no certifica por sí sola la calidad, validez ni aprobación del estudio.</p></div>
      <form className={styles.createForm} onSubmit={create}>
        <select aria-label="Versión congelada del protocolo" value={protocolVersionId} onChange={event => setProtocolVersionId(event.target.value)} required>
          <option value="">Protocolo congelado...</option>{frozenVersions.map(version => <option value={version.id} key={version.id}>v{version.versionNumber} · {version.title}</option>)}
        </select>
        <select aria-label="Estándar" value={standardId} onChange={event => setStandardId(event.target.value)} required>
          <option value="">Estándar...</option>{standards.map(standard => <option value={standard.id} key={standard.id}>{standard.code} {standard.version} · {standard.itemCount} ítems</option>)}
        </select>
        <button className={`${common.topbarBtn} ${common.topbarBtnPrimary}`} disabled={saving || !protocolVersionId || !standardId}>Crear evaluación</button>
      </form>
    </section>
    {!frozenVersions.length && <div className={styles.notice}>Primero debes congelar una versión del protocolo.</div>}
    {error && <div className={styles.error}>{error}</div>}
    {evaluations.length > 0 && <div className={styles.selector}><label>Revisión mostrada</label><select value={selected?.evaluationId || ''} onChange={event => setSelectedId(Number(event.target.value))}>{evaluations.map(item => <option value={item.evaluationId} key={item.evaluationId}>#{item.revisionNumber} · {item.standardCode} {item.standardVersion}{item.current ? ' · vigente' : ' · histórica'}</option>)}</select>{selected && <button onClick={() => complianceApi.downloadCsv(experimentId, selected.evaluationId)}>Descargar CSV</button>}</div>}
    {!selected ? <div className={styles.empty}>Todavía no hay evaluaciones. Selecciona un protocolo congelado y un estándar.</div> : <>
      <div className={styles.summary}><strong>{selected.standardCode} {selected.standardVersion}</strong><span>Revisión {selected.revisionNumber}</span><span>{selected.items.filter(item => item.status === 'COVERED').length}/{selected.items.length} cubiertos</span></div>
      <div className={styles.disclaimer}>{selected.assessmentDisclaimer}</div>
      <div className={styles.matrix}>{selected.items.map(item => <article className={styles.row} key={item.id}>
        <div className={styles.code}>{item.itemCode}</div><div className={styles.requirement}><strong>{item.itemTitle}</strong><p>{item.requirement}</p>{item.applicabilityJustification && <small>{item.applicabilityJustification}</small>}{item.evidence?.map(evidence => <small key={evidence.id}>Evidencia: {evidence.description || evidence.uri || `${evidence.entityType} #${evidence.entityId}`}</small>)}</div>
        <div className={styles.state}><span className={`${styles.badge} ${styles[item.status?.toLowerCase()]}`}>{statusLabels[item.status] || item.status}</span><small>{applicabilityLabels[item.applicabilityDecision] || item.applicabilityDecision}</small>{selected.current && <button onClick={() => { setEditingItem(item); setRevision({ ...emptyRevision, status: item.status, applicabilityDecision: item.applicabilityDecision }) }}>Revisar</button>}</div>
      </article>)}</div>
    </>}
    {editingItem && <div className={styles.overlay} onClick={() => !saving && setEditingItem(null)}><form className={styles.modal} onSubmit={submitRevision} onClick={event => event.stopPropagation()}><h3>{editingItem.itemCode} · {editingItem.itemTitle}</h3><label>Estado<select value={revision.status} onChange={event => setRevision(current => ({ ...current, status: event.target.value }))}>{Object.entries(statusLabels).map(([value, label]) => <option value={value} key={value}>{label}</option>)}</select></label><label>Aplicabilidad<select value={revision.applicabilityDecision} onChange={event => setRevision(current => ({ ...current, applicabilityDecision: event.target.value }))}><option value="MANUAL">Manual</option><option value="AUTO">Automática</option></select></label><label>Justificación<textarea maxLength={2000} value={revision.applicabilityJustification} onChange={event => setRevision(current => ({ ...current, applicabilityJustification: event.target.value }))} /></label><label>Motivo de esta revisión<textarea required maxLength={1000} value={revision.changeReason} onChange={event => setRevision(current => ({ ...current, changeReason: event.target.value }))} /></label><label>URI de evidencia<input maxLength={2000} value={revision.uri} onChange={event => setRevision(current => ({ ...current, uri: event.target.value }))} /></label><label>Descripción de evidencia<textarea maxLength={1000} value={revision.description} onChange={event => setRevision(current => ({ ...current, description: event.target.value }))} /></label><div className={styles.actions}><button type="button" onClick={() => setEditingItem(null)}>Cancelar</button><button type="submit" disabled={saving}>{saving ? 'Guardando...' : 'Crear revisión'}</button></div></form></div>}
  </div>
}
