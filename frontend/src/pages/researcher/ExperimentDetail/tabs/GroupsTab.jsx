import styles from '../ExperimentDetail.module.css'
import { IcoPlus, IcoEdit, IcoTrash, IcoPeople } from '../icons'
import { calcularDistribucion, gruposEquilibrados } from '../helpers'

export default function GroupsTab({ detail }) {
  const { exp, groups, enrollments, setGroupModal, deleteGroup, setActiveTab, setGroupFilter } = detail

  return (
    <div>
      <div className={styles.sectionHead}>
        <div>
          <div className={styles.sectionTitle}>Grupos de participantes</div>
          <div className={styles.sectionDesc}>Organiza los participantes en grupos para comparar resultados entre ellos.</div>
        </div>
        {exp.designType !== 'FACTORIAL_2X2' && <button className={`${styles.topbarBtn} ${styles.topbarBtnPrimary}`}
          onClick={() => setGroupModal({ open: true, initial: null })}>
          <IcoPlus />
          Añadir grupo
        </button>}
      </div>

      {/* Banner de asignacion automatica — solo para Between-Subjects */}
      {(exp.designType === 'BETWEEN_SUBJECTS' || exp.designType === 'MIXED_SUBJECTS' || exp.designType === 'FACTORIAL_2X2') && groups.length > 0 && (
        <div style={{ marginBottom: 20, padding: '14px 18px', background: '#6C4DE610', borderRadius: 10, border: '1px solid #6C4DE633' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 6 }}>
            <div style={{ fontWeight: 600, fontSize: 13, color: 'var(--violet)' }}>Asignacion automatica activa</div>
            {gruposEquilibrados(groups, enrollments) && (
              <span style={{ fontSize: 11, fontWeight: 600, padding: '2px 8px', borderRadius: 4, background: '#00D4AA22', color: '#00D4AA' }}>
                Grupos equilibrados
              </span>
            )}
            {!gruposEquilibrados(groups, enrollments) && enrollments.length > 0 && (
              <span style={{ fontSize: 11, fontWeight: 600, padding: '2px 8px', borderRadius: 4, background: '#F59E0B22', color: '#F59E0B' }}>
                Grupos desequilibrados
              </span>
            )}
          </div>
          <div style={{ fontSize: 13, color: 'var(--muted)', marginBottom: enrollments.length > 0 ? 12 : 0 }}>
            Los nuevos participantes se asignan automaticamente al grupo con menos miembros.
            {exp.designType === 'FACTORIAL_2X2'
              ? ' La celda queda bloqueada para proteger el diseño.'
              : ' Puedes reasignarlos manualmente en la pestana Participantes.'}
          </div>

          {/* Barras de distribucion — solo si hay participantes */}
          {enrollments.length > 0 && (
            <div>
              <div style={{ fontSize: 11, color: 'var(--muted)', marginBottom: 8, textTransform: 'uppercase', letterSpacing: '0.05em' }}>
                Distribucion actual
              </div>
              {calcularDistribucion(groups, enrollments).map(item => (
                <div key={item.grupo.id} style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 6 }}>
                  <div style={{ width: 8, height: 8, borderRadius: '50%', background: item.grupo.color || '#6C4DE6', flexShrink: 0 }} />
                  <div style={{ fontSize: 12, width: 110, flexShrink: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {item.grupo.name}
                  </div>
                  <div style={{ flex: 1, background: 'var(--border)', borderRadius: 4, height: 6 }}>
                    <div style={{
                      width: item.porcentaje + '%',
                      background: item.grupo.color || '#6C4DE6',
                      height: '100%',
                      borderRadius: 4,
                      transition: 'width 0.4s ease'
                    }} />
                  </div>
                  <div style={{ fontSize: 12, color: 'var(--muted)', width: 70, textAlign: 'right', flexShrink: 0 }}>
                    {item.cuenta} ({item.porcentaje}%)
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      <div className={styles.groupsGrid}>
        {groups.map(group => (
          <div key={group.id} className={styles.groupCard}>
            <div className={styles.groupCardHeader}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <div className={styles.groupColorDot} style={{ background: group.color || '#6C4DE6' }} />
                <div className={styles.groupName}>{group.name}</div>
              </div>
              {exp.designType !== 'FACTORIAL_2X2' && <div style={{ display: 'flex', gap: 6 }}>
                <button className={styles.iconBtn}
                  onClick={() => setGroupModal({ open: true, initial: group })}>
                  <IcoEdit />
                </button>
                <button className={`${styles.iconBtn} ${styles.iconBtnRed}`}
                  onClick={() => deleteGroup(group)}>
                  <IcoTrash />
                </button>
              </div>}
            </div>
            {group.description && (
              <div className={styles.groupDesc}>{group.description}</div>
            )}
            <div className={styles.groupFooter}>
              <div className={styles.groupCount}>
                <strong>{enrollments.filter(e => e.groupId === group.id).length}</strong> participantes
              </div>
              <button className={`${styles.topbarBtn} ${styles.topbarBtnGhost}`}
                style={{ padding: '5px 12px', fontSize: 12 }}
                onClick={() => { setGroupFilter(group.id); setActiveTab('participants') }}>
                Ver participantes
              </button>
            </div>
          </div>
        ))}

        {exp.designType !== 'FACTORIAL_2X2' && <button className={styles.groupCardAdd}
          onClick={() => setGroupModal({ open: true, initial: null })}>
          <IcoPlus />
          <span>Añadir otro grupo</span>
        </button>}
      </div>

      {groups.length === 0 && (
        <div className={styles.emptyState} style={{ marginTop: 0 }}>
          <div className={styles.emptyIcon}><IcoPeople /></div>
          <div className={styles.emptyTitle}>Sin grupos todavia</div>
          <div className={styles.emptyDesc}>Crea grupos para comparar diferentes subconjuntos de participantes.</div>
        </div>
      )}
    </div>
  )
}
