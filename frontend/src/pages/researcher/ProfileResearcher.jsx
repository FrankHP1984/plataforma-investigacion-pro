import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import Sidebar from '../../components/layout/Sidebar'
import { useAuthContext } from '../../context/AuthContext'
import { supabase } from '../../api/client'
import { fetchMe, fetchMyStats, deleteMe } from '../../api/users'
import { listApiKeys, createApiKey, revokeApiKey } from '../../api/apiKeys'
import styles from './ProfileResearcher.module.css'

const PLAN_LIMITS = { experiments: 5, participants: 200 }

const IconCheck = () => (
  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5">
    <polyline points="20 6 9 17 4 12"/>
  </svg>
)

const IconAlert = () => (
  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
    <circle cx="12" cy="12" r="10"/>
    <line x1="12" y1="8" x2="12" y2="12"/>
    <line x1="12" y1="16" x2="12.01" y2="16"/>
  </svg>
)

const IconStar = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="url(#pg)" strokeWidth="2">
    <defs>
      <linearGradient id="pg" x1="0" y1="0" x2="1" y2="1">
        <stop stopColor="#6C4DE6"/>
        <stop offset="1" stopColor="#00D4AA"/>
      </linearGradient>
    </defs>
    <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/>
  </svg>
)

export default function ProfileResearcher() {
  const { user, logout } = useAuthContext()
  const navigate = useNavigate()
  const [activeTab, setActiveTab] = useState('personal')
  const [pwdModal, setPwdModal] = useState(false)
  const [deleteModal, setDeleteModal] = useState(false)
  const [deleteConfirm, setDeleteConfirm] = useState('')
  const [deleting, setDeleting] = useState(false)
  const [loadingData, setLoadingData] = useState(true)
  
  const [formData, setFormData] = useState({
    firstName: '',
    lastName: '',
    email: user?.email || '',
    institution: '',
    department: '',
    position: '',
    orcidId: '',
    researchArea: '',
    createdAt: null
  })

  const researchAreas = formData.researchArea
    ? formData.researchArea.split(',').map((area) => area.trim()).filter(Boolean)
    : []

  const [stats, setStats] = useState({ experimentsCount: 0, participantsTotal: 0, responsesTotal: 0 })
  const [loadingStats, setLoadingStats] = useState(true)

  const [pwdCurrent, setPwdCurrent] = useState('')
  const [pwdNew, setPwdNew] = useState('')
  const [pwdConfirm, setPwdConfirm] = useState('')
  const [pwdSaving, setPwdSaving] = useState(false)
  const [pwdError, setPwdError] = useState('')
  const [pwdSuccess, setPwdSuccess] = useState(false)

  const [apiKeys, setApiKeys] = useState([])
  const [loadingKeys, setLoadingKeys] = useState(true)
  const [newKeyLabel, setNewKeyLabel] = useState('')
  const [creatingKey, setCreatingKey] = useState(false)
  const [justCreatedToken, setJustCreatedToken] = useState(null) // { token, label } — solo se muestra una vez
  const [keyError, setKeyError] = useState('')

  // Cargar datos del usuario al montar
  useEffect(() => {
    const loadUserData = async () => {
      try {
        const userData = await fetchMe()
        setFormData({
          firstName: userData.firstName || '',
          lastName: userData.lastName || '',
          email: userData.email || '',
          institution: userData.institution || '',
          department: userData.department || '',
          position: userData.position || '',
          orcidId: userData.orcidId || '',
          researchArea: userData.researchArea || '',
          createdAt: userData.createdAt || null
        })
      } catch (error) {
        console.error('Error loading user data:', error)
      } finally {
        setLoadingData(false)
      }
    }
    loadUserData()
  }, [])

  useEffect(() => {
    const loadStats = async () => {
      setLoadingStats(true)
      try {
        const data = await fetchMyStats()
        setStats(data)
      } catch (error) {
        console.error('Error loading account stats:', error)
      } finally {
        setLoadingStats(false)
      }
    }
    loadStats()
  }, [])

  const loadApiKeys = async () => {
    setLoadingKeys(true)
    try {
      const data = await listApiKeys()
      setApiKeys(data)
    } catch (error) {
      console.error('Error loading api keys:', error)
    } finally {
      setLoadingKeys(false)
    }
  }

  useEffect(() => { loadApiKeys() }, [])

  const handleCreateApiKey = async (e) => {
    e.preventDefault()
    if (!newKeyLabel.trim()) return
    setCreatingKey(true)
    setKeyError('')
    try {
      const created = await createApiKey(newKeyLabel.trim())
      setJustCreatedToken({ token: created.token, label: created.label })
      setNewKeyLabel('')
      await loadApiKeys()
    } catch (error) {
      setKeyError(error.message || 'No se pudo crear la clave')
    } finally {
      setCreatingKey(false)
    }
  }

  const handleRevokeApiKey = async (id) => {
    if (!window.confirm('¿Revocar esta clave? Cualquier integración que la use dejará de funcionar de inmediato.')) return
    try {
      await revokeApiKey(id)
      await loadApiKeys()
    } catch (error) {
      alert(error.message || 'No se pudo revocar la clave')
    }
  }

  const fmtFecha = (iso) => {
    if (!iso) return 'Nunca'
    return new Date(iso).toLocaleDateString('es-ES', { day: 'numeric', month: 'short', year: 'numeric' })
  }

  const fmtMesAnio = (iso) => {
    if (!iso) return '—'
    return new Date(iso).toLocaleDateString('es-ES', { month: 'long', year: 'numeric' })
  }

  const closePwdModal = () => {
    setPwdModal(false)
    setPwdCurrent('')
    setPwdNew('')
    setPwdConfirm('')
    setPwdError('')
    setPwdSuccess(false)
  }

  const handleChangePassword = async () => {
    setPwdError('')
    if (pwdNew.length < 8) {
      setPwdError('La nueva contraseña debe tener al menos 8 caracteres.')
      return
    }
    if (pwdNew !== pwdConfirm) {
      setPwdError('Las contraseñas nuevas no coinciden.')
      return
    }
    setPwdSaving(true)
    try {
      const { error: signInError } = await supabase.auth.signInWithPassword({
        email: formData.email,
        password: pwdCurrent
      })
      if (signInError) {
        setPwdError('La contraseña actual no es correcta.')
        return
      }
      const { error: updateError } = await supabase.auth.updateUser({ password: pwdNew })
      if (updateError) {
        setPwdError(updateError.message || 'No se pudo actualizar la contraseña.')
        return
      }
      setPwdSuccess(true)
      setPwdCurrent('')
      setPwdNew('')
      setPwdConfirm('')
    } catch {
      setPwdError('No se pudo actualizar la contraseña. Inténtalo de nuevo.')
    } finally {
      setPwdSaving(false)
    }
  }

  const getInitials = (name) => {
    return name.split(' ').slice(0, 2).map(n => n[0]).join('').toUpperCase()
  }

  if (loadingData) {
    return (
      <div className={styles.container}>
        <Sidebar />
        <div className={styles.mainArea}>
          <div style={{ padding: '2rem', color: 'var(--text)' }}>
            Cargando perfil...
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className={styles.container}>
      <Sidebar />
      
      <div className={styles.mainArea}>
        {/* TOPBAR */}
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Mi perfil</div>
        </div>

        <div className={styles.pageContent}>
          
          {/* LEFT: MAIN PROFILE CONTENT */}
          <div>
            <div className={styles.profileTabs}>
              <button
                className={`${styles.profileTab} ${activeTab === 'personal' ? styles.active : ''}`}
                onClick={() => setActiveTab('personal')}
              >
                Datos personales
              </button>
              <button
                className={`${styles.profileTab} ${activeTab === 'security' ? styles.active : ''}`}
                onClick={() => setActiveTab('security')}
              >
                Seguridad
              </button>
            </div>

            {/* TAB: PERSONAL */}
            <div className={`${styles.tabPanel} ${activeTab === 'personal' ? styles.active : ''}`}>
              
              <div className={styles.card}>
                {/* Avatar */}
                <div className={styles.avatarSection}>
                  <div className={styles.bigAvatar}>
                    {getInitials(formData.firstName + ' ' + formData.lastName)}
                  </div>
                  <div className={styles.avatarInfo}>
                    <div className={styles.avatarName}>{formData.firstName} {formData.lastName}</div>
                    <div className={styles.avatarRole}>Investigador · Plan Researcher</div>
                  </div>
                </div>

                <div className={styles.cardTitle}>Información básica</div>
                <div className={styles.cardSub}>Estos datos aparecen en los estudios y son visibles para los participantes.</div>

                <div className={styles.formGrid}>
                  <div className={styles.field}>
                    <label htmlFor="profile-first-name">Nombre</label>
                    <input id="profile-first-name" type="text" value={formData.firstName} readOnly />
                  </div>
                  <div className={styles.field}>
                    <label htmlFor="profile-last-name">Apellidos</label>
                    <input id="profile-last-name" type="text" value={formData.lastName} readOnly />
                  </div>
                  <div className={`${styles.field} ${styles.full}`}>
                    <label htmlFor="profile-email">Correo electrónico</label>
                    <input id="profile-email" type="email" value={formData.email} readOnly />
                    <span className={styles.fieldHint}>El correo está vinculado a tu cuenta y no puede modificarse aquí.</span>
                  </div>
                </div>
              </div>

              <div className={styles.card}>
                <div className={styles.cardTitle}>Información académica</div>
                <div className={styles.cardSub}>Utilizada para generar el perfil de investigador visible en los formularios de invitación a participantes.</div>

                <div className={styles.formGrid}>
                  <div className={`${styles.field} ${styles.full}`}>
                    <label htmlFor="profile-institution">Institución o universidad</label>
                    <input id="profile-institution" type="text" value={formData.institution} readOnly />
                  </div>
                  <div className={styles.field}>
                    <label htmlFor="profile-department">Departamento o facultad</label>
                    <input id="profile-department" type="text" value={formData.department} readOnly />
                  </div>
                  <div className={styles.field}>
                    <label htmlFor="profile-position">Cargo o posición</label>
                    <input id="profile-position" type="text" value={formData.position} readOnly />
                  </div>
                  <div className={`${styles.field} ${styles.full}`}>
                    <label htmlFor="profile-orcid">ORCID iD</label>
                    <input id="profile-orcid" type="text" value={formData.orcidId} readOnly placeholder="Ej. 0000-0002-1234-5678" />
                    <span className={styles.fieldHint}>Identificador único de investigador. Mejora la visibilidad de tus estudios.</span>
                  </div>
                </div>
              </div>

              <div className={styles.card}>
                <div className={styles.cardTitle}>Areas de investigación</div>
                <div className={styles.cardSub}>Añade etiquetas para que los participantes entiendan tu enfoque. Máximo 6.</div>
                <div className={styles.tagsWrap} style={{ marginBottom: 12 }}>
                  {researchAreas.map((area, index) => (
                    <div key={index} className={styles.tag}>{area}</div>
                  ))}
                  {researchAreas.length === 0 && (
                    <span style={{ fontSize: 12, color: 'var(--muted)' }}>Sin áreas definidas</span>
                  )}
                </div>
              </div>

            </div>

            {/* TAB: SECURITY */}
            <div className={`${styles.tabPanel} ${activeTab === 'security' ? styles.active : ''}`}>
              
              <div className={styles.card}>
                <div className={styles.cardTitle}>Contraseña y autenticación</div>
                <div className={styles.cardSub}>Gestiona el acceso a tu cuenta.</div>

                <div className={styles.securityItem}>
                  <div className={styles.secInfo}>
                    <div className={styles.secLabel}>Contraseña</div>
                    <div className={styles.secSub}>Actualizada hace 3 meses</div>
                  </div>
                  <span className={`${styles.secStatus} ${styles.secOk}`}>
                    <IconCheck />
                    Activa
                  </span>
                  <button className={styles.btnGhost} style={{ fontSize: 12, padding: '6px 14px' }} onClick={() => setPwdModal(true)}>
                    Cambiar
                  </button>
                </div>
              </div>

              <div className={styles.card}>
                <div className={styles.cardTitle}>Notificaciones</div>
                <div className={styles.cardSub}>Elige qué avisos quieres recibir por correo.</div>
                <div className={styles.securityItem}>
                  <div className={styles.secInfo}>
                    <div className={styles.secLabel}>Preferencias de notificaciones</div>
                    <div className={styles.secSub}>Todavía no puedes configurarlas: por ahora recibes todos los avisos por defecto.</div>
                  </div>
                  <span className={styles.badgeSoon}>Próximamente</span>
                </div>
              </div>

              <div className={styles.card}>
                <div className={styles.cardTitle}>Claves de acceso personales</div>
                <div className={styles.cardSub}>
                  Permiten que una aplicación externa (p. ej. un servidor MCP) actúe en tu nombre sin usar tu contraseña.
                  El valor completo solo se muestra una vez, al crearla.
                </div>

                {justCreatedToken && (
                  <div style={{
                    background: 'rgba(0,212,170,0.08)', border: '1px solid rgba(0,212,170,0.3)',
                    borderRadius: 10, padding: '14px 16px', marginBottom: 16
                  }}>
                    <div style={{ fontSize: 12, fontWeight: 600, color: 'var(--cyan)', marginBottom: 6 }}>
                      Clave &quot;{justCreatedToken.label}&quot; creada — cópiala ahora, no volverá a mostrarse
                    </div>
                    <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                      <code style={{
                        flex: 1, fontSize: 12.5, padding: '8px 10px', background: 'var(--bg)',
                        border: '1px solid var(--border)', borderRadius: 6, overflowX: 'auto', whiteSpace: 'nowrap'
                      }}>
                        {justCreatedToken.token}
                      </code>
                      <button
                        className={styles.btnGhost}
                        style={{ fontSize: 12, padding: '6px 14px', whiteSpace: 'nowrap' }}
                        onClick={() => navigator.clipboard.writeText(justCreatedToken.token)}
                      >
                        Copiar
                      </button>
                      <button
                        className={styles.btnGhost}
                        style={{ fontSize: 12, padding: '6px 14px' }}
                        onClick={() => setJustCreatedToken(null)}
                      >
                        Listo
                      </button>
                    </div>
                  </div>
                )}

                <form onSubmit={handleCreateApiKey} style={{ display: 'flex', gap: 8, marginBottom: 16 }}>
                  <div className={styles.field} style={{ flex: 1, marginBottom: 0 }}>
                    <label htmlFor="new-api-key-label" style={{ fontSize: 11 }}>Etiqueta</label>
                    <input
                      id="new-api-key-label"
                      type="text"
                      placeholder="Ej. Servidor MCP local"
                      value={newKeyLabel}
                      onChange={e => setNewKeyLabel(e.target.value)}
                    />
                  </div>
                  <button
                    type="submit"
                    className={styles.btnGhost}
                    style={{ fontSize: 12, padding: '6px 14px', alignSelf: 'flex-end', height: 38 }}
                    disabled={creatingKey || !newKeyLabel.trim()}
                  >
                    {creatingKey ? 'Creando...' : 'Nueva clave'}
                  </button>
                </form>
                {keyError && <p style={{ color: 'var(--danger)', fontSize: 12.5, marginTop: -8, marginBottom: 12 }}>{keyError}</p>}

                {loadingKeys ? (
                  <div style={{ fontSize: 13, color: 'var(--muted)' }}>Cargando claves...</div>
                ) : apiKeys.length === 0 ? (
                  <div style={{ fontSize: 13, color: 'var(--muted)' }}>Todavía no has creado ninguna clave.</div>
                ) : (
                  apiKeys.map(k => (
                    <div key={k.id} className={styles.securityItem}>
                      <div className={styles.secInfo}>
                        <div className={styles.secLabel}>{k.label}</div>
                        <div className={styles.secSub}>
                          {k.prefix}… · creada el {fmtFecha(k.createdAt)} · último uso: {fmtFecha(k.lastUsedAt)}
                        </div>
                      </div>
                      {k.revoked ? (
                        <span className={`${styles.secStatus} ${styles.secWarn}`}>
                          <IconAlert />
                          Revocada
                        </span>
                      ) : (
                        <button
                          className={styles.btnGhost}
                          style={{ fontSize: 12, padding: '6px 14px' }}
                          onClick={() => handleRevokeApiKey(k.id)}
                        >
                          Revocar
                        </button>
                      )}
                    </div>
                  ))
                )}
              </div>

              <div className={styles.dangerZone}>
                <div className={styles.dangerTitle}>Zona de peligro</div>
                <div className={styles.dangerText}>
                  La eliminación de tu cuenta es permanente. Todos tus experimentos, participantes y respuestas serán borrados de forma irreversible. Esta acción no puede deshacerse.
                </div>
                <button className={styles.btnDanger} onClick={() => { setDeleteConfirm(''); setDeleteModal(true) }}>
                  Eliminar cuenta permanentemente
                </button>
              </div>

            </div>

          </div>

          {/* RIGHT COLUMN */}
          <div className={styles.rightCol}>
            
            {/* Plan */}
            <div className={styles.planCard}>
              <div className={styles.planHeader}>
                <div className={styles.planBadge}>
                  <div className={styles.planIcon}>
                    <IconStar />
                  </div>
                  <div>
                    <div className={styles.planName}>Gratuito</div>
                    <div className={styles.planPrice}>Beta</div>
                  </div>
                </div>
                <span className={styles.planTag}>Activo</span>
              </div>

              <div className={styles.planUsage}>
                <div>
                  <div className={styles.usageHeader}>
                    <span className={styles.usageLabel}>Experimentos activos</span>
                    <span className={styles.usageVal}>
                      {loadingStats ? '…' : `${stats.experimentsCount} / ${PLAN_LIMITS.experiments}`}
                    </span>
                  </div>
                  <div className={styles.usageBar}>
                    <div
                      className={`${styles.usageFill} ${styles.fillViolet}`}
                      style={{ width: `${Math.min(100, (stats.experimentsCount / PLAN_LIMITS.experiments) * 100)}%` }}
                    />
                  </div>
                </div>
                <div>
                  <div className={styles.usageHeader}>
                    <span className={styles.usageLabel}>Participantes totales</span>
                    <span className={styles.usageVal}>
                      {loadingStats ? '…' : `${stats.participantsTotal} / ${PLAN_LIMITS.participants}`}
                    </span>
                  </div>
                  <div className={styles.usageBar}>
                    <div
                      className={`${styles.usageFill} ${styles.fillCyan}`}
                      style={{ width: `${Math.min(100, (stats.participantsTotal / PLAN_LIMITS.participants) * 100)}%` }}
                    />
                  </div>
                </div>
              </div>

              <button className={styles.btnUpgrade} disabled>Planes de pago — próximamente</button>
            </div>

            {/* Account stats */}
            <div className={styles.statsCard}>
              <div className={styles.statsTitle}>Actividad de la cuenta</div>
              <div className={styles.statRow}>
                <span className={styles.statLabel}>Miembro desde</span>
                <span className={styles.statVal}>{fmtMesAnio(formData.createdAt)}</span>
              </div>
              <div className={styles.statRow}>
                <span className={styles.statLabel}>Experimentos creados</span>
                <span className={styles.statVal}>{loadingStats ? '…' : stats.experimentsCount}</span>
              </div>
              <div className={styles.statRow}>
                <span className={styles.statLabel}>Participantes totales</span>
                <span className={styles.statVal}>{loadingStats ? '…' : stats.participantsTotal}</span>
              </div>
              <div className={styles.statRow}>
                <span className={styles.statLabel}>Respuestas registradas</span>
                <span className={styles.statVal}>{loadingStats ? '…' : stats.responsesTotal}</span>
              </div>
            </div>

          </div>

        </div>
      </div>

      {/* MODALS */}
      {pwdModal && (
        <div className={styles.modalOverlay} onClick={(e) => e.target === e.currentTarget && closePwdModal()}>
          <div className={styles.modal}>
            <h2 className={styles.modalTitle}>Cambiar contraseña</h2>
            {pwdSuccess ? (
              <>
                <p className={styles.modalSub}>Tu contraseña se ha actualizado correctamente.</p>
                <div className={styles.modalActions}>
                  <button className={styles.btnPrimary} onClick={closePwdModal}>Cerrar</button>
                </div>
              </>
            ) : (
              <>
                <p className={styles.modalSub}>Introduce tu contraseña actual y la nueva contraseña que quieras usar.</p>
                <div className={styles.field}>
                  <label htmlFor="pwd-current">Contraseña actual</label>
                  <input
                    id="pwd-current"
                    type="password"
                    placeholder="••••••••••"
                    value={pwdCurrent}
                    onChange={(e) => setPwdCurrent(e.target.value)}
                  />
                </div>
                <div className={styles.field}>
                  <label htmlFor="pwd-new">Nueva contraseña</label>
                  <input
                    id="pwd-new"
                    type="password"
                    placeholder="Mínimo 8 caracteres"
                    value={pwdNew}
                    onChange={(e) => setPwdNew(e.target.value)}
                  />
                </div>
                <div className={styles.field}>
                  <label htmlFor="pwd-confirm">Confirmar nueva contraseña</label>
                  <input
                    id="pwd-confirm"
                    type="password"
                    placeholder="Repite la nueva contraseña"
                    value={pwdConfirm}
                    onChange={(e) => setPwdConfirm(e.target.value)}
                  />
                </div>
                {pwdError && <p style={{ color: 'var(--danger)', fontSize: 12.5, marginTop: -8, marginBottom: 12 }}>{pwdError}</p>}
                <div className={styles.modalActions}>
                  <button className={styles.btnGhost} onClick={closePwdModal} disabled={pwdSaving}>Cancelar</button>
                  <button
                    className={styles.btnPrimary}
                    onClick={handleChangePassword}
                    disabled={pwdSaving || !pwdCurrent || !pwdNew || !pwdConfirm}
                  >
                    {pwdSaving ? 'Actualizando...' : 'Actualizar contraseña'}
                  </button>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {deleteModal && (
        <div className={styles.modalOverlay} onClick={(e) => e.target === e.currentTarget && setDeleteModal(false)}>
          <div className={styles.modal}>
            <h2 className={styles.modalTitle} style={{ color: 'var(--danger)' }}>Eliminar cuenta</h2>
            <p className={styles.modalSub}>Esta acción es permanente e irreversible. Para confirmar, escribe tu correo electrónico a continuación.</p>
            <div style={{
              background: 'rgba(224,92,107,.07)',
              border: '1px solid rgba(224,92,107,.2)',
              borderRadius: 10,
              padding: '14px 16px',
              marginBottom: 16,
              fontSize: 13,
              color: 'var(--muted)'
            }}>
              Se eliminarán todos tus experimentos, participantes, respuestas y cualquier dato asociado a tu cuenta.
            </div>
            <div className={styles.field}>
              <label htmlFor="delete-confirm-email">Confirma tu correo</label>
              <input
                id="delete-confirm-email"
                type="email"
                placeholder={formData.email}
                value={deleteConfirm}
                onChange={e => setDeleteConfirm(e.target.value)}
              />
            </div>
            <div className={styles.modalActions}>
              <button className={styles.btnGhost} onClick={() => setDeleteModal(false)}>Cancelar</button>
              <button
                style={{
                  background: deleteConfirm === formData.email ? 'var(--danger)' : 'var(--surface-2,#333)',
                  color: 'white',
                  border: 'none',
                  padding: '9px 20px',
                  borderRadius: 8,
                  fontSize: 13,
                  fontWeight: 600,
                  cursor: deleteConfirm === formData.email ? 'pointer' : 'not-allowed',
                  fontFamily: 'Inter, sans-serif',
                  opacity: deleting ? 0.7 : 1
                }}
                disabled={deleteConfirm !== formData.email || deleting}
                onClick={async () => {
                  setDeleting(true)
                  try {
                    await deleteMe()
                    await logout()
                    navigate('/')
                  } catch {
                    setDeleting(false)
                    alert('Error al eliminar la cuenta. Inténtalo de nuevo.')
                  }
                }}
              >
                {deleting ? 'Eliminando...' : 'Eliminar cuenta'}
              </button>
            </div>
          </div>
        </div>
      )}

    </div>
  )
}
