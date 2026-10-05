import { useState, useEffect, useCallback } from 'react'
import Sidebar from '../../components/layout/Sidebar'
import { searchOrganizations, createOrganization } from '../../api/organizations'
import { getMyVerificationRequests, getRepresentedOrganizations, organizationLogoUrl } from '../../api/organizationVerification'
import { VerificationRequestModal, MyVerificationRequests, RepresentedOrganizations } from './OrganizationVerification'
import styles from './Organizations.module.css'

const TYPE_LABELS = {
  UNIVERSITY: 'Universidad',
  DEPARTMENT: 'Departamento',
  INSTITUTE: 'Instituto',
  HOSPITAL: 'Hospital',
  COMPANY: 'Empresa',
  OTHER: 'Otra',
}

const IconSearch = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <circle cx="11" cy="11" r="8" />
    <line x1="21" y1="21" x2="16.65" y2="16.65" />
  </svg>
)

const initialForm = { name: '', type: 'UNIVERSITY', countryCode: '', website: '' }

export default function Organizations() {
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ content: [], totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [createModal, setCreateModal] = useState(false)
  const [form, setForm] = useState(initialForm)
  const [formError, setFormError] = useState('')
  const [creating, setCreating] = useState(false)

  const loadOrganizations = useCallback(async (q, p) => {
    setLoading(true)
    try {
      const data = await searchOrganizations(q, p)
      setResult(data)
    } catch (error) {
      console.error('Error loading organizations:', error)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    const timer = setTimeout(() => loadOrganizations(query, 0), 300)
    setPage(0)
    return () => clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [query])

  useEffect(() => {
    loadOrganizations(query, page)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page])

  // Verificación de entidades: mis solicitudes y las entidades que ya represento.
  const [requests, setRequests] = useState([])
  const [represented, setRepresented] = useState([])
  const [verifyOrg, setVerifyOrg] = useState(null)

  const loadVerification = useCallback(async () => {
    try {
      const [mine, reps] = await Promise.all([getMyVerificationRequests(), getRepresentedOrganizations()])
      setRequests(mine || [])
      setRepresented(reps || [])
    } catch (error) {
      console.error('Error loading verification requests:', error)
    }
  }, [])

  useEffect(() => { loadVerification() }, [loadVerification])

  const upsertRequest = (updated) => {
    setRequests((prev) => [updated, ...prev.filter((r) => r.id !== updated.id)])
  }

  const updateRepresented = (updated) => {
    setRepresented((prev) => prev.map((o) => (o.id === updated.id ? updated : o)))
    setResult((prev) => ({ ...prev, content: prev.content.map((o) => (o.id === updated.id ? updated : o)) }))
  }

  const canRequestVerification = (org) =>
    !represented.some((o) => o.id === org.id)
    && !requests.some((r) => r.organizationId === org.id && ['AWAITING_REQUIREMENTS', 'UNDER_REVIEW'].includes(r.status))

  const openCreateModal = () => {
    setForm({ ...initialForm, name: query })
    setFormError('')
    setCreateModal(true)
  }

  const handleCreate = async (e) => {
    e.preventDefault()
    if (!form.name.trim()) {
      setFormError('El nombre de la organización es obligatorio')
      return
    }
    setCreating(true)
    setFormError('')
    try {
      await createOrganization({
        name: form.name.trim(),
        type: form.type,
        countryCode: form.countryCode.trim() || null,
        website: form.website.trim() || null,
      })
      setCreateModal(false)
      await loadOrganizations(query, 0)
      setPage(0)
    } catch (error) {
      setFormError(error.message || 'No se pudo crear la organización')
    } finally {
      setCreating(false)
    }
  }

  return (
    <div className={styles.container}>
      <Sidebar />

      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Organizaciones</div>
        </div>

        <div className={styles.pageContent}>
          <RepresentedOrganizations organizations={represented} onChange={updateRepresented} />
          <MyVerificationRequests requests={requests} onChange={upsertRequest} />

          <div className={styles.searchRow}>
            <input
              className={styles.searchInput}
              type="text"
              placeholder="Buscar universidad, departamento, instituto..."
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              aria-label="Buscar organizaciones"
            />
            <button className={styles.btnPrimary} onClick={openCreateModal}>
              Dar de alta una organización
            </button>
          </div>

          <div className={styles.card}>
            {loading ? (
              <div className={styles.emptyState}>Buscando...</div>
            ) : result.content.length === 0 ? (
              <div className={styles.emptyState}>
                {query.trim()
                  ? 'No se ha encontrado ninguna organización con ese nombre. Puedes darla de alta manualmente.'
                  : 'Todavía no hay organizaciones en el catálogo.'}
              </div>
            ) : (
              result.content.map((org) => (
                <div className={styles.orgRow} key={org.id}>
                  {organizationLogoUrl(org)
                    ? <img className={styles.orgLogo} src={organizationLogoUrl(org)} alt="" />
                    : <IconSearch />}
                  <div className={styles.orgInfo}>
                    <div className={styles.orgName}>{org.name}</div>
                    <div className={styles.orgMeta}>
                      {TYPE_LABELS[org.type] || org.type}
                      {org.countryCode ? ` · ${org.countryCode}` : ''}
                      {org.website ? ` · ${org.website}` : ''}
                    </div>
                  </div>
                  <span className={`${styles.badge} ${org.verified ? styles.badgeVerified : styles.badgePending}`}>
                    {org.verified ? 'Verificada' : 'Pendiente de verificar'}
                  </span>
                  {canRequestVerification(org) && (
                    <button
                      className={`${styles.btnGhost} ${styles.rowAction}`}
                      title="Solicitar ser representante verificado de esta organización"
                      onClick={() => setVerifyOrg(org)}
                    >
                      Soy representante
                    </button>
                  )}
                </div>
              ))
            )}
          </div>

          {result.totalPages > 1 && (
            <div className={styles.pagination}>
              <button
                className={styles.btnGhost}
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Anterior
              </button>
              <span>Página {page + 1} de {result.totalPages}</span>
              <button
                className={styles.btnGhost}
                disabled={page >= result.totalPages - 1}
                onClick={() => setPage((p) => p + 1)}
              >
                Siguiente
              </button>
            </div>
          )}
        </div>
      </div>

      {verifyOrg && (
        <VerificationRequestModal
          org={verifyOrg}
          onClose={() => setVerifyOrg(null)}
          onCreated={(created) => {
            upsertRequest(created)
            setVerifyOrg(null)
          }}
        />
      )}

      {createModal && (
        <div className={styles.modalOverlay} onClick={(e) => e.target === e.currentTarget && setCreateModal(false)}>
          <div className={styles.modal}>
            <h2 className={styles.modalTitle}>Dar de alta una organización</h2>
            <p className={styles.modalSub}>
              Se añadirá al catálogo como pendiente de verificar. Podrás afiliarla a tus experimentos más adelante.
            </p>
            <form onSubmit={handleCreate}>
              <div className={styles.field}>
                <label htmlFor="org-name">Nombre</label>
                <input
                  id="org-name"
                  type="text"
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  placeholder="Ej. Universidad de Ejemplo"
                />
              </div>
              <div className={styles.field}>
                <label htmlFor="org-type">Tipo</label>
                <select
                  id="org-type"
                  value={form.type}
                  onChange={(e) => setForm({ ...form, type: e.target.value })}
                >
                  {Object.entries(TYPE_LABELS).map(([value, label]) => (
                    <option key={value} value={value}>{label}</option>
                  ))}
                </select>
              </div>
              <div className={styles.field}>
                <label htmlFor="org-country">País (código ISO de 2 letras)</label>
                <input
                  id="org-country"
                  type="text"
                  maxLength={2}
                  value={form.countryCode}
                  onChange={(e) => setForm({ ...form, countryCode: e.target.value.toUpperCase() })}
                  placeholder="ES"
                />
              </div>
              <div className={styles.field}>
                <label htmlFor="org-website">Sitio web</label>
                <input
                  id="org-website"
                  type="text"
                  value={form.website}
                  onChange={(e) => setForm({ ...form, website: e.target.value })}
                  placeholder="https://..."
                />
              </div>
              {formError && <p className={styles.fieldError}>{formError}</p>}
              <div className={styles.modalActions}>
                <button type="button" className={styles.btnGhost} onClick={() => setCreateModal(false)}>
                  Cancelar
                </button>
                <button type="submit" className={styles.btnPrimary} disabled={creating}>
                  {creating ? 'Creando...' : 'Crear organización'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
