import { useState } from 'react'
import * as verificationApi from '../../api/organizationVerification'
import { STATUS_LABELS } from './verificationStatus'
import styles from './Organizations.module.css'

// Verificación de entidades, lado del investigador. Ser representante verificado de una
// organización exige tres cosas: confirmar un correo del dominio institucional, adjuntar un
// documento firmado por la entidad y que Epistelaris lo apruebe a mano. Solo entonces se
// desbloquean el logo y la aprobación de afiliaciones, que es lo que muestra el sello
// "Entidad verificada" a los participantes.

const LETTER_TEMPLATE = `[Membrete de la entidad]

D./D.ª [nombre de quien firma], en calidad de [cargo de quien firma] de [nombre de la entidad],

CERTIFICA

Que D./D.ª [tu nombre], con correo institucional [tu correo institucional] y cargo de [tu cargo],
está autorizado/a para representar a [nombre de la entidad] en la plataforma Epistelaris, a los
efectos de aprobar la afiliación institucional de estudios de investigación y de gestionar la
imagen de la entidad (nombre y logotipo) en dicha plataforma.

Y para que así conste, firma la presente en [lugar], a [fecha].

[Firma y sello de la entidad]
`

const downloadLetterTemplate = () => {
  const url = URL.createObjectURL(new Blob([LETTER_TEMPLATE], { type: 'text/plain;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = 'modelo-carta-autorizacion-epistelaris.txt'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

const formatSize = (bytes) =>
  bytes == null ? '' : bytes < 1024 * 1024 ? `${Math.round(bytes / 1024)} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`

const domainOf = (website) =>
  website ? website.trim().toLowerCase().replace(/^https?:\/\//, '').replace(/^www\./, '').split(/[/:]/)[0] : null

// --- Modal: solicitar ser representante ---

const initialForm = { institutionalEmail: '', position: '', department: '', justification: '', profileUrl: '' }

export function VerificationRequestModal({ org, onClose, onCreated }) {
  const [form, setForm] = useState(initialForm)
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const domain = domainOf(org.website)

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value })

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!form.institutionalEmail.trim() || !form.position.trim() || !form.justification.trim()) {
      setError('El correo institucional, el cargo y la justificación son obligatorios')
      return
    }
    setSending(true)
    setError('')
    try {
      const created = await verificationApi.createVerificationRequest(org.id, {
        institutionalEmail: form.institutionalEmail.trim(),
        position: form.position.trim(),
        department: form.department.trim() || null,
        justification: form.justification.trim(),
        profileUrl: form.profileUrl.trim() || null,
      })
      onCreated(created)
    } catch (err) {
      setError(err.message || 'No se pudo crear la solicitud')
    } finally {
      setSending(false)
    }
  }

  return (
    <div className={styles.modalOverlay} onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`${styles.modal} ${styles.modalWide}`}>
        <h2 className={styles.modalTitle}>Ser representante verificado de {org.name}</h2>
        <p className={styles.modalSub}>
          Como representante podrás subir el logo de la entidad y aprobar la afiliación de los estudios,
          que mostrarán a sus participantes el sello <strong>Entidad verificada</strong>. Para ello necesitamos:
        </p>
        <ol className={styles.requirements}>
          <li>Un correo institucional{domain ? <> de <strong>@{domain}</strong></> : ''}: te enviaremos un código para confirmarlo.</li>
          <li>
            Un <strong>documento firmado por la entidad</strong> (PDF) que te autorice como representante ante
            Epistelaris. Debe firmarlo alguien con autoridad en la entidad, no tú mismo.{' '}
            <button type="button" className={styles.linkButton} onClick={downloadLetterTemplate}>
              Descargar modelo de carta
            </button>
          </li>
          <li>La revisión manual del equipo de Epistelaris.</li>
        </ol>

        {!domain ? (
          <>
            <p className={styles.fieldError}>
              Esta organización no tiene sitio web registrado, así que no podemos comprobar tu correo
              institucional. Escríbenos desde el formulario de contacto para verificarla.
            </p>
            <div className={styles.modalActions}>
              <button type="button" className={styles.btnGhost} onClick={onClose}>Cerrar</button>
            </div>
          </>
        ) : (
          <form onSubmit={handleSubmit}>
            <div className={styles.field}>
              <label htmlFor="ver-email">Correo institucional</label>
              <input id="ver-email" type="email" value={form.institutionalEmail} onChange={set('institutionalEmail')}
                placeholder={`nombre@${domain}`} />
            </div>
            <div className={styles.field}>
              <label htmlFor="ver-position">Cargo</label>
              <input id="ver-position" type="text" maxLength={200} value={form.position} onChange={set('position')}
                placeholder="Ej. Vicerrectora de Investigación" />
            </div>
            <div className={styles.field}>
              <label htmlFor="ver-department">Departamento o unidad (opcional)</label>
              <input id="ver-department" type="text" maxLength={200} value={form.department} onChange={set('department')} />
            </div>
            <div className={styles.field}>
              <label htmlFor="ver-justification">¿Por qué representas a esta entidad?</label>
              <textarea id="ver-justification" rows={3} maxLength={2000} value={form.justification}
                onChange={set('justification')} />
            </div>
            <div className={styles.field}>
              <label htmlFor="ver-profile">Tu ficha en la web de la entidad (opcional)</label>
              <input id="ver-profile" type="url" maxLength={500} value={form.profileUrl} onChange={set('profileUrl')}
                placeholder="https://..." />
            </div>
            {error && <p className={styles.fieldError}>{error}</p>}
            <div className={styles.modalActions}>
              <button type="button" className={styles.btnGhost} onClick={onClose}>Cancelar</button>
              <button type="submit" className={styles.btnPrimary} disabled={sending}>
                {sending ? 'Enviando...' : 'Enviar código a mi correo'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  )
}

// --- Mis solicitudes: completar los requisitos y seguir su estado ---

function RequestCard({ request, onChange }) {
  const [code, setCode] = useState('')
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState(null)

  const run = async (action, okMessage) => {
    setBusy(true)
    setMessage(null)
    try {
      const updated = await action()
      if (okMessage) setMessage({ ok: true, text: okMessage })
      onChange(updated)
    } catch (err) {
      setMessage({ ok: false, text: err.message || 'No se pudo completar la acción' })
    } finally {
      setBusy(false)
    }
  }

  const awaiting = request.status === 'AWAITING_REQUIREMENTS'
  const emailOk = Boolean(request.emailVerifiedAt)
  const documentOk = Boolean(request.documentUploadedAt)

  const handleFile = (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    if (file.type && file.type !== 'application/pdf') {
      setMessage({ ok: false, text: 'El documento firmado debe ser un PDF' })
      return
    }
    if (file.size > 5 * 1024 * 1024) {
      setMessage({ ok: false, text: 'El documento no puede superar los 5 MB' })
      return
    }
    run(() => verificationApi.uploadVerificationDocument(request.id, file), 'Documento adjuntado')
  }

  const handleWithdraw = () => {
    if (!window.confirm(`¿Retirar la solicitud para representar a ${request.organizationName}?`)) return
    run(async () => {
      await verificationApi.withdrawVerificationRequest(request.id)
      return { ...request, status: 'WITHDRAWN' }
    })
  }

  return (
    <div className={styles.requestCard}>
      <div className={styles.requestHeader}>
        <div className={styles.orgInfo}>
          <div className={styles.orgName}>{request.organizationName}</div>
          <div className={styles.orgMeta}>{request.position} · {request.institutionalEmail}</div>
        </div>
        <span className={`${styles.badge} ${request.status === 'APPROVED' ? styles.badgeVerified : styles.badgePending}`}>
          {STATUS_LABELS[request.status] || request.status}
        </span>
      </div>

      {awaiting && (
        <div className={styles.steps}>
          <div className={styles.step}>
            <span className={emailOk ? styles.stepDone : styles.stepTodo}>{emailOk ? '✓' : '1'}</span>
            <div className={styles.stepBody}>
              <div>Confirmar el correo institucional</div>
              {!emailOk && (
                <div className={styles.inlineForm}>
                  <input
                    aria-label="Código de confirmación"
                    inputMode="numeric"
                    maxLength={6}
                    placeholder="000000"
                    value={code}
                    onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))}
                  />
                  <button
                    className={styles.btnPrimary}
                    disabled={busy || code.length !== 6}
                    onClick={() => run(() => verificationApi.confirmVerificationEmail(request.id, code), 'Correo confirmado')}
                  >
                    Confirmar
                  </button>
                  <button
                    className={styles.btnGhost}
                    disabled={busy}
                    onClick={() => run(async () => {
                      const updated = await verificationApi.resendVerificationCode(request.id)
                      if (updated.emailSent === false) throw new Error('No se pudo enviar el correo. Inténtalo más tarde.')
                      return updated
                    }, `Código reenviado a ${request.institutionalEmail}`)}
                  >
                    Reenviar código
                  </button>
                </div>
              )}
            </div>
          </div>
          <div className={styles.step}>
            <span className={documentOk ? styles.stepDone : styles.stepTodo}>{documentOk ? '✓' : '2'}</span>
            <div className={styles.stepBody}>
              <div>
                Adjuntar el documento firmado por la entidad
                {documentOk && <span className={styles.orgMeta}> · {request.documentFilename} ({formatSize(request.documentSizeBytes)})</span>}
              </div>
              <div className={styles.inlineForm}>
                <label className={styles.btnGhost}>
                  {documentOk ? 'Sustituir PDF' : 'Subir PDF'}
                  <input type="file" accept="application/pdf" hidden disabled={busy} onChange={handleFile}
                    aria-label="Documento firmado" />
                </label>
                <button type="button" className={styles.linkButton} onClick={downloadLetterTemplate}>
                  Modelo de carta
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {request.status === 'UNDER_REVIEW' && (
        <p className={styles.orgMeta}>
          Correo confirmado y documento recibido. El equipo de Epistelaris revisará la solicitud y te avisará por correo.
        </p>
      )}
      {request.status === 'APPROVED' && (
        <p className={styles.orgMeta}>Ya eres representante verificado: puedes gestionar el logo de la entidad.</p>
      )}
      {(request.status === 'REJECTED' && request.reviewNote) && (
        <p className={styles.orgMeta}>Motivo: {request.reviewNote}</p>
      )}
      {(request.status === 'REVOKED' && request.revokeReason) && (
        <p className={styles.orgMeta}>Motivo: {request.revokeReason}</p>
      )}

      {message && (
        <p className={styles.orgMeta} style={{ color: message.ok ? 'var(--cyan)' : 'var(--danger)' }}>{message.text}</p>
      )}

      {(awaiting || request.status === 'UNDER_REVIEW') && (
        <div className={styles.requestFooter}>
          <button className={styles.btnGhost} disabled={busy} onClick={handleWithdraw}>Retirar solicitud</button>
        </div>
      )}
    </div>
  )
}

export function MyVerificationRequests({ requests, onChange }) {
  const visibles = requests.filter((r) => r.status !== 'WITHDRAWN')
  if (visibles.length === 0) return null
  return (
    <section className={styles.section}>
      <h2 className={styles.sectionTitle}>Mis solicitudes de verificación</h2>
      {visibles.map((r) => <RequestCard key={r.id} request={r} onChange={onChange} />)}
    </section>
  )
}

// --- Entidades que represento: gestionar su logo ---

function RepresentedOrganization({ org, onChange }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const logoUrl = verificationApi.organizationLogoUrl(org)

  const run = async (action) => {
    setBusy(true)
    setError('')
    try {
      onChange(await action())
    } catch (err) {
      setError(err.message || 'No se pudo actualizar el logo')
    } finally {
      setBusy(false)
    }
  }

  const handleFile = (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    if (!['image/png', 'image/jpeg', 'image/webp'].includes(file.type)) {
      setError('El logo debe ser una imagen PNG, JPG o WebP')
      return
    }
    if (file.size > 256 * 1024) {
      setError('El logo no puede superar los 256 KB')
      return
    }
    run(() => verificationApi.uploadOrganizationLogo(org.id, file))
  }

  return (
    <div className={styles.orgRow}>
      <div className={styles.logoBox}>
        {logoUrl ? <img src={logoUrl} alt={`Logo de ${org.name}`} /> : <span>Sin logo</span>}
      </div>
      <div className={styles.orgInfo}>
        <div className={styles.orgName}>{org.name}</div>
        <div className={styles.orgMeta}>PNG, JPG o WebP · máximo 256 KB</div>
        {error && <div className={styles.orgMeta} style={{ color: 'var(--danger)' }}>{error}</div>}
      </div>
      <label className={styles.btnGhost}>
        {logoUrl ? 'Cambiar logo' : 'Subir logo'}
        <input type="file" accept="image/png,image/jpeg,image/webp" hidden disabled={busy} onChange={handleFile}
          aria-label={`Logo de ${org.name}`} />
      </label>
      {logoUrl && (
        <button className={styles.btnGhost} disabled={busy}
          onClick={() => run(() => verificationApi.deleteOrganizationLogo(org.id))}>
          Quitar
        </button>
      )}
    </div>
  )
}

export function RepresentedOrganizations({ organizations, onChange }) {
  if (organizations.length === 0) return null
  return (
    <section className={styles.section}>
      <h2 className={styles.sectionTitle}>Entidades que representas</h2>
      <div className={styles.card}>
        {organizations.map((org) => <RepresentedOrganization key={org.id} org={org} onChange={onChange} />)}
      </div>
    </section>
  )
}
