import styles from '../ExperimentWizard.module.css'
import { IcoPlus, IcoEdit, IcoTrash } from './icons'

export default function StepGroups({ wizard }) {
  const { groups, openGroupModal, deleteGroup } = wizard

  return (
    <>
      <div className={styles.stepHeader}>
        <div className={styles.stepEyebrow}>Paso 3 de 5</div>
        <h1 className={styles.stepTitle}>Grupos experimentales</h1>
        <p className={styles.stepDesc}>Define los grupos en los que se dividira a los participantes.</p>
      </div>

      <div className={styles.groupsGrid}>
        {groups.map(g => (
          <div key={g.id} className={styles.groupCard}>
            <div className={styles.groupColorBar} style={{ background: g.color || '#6C4DE6' }} />
            <div className={styles.groupNameRow}>
              <div className={styles.groupColorDot} style={{ background: g.color || '#6C4DE6' }} />
              <div className={styles.groupCardName}>{g.name}</div>
            </div>
            <div className={styles.groupCardMeta}>{g.description || 'Sin descripcion'}</div>
            <div className={styles.groupCardActions}>
              <button className={styles.iconBtn} onClick={() => openGroupModal(g)}><IcoEdit /></button>
              <button className={`${styles.iconBtn} ${styles.iconBtnDanger}`} onClick={() => deleteGroup(g.id)}><IcoTrash /></button>
            </div>
          </div>
        ))}
        <button className={styles.addGroupBtn} onClick={() => openGroupModal()}>
          <IcoPlus /><span>Nuevo grupo</span>
        </button>
      </div>
      <div className={styles.tipBox} style={{ marginTop: 16 }}>
        Los participantes seran asignados a estos grupos al inscribirse.
      </div>
    </>
  )
}
