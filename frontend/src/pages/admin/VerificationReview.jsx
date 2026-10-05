import { useState, useEffect, useCallback } from 'react'
import Sidebar from '../../components/layout/Sidebar'
import * as adminApi from '../../api/adminVerification'
import { STATUS_LABELS } from '../researcher/verificationStatus'
import styles from '../researcher/Organizations.module.css'

// Revisión de solicitudes de verificación de entidades (rol ADMIN de Epistelaris).
//
// Antes de aprobar conviene comprobar, como mínimo: que el documento está firmado por alguien con
// autoridad en la entidad (no por la propia persona solicitante), que el correo institucional
// confirmado coincide con el de la carta y, en caso de duda, contactar con la entidad por un canal
// propio (teléfono o correo publicados en su web), nunca por los datos que aporta la solicitud.

const TABS = ['UNDER_REVIEW', 'APPROVED', 'AWAITING_REQUIREMENTS', 'REJECTED', 'REVOKED']

const formatDate = (value) => (value ? new Date(value).toLocaleString('es-ES') : '—')

function ReviewCard({ request, onDone }) {
  const [note, setNote] = useState('')
  const [revokeApprovals, setRevokeApprovals] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const run = async (action) => {
    setBusy(true)
    setError('')
    try {
      await action()
      onDone()
    } catch (err) {
      setError(err.message || 'No se pudo completar la acción')
    } finally {
      setBusy(false)
    }
  }

  const requireNote = (action) => {
    if (!note.trim()) {
      setError('Indica el motivo: se enviará a la persona solicitante')
      return
    }
    run(action)
  }

  return (
    <div className={styles.requestCard}>
      <div className={styles.requestHeader}>
        <div className={styles.orgInfo}>
          <div className={styles.orgName}>{request.organizationName}</div>
          <div className={styles.orgMeta}>
            {request.organizationWebsite || 'Sin sitio web'}
            {request.organizationVerified ? ' · Organización verificada' : ' · Alta manual, sin verificar'}
          </div>
        </div>
        <span className={`${styles.badge} ${request.status === 'APPROVED' ? styles.badgeVerified : styles.badgePending}`}>
          {STATUS_LABELS[request.status] || request.status}
        </span>
      </div>

      <dl className={styles.detailList}>
        <dt>Solicitante</dt>
        <dd>{request.applicantName || '—'} · cuenta {request.applicantAccountEmail}</dd>
        <dt>Correo institucional</dt>
        <dd>{request.institutionalEmail} {request.emailVerifiedAt ? `(confirmado ${formatDate(request.emailVerifiedAt)})` : '(sin confirmar)'}</dd>
        <dt>Cargo</dt>
        <dd>{request.position}{request.department ? ` · ${request.department}` : ''}</dd>
        <dt>Justificación</dt>
        <dd>{request.justification}</dd>
        {request.profileUrl && (
          <>
            <dt>Ficha en la web</dt>
            <dd><a href={request.profileUrl} target="_blank" rel="noopener noreferrer">{request.profileUrl}</a></dd>
          </>
        )}
        <dt>Documento firmado</dt>
        <dd>
          {request.documentUploadedAt ? (
            <>
              <button type="button" className={styles.linkButton}
                onClick={() => adminApi.downloadVerificationDocument(request).catch((e) => setError(e.message))}>
                {request.documentFilename}
              </button>
              <div className={styles.orgMeta}>SHA-256 {request.documentSha256}</div>
            </>
          ) : 'Sin documento'}
        </dd>
        <dt>Fechas</dt>
        <dd>
          Creada {formatDate(request.createdAt)}
          {request.submittedAt && ` · enviada a revisión ${formatDate(request.submittedAt)}`}
          {request.reviewedAt && ` · revisada ${formatDate(request.reviewedAt)} por ${request.reviewedByEmail}`}
          {request.revokedAt && ` · revocada ${formatDate(request.revokedAt)}`}
        </dd>
        {request.reviewNote && (<><dt>Nota de revisión</dt><dd>{request.reviewNote}</dd></>)}
        {request.revokeReason && (<><dt>Motivo de la revocación</dt><dd>{request.revokeReason}</dd></>)}
      </dl>

      {['UNDER_REVIEW', 'AWAITING_REQUIREMENTS', 'APPROVED'].includes(request.status) && (
        <div className={styles.field}>
          <label htmlFor={`note-${request.id}`}>
            {request.status === 'APPROVED' ? 'Motivo de la revocación' : 'Nota para la persona solicitante'}
          </label>
          <textarea id={`note-${request.id}`} rows={2} maxLength={2000} value={note}
            onChange={(e) => setNote(e.target.value)} />
        </div>
      )}

      {error && <p className={styles.fieldError}>{error}</p>}

      <div className={styles.modalActions}>
        {request.status === 'UNDER_REVIEW' && (
          <>
            <button className={styles.btnGhost} disabled={busy}
              onClick={() => requireNote(() => adminApi.rejectVerificationRequest(request.id, note.trim()))}>
              Rechazar
            </button>
            <button className={styles.btnPrimary} disabled={busy}
              onClick={() => {
                if (window.confirm(`¿Aprobar a ${request.applicantAccountEmail} como representante de ${request.organizationName}?`)) {
                  run(() => adminApi.approveVerificationRequest(request.id, note.trim()))
                }
              }}>
              Aprobar
            </button>
          </>
        )}
        {request.status === 'AWAITING_REQUIREMENTS' && (
          <button className={styles.btnGhost} disabled={busy}
            onClick={() => requireNote(() => adminApi.rejectVerificationRequest(request.id, note.trim()))}>
            Rechazar
          </button>
        )}
        {request.status === 'APPROVED' && (
          <>
            <label className={styles.checkboxLabel}>
              <input type="checkbox" checked={revokeApprovals} onChange={(e) => setRevokeApprovals(e.target.checked)} />
              Anular también las afiliaciones que aprobó (suplantación)
            </label>
            <button className={styles.btnGhost} disabled={busy}
              onClick={() => requireNote(() => adminApi.revokeRepresentative(request.id, note.trim(), revokeApprovals))}>
              Revocar autorización
            </button>
          </>
        )}
      </div>
    </div>
  )
}

export default function VerificationReview() {
  const [tab, setTab] = useState('UNDER_REVIEW')
  const [requests, setRequests] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = useCallback(async (status) => {
    setLoading(true)
    setError('')
    try {
      setRequests(await adminApi.getVerificationRequests(status) || [])
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las solicitudes')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { load(tab) }, [tab, load])

  return (
    <div className={styles.container}>
      <Sidebar />
      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Verificación de entidades</div>
        </div>
        <div className={styles.pageContent}>
          <div className={styles.tabs} role="tablist">
            {TABS.map((status) => (
              <button key={status} role="tab" aria-selected={tab === status}
                className={`${styles.tab} ${tab === status ? styles.tabActive : ''}`}
                onClick={() => setTab(status)}>
                {STATUS_LABELS[status]}
              </button>
            ))}
          </div>

          {error && <p className={styles.fieldError}>{error}</p>}
          {loading ? (
            <div className={styles.emptyState}>Cargando...</div>
          ) : requests.length === 0 ? (
            <div className={styles.emptyState}>No hay solicitudes en este estado.</div>
          ) : (
            requests.map((r) => <ReviewCard key={r.id} request={r} onDone={() => load(tab)} />)
          )}
        </div>
      </div>
    </div>
  )
}
