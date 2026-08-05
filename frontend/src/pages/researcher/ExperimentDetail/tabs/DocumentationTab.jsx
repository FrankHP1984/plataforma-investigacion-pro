import { useEffect, useMemo, useState } from 'react'
import * as documentationApi from '../../../../api/researchDocumentation'
import * as protocolApi from '../../../../api/researchProtocol'
import common from '../ExperimentDetail.module.css'
import styles from './DocumentationTab.module.css'

const emptyIdentification = {
  protocolIdentifier: '', acronym: '', publicTitle: '', scientificTitle: '', briefSummary: '',
}

const emptyConsent = {
  protocolVersionId: '', title: 'Consentimiento informado', content: '', changeReason: '', requiresReconsent: false,
}

const formatDate = value => value
  ? new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
  : 'Sin fecha'

export default function DocumentationTab({ detail }) {
  const { exp } = detail
  const editableIdentification = exp.status === 'DRAFT'
  const canPublishConsent = exp.status !== 'FINISHED'
  const [identification, setIdentification] = useState(null)
  const [identificationForm, setIdentificationForm] = useState(emptyIdentification)
  const [versions, setVersions] = useState([])
  const [coverage, setCoverage] = useState(null)
  const [withdrawals, setWithdrawals] = useState([])
  const [protocolVersions, setProtocolVersions] = useState([])
  const [consentForm, setConsentForm] = useState(emptyConsent)
  const [loading, setLoading] = useState(true)
  const [savingIdentification, setSavingIdentification] = useState(false)
  const [publishingConsent, setPublishingConsent] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([
      documentationApi.getIdentification(exp.id),
      documentationApi.getConsentVersions(exp.id),
      documentationApi.getConsentCoverage(exp.id),
      documentationApi.getConsentWithdrawals(exp.id),
      protocolApi.getResearchProtocol(exp.id).catch(requestError => {
        if (requestError.status === 404 || requestError.response?.status === 404) return null
        throw requestError
      }),
    ]).then(([identificationData, versionData, coverageData, withdrawalData, protocolData]) => {
      setIdentification(identificationData)
      setIdentificationForm({
        protocolIdentifier: identificationData.protocolIdentifier || '',
        acronym: identificationData.acronym || '',
        publicTitle: identificationData.publicTitle || exp.title || '',
        scientificTitle: identificationData.scientificTitle || '',
        briefSummary: identificationData.briefSummary || exp.description || '',
      })
      setVersions(versionData || [])
      setCoverage(coverageData)
      setWithdrawals(withdrawalData || [])
      const frozen = (protocolData?.versions || []).filter(version => version.status === 'FROZEN')
      setProtocolVersions(frozen)
      setConsentForm(current => ({ ...current, protocolVersionId: frozen[0]?.id || '' }))
    }).catch(requestError => {
      setError(requestError.message || 'No se pudo cargar la documentación metodológica.')
    }).finally(() => setLoading(false))
  }, [exp.id, exp.title, exp.description])

  const currentVersion = versions.find(version => version.status === 'CURRENT') || null
  const acceptedCurrent = coverage?.acceptedCurrentVersion || 0
  const pendingCurrent = coverage?.pendingCurrentVersion || 0
  const missingFields = identification?.missingFields || []
  const statusLabel = identification?.structurallyComplete ? 'Completa' : `${missingFields.length} pendiente${missingFields.length === 1 ? '' : 's'}`

  const canPublish = useMemo(() => canPublishConsent && consentForm.title.trim()
    && consentForm.content.trim()
    && consentForm.protocolVersionId
    && (!currentVersion || consentForm.changeReason.trim()), [canPublishConsent, consentForm, currentVersion])

  const setIdentificationField = (field, value) =>
    setIdentificationForm(current => ({ ...current, [field]: value }))

  const saveIdentification = async event => {
    event.preventDefault()
    setSavingIdentification(true); setMessage(''); setError('')
    try {
      const updated = await documentationApi.updateIdentification(exp.id, identificationForm)
      setIdentification(updated)
      setMessage('Identificación estructurada guardada.')
    } catch (requestError) {
      setError(requestError.message || 'No se pudo guardar la identificación.')
    } finally { setSavingIdentification(false) }
  }

  const publishConsent = async event => {
    event.preventDefault()
    setPublishingConsent(true); setMessage(''); setError('')
    try {
      const published = await documentationApi.publishConsentVersion(exp.id, consentForm)
      setVersions(current => [published, ...current.map(version => (
        version.status === 'CURRENT' ? { ...version, status: 'SUPERSEDED' } : version
      ))])
      setCoverage(current => current ? {
        ...current,
        currentVersionId: published.id,
        currentVersionNumber: published.versionNumber,
        currentVersionRequiresReconsent: published.requiresReconsent,
        acceptedCurrentVersion: 0,
        pendingCurrentVersion: current.totalEnrollments,
        enrollments: current.enrollments.map(enrollment => ({ ...enrollment, currentVersionAccepted: false })),
      } : current)
      setConsentForm({ ...emptyConsent, protocolVersionId: consentForm.protocolVersionId, title: consentForm.title })
      setMessage(`Consentimiento v${published.versionNumber} publicado y protegido contra sobrescritura.`)
    } catch (requestError) {
      setError(requestError.message || 'No se pudo publicar el consentimiento.')
    } finally { setPublishingConsent(false) }
  }

  if (loading) return <div className={common.emptyState}>Cargando documentación metodológica...</div>

  return (
    <div className={styles.layout}>
      <div>
        <section className={styles.panel}>
          <div className={styles.headingRow}>
            <div>
              <div className={styles.title}>Identificación del estudio</div>
              <div className={styles.description}>Separa el nombre visible de la descripción científica utilizada como evidencia metodológica.</div>
            </div>
            <span className={`${styles.badge} ${!identification?.structurallyComplete ? styles.badgePending : ''}`}>{statusLabel}</span>
          </div>

          <form className={styles.form} onSubmit={saveIdentification}>
            <div className={styles.twoColumns}>
              <div className={common.formGroup}>
                <label className={common.formLabel}>Identificador del protocolo <span className={common.opt}>(opcional)</span></label>
                <input aria-label="Identificador del protocolo" className={common.formInput} maxLength={100} disabled={!editableIdentification}
                  value={identificationForm.protocolIdentifier} onChange={event => setIdentificationField('protocolIdentifier', event.target.value)} />
              </div>
              <div className={common.formGroup}>
                <label className={common.formLabel}>Acrónimo <span className={common.opt}>(opcional)</span></label>
                <input aria-label="Acrónimo" className={common.formInput} maxLength={40} disabled={!editableIdentification}
                  value={identificationForm.acronym} onChange={event => setIdentificationField('acronym', event.target.value)} />
              </div>
            </div>
            <div className={common.formGroup}>
              <label className={common.formLabel}>Título público</label>
              <input aria-label="Título público" className={common.formInput} required maxLength={500} disabled={!editableIdentification}
                value={identificationForm.publicTitle} onChange={event => setIdentificationField('publicTitle', event.target.value)} />
            </div>
            <div className={common.formGroup}>
              <label className={common.formLabel}>Título científico</label>
              <textarea aria-label="Título científico" className={`${common.formInput} ${styles.textarea}`} required maxLength={500} disabled={!editableIdentification}
                value={identificationForm.scientificTitle} onChange={event => setIdentificationField('scientificTitle', event.target.value)} />
            </div>
            <div className={common.formGroup}>
              <label className={common.formLabel}>Resumen breve</label>
              <textarea aria-label="Resumen breve" className={`${common.formInput} ${styles.textarea}`} required maxLength={5000} disabled={!editableIdentification}
                value={identificationForm.briefSummary} onChange={event => setIdentificationField('briefSummary', event.target.value)} />
            </div>
            {editableIdentification
              ? <button className={`${common.topbarBtn} ${common.topbarBtnPrimary}`} disabled={savingIdentification}>{savingIdentification ? 'Guardando...' : 'Guardar identificación'}</button>
              : <div className={styles.notice}>La identificación queda bloqueada fuera de borrador. Los cambios posteriores se incorporarán mediante el futuro sistema de enmiendas.</div>}
          </form>
        </section>

        <section className={styles.panel}>
          <div className={styles.headingRow}>
            <div>
              <div className={styles.title}>{currentVersion ? 'Publicar nueva versión' : 'Publicar consentimiento inicial'}</div>
              <div className={styles.description}>Cada publicación es inmutable. Una corrección crea otra versión y conserva la anterior.</div>
            </div>
          </div>
          <form className={styles.form} onSubmit={publishConsent}>
            <div className={common.formGroup}>
              <label className={common.formLabel}>Versión congelada del protocolo</label>
              <select aria-label="Versión congelada del protocolo" className={common.formInput} required
                value={consentForm.protocolVersionId} onChange={event => setConsentForm(current => ({ ...current, protocolVersionId: Number(event.target.value) }))}>
                <option value="">Selecciona la versión que rige este documento</option>
                {protocolVersions.map(version => <option key={version.id} value={version.id}>v{version.versionNumber} · {version.title}</option>)}
              </select>
            </div>
            {!protocolVersions.length && <div className={styles.notice}>Antes de publicar, crea y congela una versión del protocolo.</div>}
            <div className={common.formGroup}>
              <label className={common.formLabel}>Título del documento</label>
              <input aria-label="Título del documento" className={common.formInput} required maxLength={255} value={consentForm.title}
                onChange={event => setConsentForm(current => ({ ...current, title: event.target.value }))} />
            </div>
            <div className={common.formGroup}>
              <label className={common.formLabel}>Contenido íntegro</label>
              <textarea aria-label="Contenido íntegro" className={`${common.formInput} ${styles.consentTextarea}`} required maxLength={20000}
                value={consentForm.content} onChange={event => setConsentForm(current => ({ ...current, content: event.target.value }))} />
            </div>
            {currentVersion && <>
              <div className={common.formGroup}>
                <label className={common.formLabel}>Motivo del cambio</label>
                <textarea aria-label="Motivo del cambio" className={`${common.formInput} ${styles.textarea}`} required maxLength={1000}
                  value={consentForm.changeReason} onChange={event => setConsentForm(current => ({ ...current, changeReason: event.target.value }))} />
              </div>
              <label className={common.formLabel}>
                <input aria-label="Exigir reconsentimiento" type="checkbox" checked={consentForm.requiresReconsent}
                  onChange={event => setConsentForm(current => ({ ...current, requiresReconsent: event.target.checked }))} />{' '}
                Exigir que los participantes ya inscritos acepten esta versión
              </label>
            </>}
            <button className={`${common.topbarBtn} ${common.topbarBtnSuccess}`} disabled={publishingConsent || !canPublish}>
              {publishingConsent ? 'Publicando...' : 'Publicar versión inmutable'}
            </button>
          </form>
          {!canPublishConsent && <div className={styles.notice}>El estudio está finalizado: su historial se conserva, pero ya no admite nuevas versiones.</div>}
          <div className={styles.notice}>Publicar un consentimiento no acredita su aprobación ética ni convierte Epistelaris en un sistema regulado de firma electrónica.</div>
        </section>
        {message && <div className={styles.success} style={{ marginTop: 14 }}>{message}</div>}
        {error && <div className={styles.error} style={{ marginTop: 14 }}>{error}</div>}
      </div>

      <aside className={styles.panel}>
        <div className={styles.headingRow}>
          <div>
            <div className={styles.title}>Cobertura del consentimiento</div>
            <div className={styles.description}>Aceptaciones vinculadas a la versión vigente.</div>
          </div>
        </div>
        <div className={styles.statusGrid}>
          <div className={styles.metric}><div className={styles.metricValue}>{coverage?.totalEnrollments || 0}</div><div className={styles.metricLabel}>Inscripciones</div></div>
          <div className={styles.metric}><div className={styles.metricValue}>{acceptedCurrent}</div><div className={styles.metricLabel}>Aceptaron vigente</div></div>
          <div className={styles.metric}><div className={styles.metricValue}>{pendingCurrent}</div><div className={styles.metricLabel}>Sin evidencia vigente</div></div>
        </div>

        {pendingCurrent > 0 && <div className={styles.notice}>
          <strong>Pendientes de la versión vigente</strong>
          {(coverage?.enrollments || []).filter(enrollment => !enrollment.currentVersionAccepted).map(enrollment => (
            <div key={enrollment.enrollmentId} style={{ marginTop: 6 }}>
              {enrollment.participantName} · participante #{enrollment.participantId} · inscripción #{enrollment.enrollmentId}
              {enrollment.acceptedVersionNumber ? ` · aceptó v${enrollment.acceptedVersionNumber}` : ' · sin aceptación registrada'}
            </div>
          ))}
        </div>}

        <div className={styles.title}>Historial de versiones</div>
        <div className={styles.history} style={{ marginTop: 12 }}>
          {versions.length === 0 && <div className={styles.description}>Todavía no se ha publicado ningún consentimiento.</div>}
          {versions.map(version => <article className={styles.version} key={version.id}>
            <div className={styles.versionTop}>
              <div className={styles.versionTitle}>v{version.versionNumber} · {version.title}</div>
              <span className={`${styles.badge} ${version.status !== 'CURRENT' ? styles.badgePending : ''}`}>{version.status === 'CURRENT' ? 'Vigente' : 'Sustituida'}</span>
            </div>
            <div className={styles.versionMeta}>Publicada {formatDate(version.publishedAt)} · {version.acceptanceCount} aceptación{version.acceptanceCount === 1 ? '' : 'es'}</div>
            {version.changeReason && <div className={styles.versionMeta}>Motivo: {version.changeReason}</div>}
            {version.requiresReconsent && <div className={styles.versionMeta}>Requiere reconsentimiento.</div>}
            {version.protocolVersionId
              ? <div className={styles.versionMeta}>Protocolo: v{version.protocolVersionNumber} · {version.protocolVersionTitle}</div>
              : <div className={styles.versionMeta}>Registro legacy sin vinculación de protocolo demostrable.</div>}
            <div className={`${styles.versionMeta} ${styles.digest}`}>SHA-256: {version.contentSha256}</div>
            <details className={styles.versionMeta}><summary>Ver documento</summary><div style={{ whiteSpace: 'pre-wrap', marginTop: 8 }}>{version.content}</div></details>
          </article>)}
        </div>

        <div className={styles.title} style={{ marginTop: 22 }}>Retiradas del consentimiento</div>
        <div className={styles.description}>Declaraciones inmutables. Requieren revisión humana o legal y no provocan el borrado automático de respuestas.</div>
        <div className={styles.history} style={{ marginTop: 12 }}>
          {withdrawals.length === 0 && <div className={styles.description}>No hay retiradas registradas.</div>}
          {withdrawals.map(withdrawal => <article className={styles.version} key={withdrawal.id}>
            <div className={styles.versionTop}>
              <div className={styles.versionTitle}>Inscripción #{withdrawal.enrollmentId} · consentimiento v{withdrawal.consentVersionNumber}</div>
              <span className={`${styles.badge} ${styles.badgePending}`}>Revisión requerida</span>
            </div>
            <div className={styles.versionMeta}>{formatDate(withdrawal.withdrawnAt)} · {withdrawal.dataDispositionDeclaration}</div>
            {withdrawal.reason && <div className={styles.versionMeta}>Motivo declarado: {withdrawal.reason}</div>}
            <div className={styles.versionMeta}>{withdrawal.notice}</div>
          </article>)}
        </div>
      </aside>
    </div>
  )
}
