import { useState, useEffect, useCallback } from 'react'
import Sidebar from '../../components/layout/Sidebar'
import * as adminApi from '../../api/admin'
import AdminActionModal from './AdminActionModal'
import { ORGANIZATION_TYPE_LABELS, formatDate } from './adminLabels'
import styles from '../researcher/Organizations.module.css'

// Gestión del catálogo de organizaciones (rol ADMIN): corregir datos, fusionar duplicados y
// retirar organizaciones falsas. A diferencia del catálogo público, aquí se ven también las
// retiradas, para poder consultar a dónde se fusionaron y por qué.

const toForm = (org) => ({
  name: org.name || '',
  type: org.type || 'UNIVERSITY',
  website: org.website || '',
  countryCode: org.countryCode || '',
  rorId: org.rorId || '',
  parentOrganizationId: org.parentOrganizationId ?? '',
  verified: Boolean(org.verified),
})

function EditFields({ form, setForm }) {
  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value })
  return (
    <>
      <div className={styles.field}>
        <label htmlFor="org-edit-name">Nombre</label>
        <input id="org-edit-name" type="text" maxLength={300} value={form.name} onChange={set('name')} />
      </div>
      <div className={styles.field}>
        <label htmlFor="org-edit-type">Tipo</label>
        <select id="org-edit-type" value={form.type} onChange={set('type')}>
          {Object.entries(ORGANIZATION_TYPE_LABELS).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
        </select>
      </div>
      <div className={styles.field}>
        <label htmlFor="org-edit-website">Sitio web (de él sale el dominio que se exige al verificar)</label>
        <input id="org-edit-website" type="text" maxLength={500} value={form.website} onChange={set('website')} placeholder="https://..." />
      </div>
      <div className={styles.field}>
        <label htmlFor="org-edit-country">País (ISO, 2 letras)</label>
        <input id="org-edit-country" type="text" maxLength={2} value={form.countryCode}
          onChange={(e) => setForm({ ...form, countryCode: e.target.value.toUpperCase() })} />
      </div>
      <div className={styles.field}>
        <label htmlFor="org-edit-ror">Identificador ROR</label>
        <input id="org-edit-ror" type="text" maxLength={50} value={form.rorId} onChange={set('rorId')} placeholder="p. ej. 02p0gd045" />
      </div>
      <div className={styles.field}>
        <label htmlFor="org-edit-parent">Id de la organización padre (vacío si no tiene)</label>
        <input id="org-edit-parent" type="number" min={1} value={form.parentOrganizationId} onChange={set('parentOrganizationId')} />
      </div>
      <label className={styles.checkboxLabel} style={{ marginBottom: 14 }}>
        <input type="checkbox" checked={form.verified} onChange={(e) => setForm({ ...form, verified: e.target.checked })} />
        Organización verificada (su identidad está confirmada)
      </label>
    </>
  )
}

function MergeFields({ org, target, setTarget }) {
  const [query, setQuery] = useState('')
  const [options, setOptions] = useState([])

  useEffect(() => {
    if (!query.trim()) { setOptions([]); return undefined }
    const timer = setTimeout(async () => {
      try {
        const page = await adminApi.searchAdminOrganizations({ query, size: 8 })
        setOptions(page.content.filter((o) => o.id !== org.id && !o.retiredAt))
      } catch {
        setOptions([])
      }
    }, 250)
    return () => clearTimeout(timer)
  }, [query, org.id])

  return (
    <div className={styles.field}>
      <label htmlFor="org-merge-search">Organización que se conserva</label>
      <input id="org-merge-search" type="text" value={query} onChange={(e) => setQuery(e.target.value)}
        placeholder="Buscar por nombre..." />
      {options.map((o) => (
        <label key={o.id} className={styles.checkboxLabel}>
          <input type="radio" name="merge-target" checked={target?.id === o.id} onChange={() => setTarget(o)} />
          {o.name} (id {o.id}){o.verified ? ' · verificada' : ''}{o.rorId ? ` · ROR ${o.rorId}` : ''}
        </label>
      ))}
    </div>
  )
}

export default function AdminOrganizations() {
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ content: [], totalPages: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [action, setAction] = useState(null) // { type: 'edit' | 'merge' | 'retire', org }
  const [form, setForm] = useState(null)
  const [mergeTarget, setMergeTarget] = useState(null)

  const load = useCallback(async (q, p) => {
    setLoading(true)
    setError('')
    try {
      setResult(await adminApi.searchAdminOrganizations({ query: q, page: p }))
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las organizaciones')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    const timer = setTimeout(() => load(query, page), 250)
    return () => clearTimeout(timer)
  }, [query, page, load])

  const openEdit = (org) => {
    setForm(toForm(org))
    setAction({ type: 'edit', org })
  }
  const openMerge = (org) => {
    setMergeTarget(null)
    setAction({ type: 'merge', org })
  }
  const close = () => setAction(null)

  const saveEdit = async (reason) => {
    await adminApi.updateOrganization(action.org.id, {
      ...form,
      website: form.website.trim() || null,
      countryCode: form.countryCode.trim() || null,
      rorId: form.rorId.trim() || null,
      parentOrganizationId: form.parentOrganizationId === '' ? null : Number(form.parentOrganizationId),
      reason,
    })
    await load(query, page)
  }

  return (
    <div className={styles.container}>
      <Sidebar />
      <div className={styles.mainArea}>
        <div className={styles.topbar}>
          <div className={styles.topbarTitle}>Organizaciones del catálogo</div>
        </div>
        <div className={styles.pageContent}>
          <div className={styles.searchRow}>
            <input className={styles.searchInput} type="text" placeholder="Buscar por nombre..."
              value={query} aria-label="Buscar organizaciones"
              onChange={(e) => { setQuery(e.target.value); setPage(0) }} />
          </div>

          {error && <p className={styles.fieldError}>{error}</p>}
          <div className={styles.card}>
            {loading ? (
              <div className={styles.emptyState}>Cargando...</div>
            ) : result.content.length === 0 ? (
              <div className={styles.emptyState}>No hay organizaciones que coincidan.</div>
            ) : result.content.map((org) => (
              <div className={styles.orgRow} key={org.id}>
                <div className={styles.orgInfo}>
                  <div className={styles.orgName}>{org.name} <span className={styles.orgMeta}>id {org.id}</span></div>
                  <div className={styles.orgMeta}>
                    {ORGANIZATION_TYPE_LABELS[org.type] || org.type}
                    {org.countryCode ? ` · ${org.countryCode}` : ''}
                    {org.website ? ` · ${org.website}` : ' · sin web'}
                    {org.rorId ? ` · ROR ${org.rorId}` : ''}
                    {org.parentOrganizationName ? ` · dentro de ${org.parentOrganizationName}` : ''}
                  </div>
                  <div className={styles.orgMeta}>
                    {org.createdByEmail ? `Alta manual de ${org.createdByEmail}` : 'Catálogo precargado'} · {formatDate(org.createdAt)}
                    {` · ${org.activeRepresentatives} representante${org.activeRepresentatives === 1 ? '' : 's'}`}
                    {` · ${org.approvedAffiliations} estudio${org.approvedAffiliations === 1 ? '' : 's'} afiliado${org.approvedAffiliations === 1 ? '' : 's'}`}
                  </div>
                  {org.retiredAt && (
                    <div className={styles.orgMeta} style={{ color: 'var(--danger)' }}>
                      Retirada el {formatDate(org.retiredAt)}
                      {org.mergedIntoName ? ` (fusionada en ${org.mergedIntoName})` : ''}: {org.retiredReason}
                    </div>
                  )}
                </div>
                {org.retiredAt ? (
                  <span className={`${styles.badge} ${styles.badgePending}`}>Retirada</span>
                ) : (
                  <>
                    <span className={`${styles.badge} ${org.verified ? styles.badgeVerified : styles.badgePending}`}>
                      {org.verified ? 'Verificada' : 'Sin verificar'}
                    </span>
                    <button className={styles.btnGhost} onClick={() => openEdit(org)}>Editar</button>
                    <button className={styles.btnGhost} onClick={() => openMerge(org)}>Fusionar</button>
                    <button className={styles.btnGhost} onClick={() => setAction({ type: 'retire', org })}>Retirar</button>
                  </>
                )}
              </div>
            ))}
          </div>

          {result.totalPages > 1 && (
            <div className={styles.pagination}>
              <button className={styles.btnGhost} disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Anterior</button>
              <span>Página {page + 1} de {result.totalPages}</span>
              <button className={styles.btnGhost} disabled={page >= result.totalPages - 1} onClick={() => setPage((p) => p + 1)}>Siguiente</button>
            </div>
          )}
        </div>
      </div>

      {action?.type === 'edit' && (
        <AdminActionModal title={`Editar ${action.org.name}`} confirmLabel="Guardar cambios"
          canConfirm={form.name.trim().length > 0} onClose={close} onConfirm={saveEdit}>
          <EditFields form={form} setForm={setForm} />
        </AdminActionModal>
      )}
      {action?.type === 'merge' && (
        <AdminActionModal
          title={`Fusionar ${action.org.name}`}
          description="Sus afiliaciones, representantes, solicitudes de verificación, suborganizaciones y logo pasan a la organización que elijas, y esta queda retirada del catálogo."
          confirmLabel={mergeTarget ? `Fusionar en ${mergeTarget.name}` : 'Fusionar'}
          canConfirm={Boolean(mergeTarget)}
          danger
          onClose={close}
          onConfirm={async (reason) => { await adminApi.mergeOrganization(action.org.id, mergeTarget.id, reason); await load(query, page) }}
        >
          <MergeFields org={action.org} target={mergeTarget} setTarget={setMergeTarget} />
        </AdminActionModal>
      )}
      {action?.type === 'retire' && (
        <AdminActionModal
          title={`Retirar ${action.org.name}`}
          description={`Desaparece del buscador y pierde la verificación, así que sus ${action.org.approvedAffiliations} estudios afiliados dejan de mostrar el sello. Sus ${action.org.activeRepresentatives} representantes pierden la autorización y las solicitudes en curso se rechazan.`}
          confirmLabel="Retirar organización"
          danger
          onClose={close}
          onConfirm={async (reason) => { await adminApi.retireOrganization(action.org.id, reason); await load(query, page) }}
        />
      )}
    </div>
  )
}
