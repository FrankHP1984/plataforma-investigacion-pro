import { useEffect, useState } from 'react'
import * as ethicsApi from '../../../../api/ethicsReviews'
import * as protocolApi from '../../../../api/researchProtocol'
import common from '../ExperimentDetail.module.css'
import styles from './EthicsTab.module.css'

const labels = {
  NOT_REQUIRED_JUSTIFIED: 'No requerida (justificado)', PENDING: 'Pendiente',
  APPROVED: 'Aprobada', APPROVED_WITH_CONDITIONS: 'Aprobada con condiciones',
  REJECTED: 'Rechazada', EXPIRED: 'Caducada',
}

const emptyForm = {
  protocolVersionId: '', status: 'PENDING', reviewBody: '', externalReference: '', submittedOn: '',
  decisionOn: '', expiresOn: '', approvedConsentVersionNumber: '',
  justification: '', notes: '', evidenceReference: '',
}

const compact = form => Object.fromEntries(Object.entries(form)
  .filter(([, value]) => value !== '' && value !== null)
  .map(([key, value]) => [key, ['approvedConsentVersionNumber', 'protocolVersionId'].includes(key) ? Number(value) : value]))

export default function EthicsTab({ detail }) {
  const experimentId = detail.exp.id
  const [records, setRecords] = useState([])
  const [protocolVersions, setProtocolVersions] = useState([])
  const [form, setForm] = useState(emptyForm)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')

  useEffect(() => {
    Promise.all([
      ethicsApi.getEthicsReviews(experimentId),
      protocolApi.getResearchProtocol(experimentId).catch(err =>
        err.status === 404 || err.response?.status === 404 ? null : Promise.reject(err)),
    ]).then(([reviewRecords, protocol]) => {
      setRecords(reviewRecords)
      const frozen = (protocol?.versions || []).filter(version => version.status === 'FROZEN')
      setProtocolVersions(frozen)
      setForm(current => ({ ...current, protocolVersionId: frozen[0]?.id || '' }))
    })
      .catch(err => setError(err.message || 'No se pudo cargar la revisión ética.'))
      .finally(() => setLoading(false))
  }, [experimentId])

  const set = (key, value) => setForm(current => ({ ...current, [key]: value }))
  const decided = !['PENDING', 'NOT_REQUIRED_JUSTIFIED'].includes(form.status)
  const approved = ['APPROVED', 'APPROVED_WITH_CONDITIONS'].includes(form.status)

  const submit = async event => {
    event.preventDefault(); setSaving(true); setError(''); setMessage('')
    try {
      const created = await ethicsApi.recordEthicsReview(experimentId, compact(form))
      setRecords(current => [created, ...current]); setForm({ ...emptyForm, protocolVersionId: form.protocolVersionId })
      setMessage('Evidencia de revisión ética registrada.')
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'No se pudo registrar la evidencia.')
    } finally { setSaving(false) }
  }

  if (loading) return <div className={common.emptyState}>Cargando revisión ética...</div>

  return <div className={styles.layout}>
    <section className={styles.panel}>
      <h3>Registrar evidencia externa</h3>
      <p className={styles.disclaimer}>Epistelaris registra la decisión declarada y su referencia documental. No solicita, concede ni certifica aprobación ética.</p>
      {error && <div className={styles.error}>{error}</div>}
      {message && <div className={styles.success}>{message}</div>}
      <form className={styles.form} onSubmit={submit}>
        <div className={common.formGroup}><label className={common.formLabel}>Versión congelada del protocolo {form.status === 'PENDING' ? '(opcional)' : ''}</label>
          <select className={common.formInput} required={form.status !== 'PENDING'} value={form.protocolVersionId} onChange={event => set('protocolVersionId', event.target.value)}>
            <option value="">Sin vincular {form.status === 'PENDING' ? 'todavía' : ''}</option>
            {protocolVersions.map(version => <option key={version.id} value={version.id}>v{version.versionNumber} · {version.title}</option>)}
          </select>
        </div>
        <div className={common.formGroup}><label className={common.formLabel}>Estado</label>
          <select className={common.formInput} value={form.status} onChange={event => set('status', event.target.value)}>
            {Object.entries(labels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </div>
        {form.status !== 'NOT_REQUIRED_JUSTIFIED' && <div className={common.formGroup}>
          <label className={common.formLabel}>Organismo o comité</label>
          <input className={common.formInput} required maxLength={500} value={form.reviewBody} onChange={event => set('reviewBody', event.target.value)} />
        </div>}
        <div className={styles.columns}>
          {form.status === 'PENDING' && <DateField label="Fecha de envío" value={form.submittedOn} onChange={value => set('submittedOn', value)} required pastOnly />}
          {decided && <DateField label="Fecha de decisión" value={form.decisionOn} onChange={value => set('decisionOn', value)} required pastOnly />}
          {(approved || form.status === 'EXPIRED') && <DateField label="Caducidad" value={form.expiresOn} onChange={value => set('expiresOn', value)} required={form.status === 'EXPIRED'} />}
        </div>
        {decided && <>
          <div className={common.formGroup}><label className={common.formLabel}>Referencia externa</label>
            <input className={common.formInput} required maxLength={255} value={form.externalReference} onChange={event => set('externalReference', event.target.value)} />
          </div>
          <div className={common.formGroup}><label className={common.formLabel}>URI o referencia documental</label>
            <input className={common.formInput} required maxLength={2000} value={form.evidenceReference} onChange={event => set('evidenceReference', event.target.value)} />
          </div>
        </>}
        {approved && <div className={common.formGroup}><label className={common.formLabel}>Versión de consentimiento aprobada <span className={common.opt}>(opcional)</span></label>
          <input className={common.formInput} type="number" min="1" value={form.approvedConsentVersionNumber} onChange={event => set('approvedConsentVersionNumber', event.target.value)} />
        </div>}
        <div className={common.formGroup}><label className={common.formLabel}>Justificación {form.status === 'NOT_REQUIRED_JUSTIFIED' ? '' : '(opcional)'}</label>
          <textarea className={`${common.formInput} ${styles.textarea}`} required={form.status === 'NOT_REQUIRED_JUSTIFIED'} maxLength={4000} value={form.justification} onChange={event => set('justification', event.target.value)} />
        </div>
        <div className={common.formGroup}><label className={common.formLabel}>Notas y condiciones <span className={common.opt}>(opcional)</span></label>
          <textarea className={`${common.formInput} ${styles.textarea}`} maxLength={4000} value={form.notes} onChange={event => set('notes', event.target.value)} />
        </div>
        <button className={`${common.topbarBtn} ${common.topbarBtnPrimary}`} disabled={saving}>{saving ? 'Registrando...' : 'Registrar evidencia'}</button>
      </form>
    </section>
    <section className={styles.panel}>
      <h3>Historial inmutable</h3>
      {!records.length && <p className={styles.muted}>Todavía no hay evidencia registrada.</p>}
      <div className={styles.history}>{records.map(record => <article className={styles.record} key={record.id}>
        <div className={styles.recordTop}><strong>{labels[record.status] || record.status}</strong><span>{record.recordedAt ? new Date(record.recordedAt).toLocaleString('es-ES') : ''}</span></div>
        {record.reviewBody && <p>{record.reviewBody}</p>}
        {record.externalReference && <p>Referencia: {record.externalReference}</p>}
        {record.evidenceReference && <p className={styles.reference}>Evidencia: {record.evidenceReference}</p>}
        {record.decisionOn && <p>Decisión: {record.decisionOn}{record.expiresOn ? ` · Caduca: ${record.expiresOn}` : ''}</p>}
        {record.approvedConsentVersionNumber && <p>Consentimiento aprobado: v{record.approvedConsentVersionNumber}</p>}
        {record.protocolVersionId
          ? <p>Protocolo: v{record.protocolVersionNumber} · {record.protocolVersionTitle}</p>
          : <p>Sin vinculación de protocolo {record.status === 'PENDING' ? '(pendiente)' : '(registro legacy)'}</p>}
        {(record.justification || record.notes) && <p>{record.justification || record.notes}</p>}
      </article>)}</div>
    </section>
  </div>
}

function DateField({ label, value, onChange, required = false, pastOnly = false }) {
  return <div className={common.formGroup}><label className={common.formLabel}>{label}</label>
    <input className={common.formInput} type="date" required={required} value={value}
      max={pastOnly ? new Date().toISOString().slice(0, 10) : undefined} onChange={event => onChange(event.target.value)} />
  </div>
}
