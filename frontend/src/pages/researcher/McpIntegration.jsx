import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { listApiKeys, createApiKey, revokeApiKey } from '../../api/apiKeys'
import { MCP_URL } from '../../utils/mcp'
import styles from './Dashboard.module.css'

const IconAlert = () => (
  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
    <circle cx="12" cy="12" r="10"/>
    <line x1="12" y1="8" x2="12" y2="12"/>
    <line x1="12" y1="16" x2="12.01" y2="16"/>
  </svg>
)

export default function McpIntegration() {
  const navigate = useNavigate()

  const [mcpUrlCopied, setMcpUrlCopied] = useState(false)
  const [apiKeys, setApiKeys]           = useState([])
  const [loadingKeys, setLoadingKeys]   = useState(true)
  const [newKeyLabel, setNewKeyLabel]   = useState('')
  const [creatingKey, setCreatingKey]   = useState(false)
  const [justCreatedToken, setJustCreatedToken] = useState(null) // { token, label } — solo se muestra una vez
  const [keyError, setKeyError]         = useState('')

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

  const handleCopyMcpUrl = async () => {
    try {
      await navigator.clipboard.writeText(MCP_URL)
      setMcpUrlCopied(true)
      setTimeout(() => setMcpUrlCopied(false), 2000)
    } catch {
      // Portapapeles no disponible; el usuario puede seleccionar el texto a mano.
    }
  }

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

  return (
    <>
      {/* Topbar */}
      <div className={styles.topbar}>
        <div className={styles.breadcrumb}>
          <button
            className={styles.breadcrumbItem}
            style={{ background: 'none', border: 'none', cursor: 'pointer', font: 'inherit' }}
            onClick={() => navigate('/dashboard')}
          >
            Dashboard
          </button>
          <span className={styles.breadcrumbItem}>／</span>
          <span className={`${styles.breadcrumbItem} ${styles.breadcrumbActive}`}>Integración IA</span>
        </div>
      </div>

      {/* Scrollable content */}
      <div className={styles.contenido}>

        <div className={styles.pageHeader}>
          <div>
            <button className={styles.backLink} onClick={() => navigate('/dashboard')}>
              ← Volver al dashboard
            </button>
            <h1 className={styles.title}>Conecta tu asistente de IA</h1>
            <p className={styles.subtitulo}>
              Epistelaris expone un servidor MCP (Model Context Protocol) de lectura y escritura: tu asistente de IA
              (Claude Desktop, Claude Code, u otro cliente compatible) puede consultar tus datos y, cuando se lo pidas,
              crear o configurar experimentos en borrador. No puede eliminar datos y debe pedirte confirmación antes
              de activar o finalizar un experimento. También puede guiar el protocolo completo y auditar un borrador
              para detectar incoherencias y decisiones metodológicas pendientes.
            </p>
          </div>
        </div>

        <div className={styles.card} style={{ marginBottom: 24 }}>
          <div className={styles.cardHeader}>
            <span className={styles.cardTitle}>URL del servidor MCP</span>
          </div>
          <div style={{ padding: '16px 20px' }}>
            <div style={{ display: 'flex', gap: 8, alignItems: 'center', marginBottom: 20 }}>
              <code style={{
                flex: 1, fontSize: 12.5, padding: '8px 10px', background: 'var(--bg)',
                border: '1px solid var(--border)', borderRadius: 6, overflowX: 'auto', whiteSpace: 'nowrap'
              }}>
                {MCP_URL}
              </code>
              <button className={`${styles.btnSm} ${styles.btnSmPrimary}`} onClick={handleCopyMcpUrl}>
                {mcpUrlCopied ? 'Copiado' : 'Copiar'}
              </button>
            </div>

            <div className={styles.cardTitle} style={{ fontSize: 13, marginBottom: 8 }}>Cómo conectarlo</div>
            <ol style={{ fontSize: 13, color: 'var(--muted)', lineHeight: 1.8, paddingLeft: 20, margin: 0 }}>
              <li>Copia la URL de arriba.</li>
              <li>En tu cliente de IA, añade un nuevo conector o servidor MCP remoto pegando esa URL.</li>
              <li>Te pedirá iniciar sesión: usa tu mismo email y contraseña de Epistelaris. El login ocurre en tu navegador — tu asistente de IA nunca ve tu contraseña.</li>
              <li>Ya puedes consultar tus datos, diseñar un protocolo riguroso o auditar y configurar un experimento.</li>
            </ol>
          </div>
        </div>

        <div className={styles.card}>
          <div className={styles.cardHeader}>
            <span className={styles.cardTitle}>Claves de acceso personales</span>
          </div>
          <div style={{ padding: '16px 20px' }}>
            <p style={{ fontSize: 13, color: 'var(--muted)', margin: '0 0 16px' }}>
              Alternativa al login anterior para integraciones que no soportan ese flujo
              (p. ej. un servidor MCP local o un script propio). El valor completo solo se muestra una vez, al crearla.
            </p>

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
              <div className={styles.formGroup} style={{ flex: 1, marginBottom: 0 }}>
                <label className={styles.formLabel} htmlFor="new-api-key-label">Etiqueta</label>
                <input
                  id="new-api-key-label"
                  className={styles.formInput}
                  type="text"
                  placeholder="Ej. Servidor MCP local"
                  value={newKeyLabel}
                  onChange={e => setNewKeyLabel(e.target.value)}
                />
              </div>
              <button
                type="submit"
                className={`${styles.btnSm} ${styles.btnSmPrimary}`}
                style={{ alignSelf: 'flex-end', height: 38 }}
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
                <div key={k.id} style={{
                  display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                  padding: '10px 0', borderBottom: '1px solid var(--border)'
                }}>
                  <div>
                    <div style={{ fontSize: 13, fontWeight: 600 }}>{k.label}</div>
                    <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                      {k.prefix}… · creada el {fmtFecha(k.createdAt)} · último uso: {fmtFecha(k.lastUsedAt)}
                    </div>
                  </div>
                  {k.revoked ? (
                    <span style={{ display: 'flex', alignItems: 'center', gap: 4, fontSize: 12, color: 'var(--muted)' }}>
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
        </div>

      </div>
    </>
  )
}
