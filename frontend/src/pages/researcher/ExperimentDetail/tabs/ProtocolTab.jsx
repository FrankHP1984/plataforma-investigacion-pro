import { useEffect, useMemo, useState } from 'react'
import * as protocolApi from '../../../../api/researchProtocol'
import common from '../ExperimentDetail.module.css'
import styles from './DocumentationTab.module.css'

const emptyDraft = { title: '', summary: '', structuredContent: '{}' }
const formatDate = value => value ? new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value)) : 'Sin fecha'
const errorText = error => error.response?.data?.message || error.message || 'No se pudo completar la operación.'

export default function ProtocolTab({ detail }) {
  const experimentId = detail.exp.id
  const [protocol, setProtocol] = useState(null)
  const [draft, setDraft] = useState(emptyDraft)
  const [amendmentReason, setAmendmentReason] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const versions = useMemo(() => protocol?.versions || [], [protocol])
  const draftVersion = versions.find(version => version.status === 'DRAFT')
  const latestFrozen = versions.find(version => version.status === 'FROZEN')

  useEffect(() => {
    protocolApi.getResearchProtocol(experimentId).then(setProtocol).catch(requestError => {
      if (requestError.status !== 404 && requestError.response?.status !== 404) setError(errorText(requestError))
    }).finally(() => setLoading(false))
  }, [experimentId])

  useEffect(() => {
    if (draftVersion) setDraft({ title: draftVersion.title || '', summary: draftVersion.summary || '', structuredContent: JSON.stringify(draftVersion.structuredContent || {}, null, 2) })
  }, [draftVersion?.id])

  const parseContent = () => {
    try { return JSON.parse(draft.structuredContent || '{}') }
    catch { throw new Error('El contenido estructurado debe ser JSON válido.') }
  }

  const save = async event => {
    event.preventDefault(); setSaving(true); setError(''); setMessage('')
    try {
      const payload = { title: draft.title, summary: draft.summary || null, structuredContent: parseContent() }
      const updated = protocol ? await protocolApi.updateProtocolDraft(experimentId, draftVersion.id, payload) : await protocolApi.createResearchProtocol(experimentId, payload)
      if (protocol) setProtocol(current => ({ ...current, versions: current.versions.map(item => item.id === updated.id ? updated : item) }))
      else setProtocol(updated)
      setMessage(protocol ? 'Borrador actualizado.' : 'Protocolo creado con su primera versión en borrador.')
    } catch (requestError) { setError(errorText(requestError)) }
    finally { setSaving(false) }
  }

  const freeze = async () => {
    if (!window.confirm('Al congelar esta versión dejará de ser editable. ¿Continuar?')) return
    setSaving(true); setError(''); setMessage('')
    try {
      const frozen = await protocolApi.freezeProtocolVersion(experimentId, draftVersion.id)
      setProtocol(current => ({ ...current, versions: current.versions.map(item => item.id === frozen.id ? frozen : item) }))
      setMessage(`Versión ${frozen.versionNumber} congelada. Los cambios posteriores requieren una enmienda.`)
    } catch (requestError) { setError(errorText(requestError)) }
    finally { setSaving(false) }
  }

  const createAmendment = async () => {
    if (!amendmentReason.trim()) return
    setSaving(true); setError(''); setMessage('')
    try {
      const created = await protocolApi.createProtocolAmendment(experimentId, { baseVersionId: latestFrozen.id, reason: amendmentReason, title: latestFrozen.title, summary: latestFrozen.summary, structuredContent: latestFrozen.structuredContent || {} })
      setProtocol(current => ({ ...current, versions: [created, ...current.versions] }))
      setAmendmentReason(''); setMessage(`Enmienda v${created.versionNumber} abierta como borrador.`)
    } catch (requestError) { setError(errorText(requestError)) }
    finally { setSaving(false) }
  }

  if (loading) return <div className={common.emptyState}>Cargando protocolo...</div>
  return <div className={styles.layout}>
    <div>
      <section className={styles.panel}>
        <div className={styles.title}>{protocol ? `Editar borrador v${draftVersion?.versionNumber || ''}` : 'Crear protocolo'}</div>
        <div className={styles.description}>El borrador puede evolucionar. Al congelarlo queda inmutable y cualquier cambio posterior se documenta como enmienda.</div>
        {draftVersion || !protocol ? <form className={styles.form} onSubmit={save} style={{ marginTop: 16 }}>
          <div className={common.formGroup}><label className={common.formLabel}>Título</label><input aria-label="Título" className={common.formInput} required maxLength={500} value={draft.title} onChange={event => setDraft(current => ({ ...current, title: event.target.value }))} /></div>
          <div className={common.formGroup}><label className={common.formLabel}>Resumen</label><textarea aria-label="Resumen" className={`${common.formInput} ${styles.textarea}`} maxLength={5000} value={draft.summary} onChange={event => setDraft(current => ({ ...current, summary: event.target.value }))} /></div>
          <div className={common.formGroup}><label className={common.formLabel}>Contenido estructurado (JSON)</label><textarea aria-label="Contenido estructurado (JSON)" className={`${common.formInput} ${styles.consentTextarea}`} spellCheck="false" value={draft.structuredContent} onChange={event => setDraft(current => ({ ...current, structuredContent: event.target.value }))} /></div>
          <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}><button className={`${common.topbarBtn} ${common.topbarBtnPrimary}`} disabled={saving}>{saving ? 'Guardando...' : 'Guardar borrador'}</button>{draftVersion && <button type="button" className={`${common.topbarBtn} ${common.topbarBtnSuccess}`} disabled={saving} onClick={freeze}>Congelar versión</button>}</div>
        </form> : <div className={styles.notice} style={{ marginTop: 16 }}>No hay un borrador abierto. Crea una enmienda desde la última versión congelada.</div>}
      </section>
      {latestFrozen && !draftVersion && <section className={styles.panel} style={{ marginTop: 16 }}><div className={styles.title}>Crear enmienda</div><div className={styles.description}>Parte de la v{latestFrozen.versionNumber}; el motivo queda unido permanentemente a la nueva versión.</div><div className={common.formGroup} style={{ marginTop: 14 }}><label className={common.formLabel}>Motivo de la enmienda</label><textarea className={`${common.formInput} ${styles.textarea}`} required maxLength={2000} value={amendmentReason} onChange={event => setAmendmentReason(event.target.value)} /></div><button className={`${common.topbarBtn} ${common.topbarBtnPrimary}`} disabled={saving || !amendmentReason.trim()} onClick={createAmendment}>Abrir enmienda</button></section>}
      {message && <div className={styles.success} style={{ marginTop: 14 }}>{message}</div>}{error && <div className={styles.error} style={{ marginTop: 14 }}>{error}</div>}
    </div>
    <aside className={styles.panel}><div className={styles.title}>Historial del protocolo</div><div className={styles.description}>Planificado y enmiendas se conservan sin reinterpretar el pasado.</div><div className={styles.history} style={{ marginTop: 12 }}>{!versions.length && <div className={styles.description}>Todavía no existe un protocolo.</div>}{versions.map(version => <article className={styles.version} key={version.id}><div className={styles.versionTop}><div className={styles.versionTitle}>v{version.versionNumber} · {version.title}</div><span className={`${styles.badge} ${version.status === 'DRAFT' ? styles.badgePending : ''}`}>{version.status}</span></div><div className={styles.versionMeta}>Creada {formatDate(version.createdAt)}{version.frozenAt ? ` · congelada ${formatDate(version.frozenAt)}` : ''}</div>{version.baseVersionId && <div className={styles.versionMeta}>Enmienda basada en versión #{version.baseVersionId}</div>}{version.amendmentReason && <div className={styles.versionMeta}>Motivo: {version.amendmentReason}</div>}{version.summary && <details className={styles.versionMeta}><summary>Ver resumen</summary><div style={{ whiteSpace: 'pre-wrap', marginTop: 8 }}>{version.summary}</div></details>}</article>)}</div></aside>
  </div>
}
