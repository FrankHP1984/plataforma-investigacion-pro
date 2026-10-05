import { useState } from 'react'
import styles from '../researcher/Organizations.module.css'

// Modal común a las acciones del panel de administración: todas exigen un motivo, que queda en
// el registro. `children` permite añadir campos propios de cada acción (p. ej. el rol nuevo).
export default function AdminActionModal({ title, description, confirmLabel, danger, onConfirm, onClose, children, canConfirm = true }) {
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    if (!reason.trim()) {
      setError('Indica el motivo: quedará en el registro de administración')
      return
    }
    setBusy(true)
    setError('')
    try {
      await onConfirm(reason.trim())
      onClose()
    } catch (err) {
      setError(err.message || 'No se pudo completar la acción')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className={styles.modalOverlay} onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`${styles.modal} ${styles.modalWide}`} role="dialog" aria-label={title}>
        <h2 className={styles.modalTitle}>{title}</h2>
        {description && <p className={styles.modalSub}>{description}</p>}
        <form onSubmit={submit}>
          {children}
          <div className={styles.field}>
            <label htmlFor="admin-reason">Motivo</label>
            <textarea id="admin-reason" rows={3} maxLength={2000} value={reason}
              onChange={(e) => setReason(e.target.value)} />
          </div>
          {error && <p className={styles.fieldError}>{error}</p>}
          <div className={styles.modalActions}>
            <button type="button" className={styles.btnGhost} onClick={onClose}>Cancelar</button>
            <button type="submit" className={danger ? styles.btnDanger : styles.btnPrimary} disabled={busy || !canConfirm}>
              {busy ? 'Guardando...' : confirmLabel}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
