import { useState } from 'react'
import { NavLink, useNavigate } from 'react-router-dom'
import { useAuthContext } from '../../context/AuthContext'
import styles from './Sidebar.module.css'
import iconOnDark from '../../assets/epistelaris-icon-onDark.png'

function getInitials(name, email) {
  if (name) {
    const parts = name.trim().split(' ')
    return parts.length >= 2
      ? (parts[0][0] + parts[1][0]).toUpperCase()
      : parts[0].slice(0, 2).toUpperCase()
  }
  return email ? email.slice(0, 2).toUpperCase() : 'US'
}

const IconDashboard = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <rect x="3" y="3" width="7" height="7" rx="1"/>
    <rect x="14" y="3" width="7" height="7" rx="1"/>
    <rect x="3" y="14" width="7" height="7" rx="1"/>
    <rect x="14" y="14" width="7" height="7" rx="1"/>
  </svg>
)

const IconExperiments = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M9 3H5a2 2 0 0 0-2 2v4m6-6h10a2 2 0 0 1 2 2v4M9 3v18m0 0h10a2 2 0 0 0 2-2V9M9 21H5a2 2 0 0 1-2-2V9m0 0h18"/>
  </svg>
)

const IconProfile = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <circle cx="12" cy="8" r="4"/>
    <path d="M20 21a8 8 0 1 0-16 0"/>
  </svg>
)

const IconInvitations = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <rect x="2" y="4" width="20" height="16" rx="2"/>
    <path d="m22 7-10 6L2 7"/>
  </svg>
)

const IconOrganizations = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M3 21h18"/>
    <path d="M5 21V7l7-4 7 4v14"/>
    <path d="M9 21v-6h6v6"/>
    <path d="M9 9h1M14 9h1M9 13h1M14 13h1"/>
  </svg>
)

const IconShield = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
    <path d="m9 12 2 2 4-4"/>
  </svg>
)

const IconUsers = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <circle cx="9" cy="8" r="3.5"/>
    <path d="M2.5 20a6.5 6.5 0 0 1 13 0"/>
    <path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14a6.5 6.5 0 0 1 3.5 6"/>
  </svg>
)

const IconLog = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M8 6h13M8 12h13M8 18h13"/>
    <path d="M3 6h.01M3 12h.01M3 18h.01"/>
  </svg>
)

const IconLogout = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/>
    <polyline points="16 17 21 12 16 7"/>
    <line x1="21" y1="12" x2="9" y2="12"/>
  </svg>
)

const IconChevron = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <polyline points="6 9 12 15 18 9"/>
  </svg>
)

const IconHome = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
    <path d="M3 9.5L12 3l9 6.5V20a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V9.5z"/>
    <polyline points="9 21 9 12 15 12 15 21"/>
  </svg>
)

const IconMenu = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="3" y1="6" x2="21" y2="6"/>
    <line x1="3" y1="12" x2="21" y2="12"/>
    <line x1="3" y1="18" x2="21" y2="18"/>
  </svg>
)

const IconX = () => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
    <line x1="18" y1="6" x2="6" y2="18"/>
    <line x1="6" y1="6" x2="18" y2="18"/>
  </svg>
)

function ResearcherNav({ experimentCount, isAdmin }) {
  return (
    <nav className={styles.nav}>
      <div className={styles.sectionLabel}>Principal</div>

      <NavLink
        to="/dashboard"
        className={({ isActive }) =>
          `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
        }
      >
        <IconDashboard />
        Dashboard
      </NavLink>

      <NavLink
        to="/dashboard"
        className={() =>
          `${styles.navItem} ${window.location.pathname.startsWith('/experiments') ? styles.navItemActive : ''}`
        }
      >
        <IconExperiments />
        Experimentos
        {experimentCount > 0 && (
          <span className={styles.navBadge}>{experimentCount}</span>
        )}
      </NavLink>

      <NavLink
        to="/organizaciones"
        className={({ isActive }) =>
          `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
        }
      >
        <IconOrganizations />
        Organizaciones
      </NavLink>

      <NavLink
        to="/invitaciones"
        className={({ isActive }) =>
          `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
        }
      >
        <IconInvitations />
        Mis invitaciones
      </NavLink>

      {/* Solo para el equipo de Epistelaris (rol ADMIN): el panel de administración. */}
      {isAdmin && (
        <>
          <div className={styles.sectionLabel}>Epistelaris</div>
          <NavLink
            to="/admin/verificaciones"
            className={({ isActive }) =>
              `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
            }
          >
            <IconShield />
            Verificaciones
          </NavLink>
          <NavLink
            to="/admin/usuarios"
            className={({ isActive }) =>
              `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
            }
          >
            <IconUsers />
            Usuarios
          </NavLink>
          <NavLink
            to="/admin/organizaciones"
            className={({ isActive }) =>
              `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
            }
          >
            <IconOrganizations />
            Catálogo de organizaciones
          </NavLink>
          <NavLink
            to="/admin/registro"
            className={({ isActive }) =>
              `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
            }
          >
            <IconLog />
            Registro
          </NavLink>
        </>
      )}

      {/* Sección "Cuenta" (Perfil) oculta temporalmente a petición del usuario;
          la integración MCP vive ahora directamente en el Dashboard. */}
    </nav>
  )
}

function ParticipantNav() {
  return (
    <nav className={styles.nav}>
      <div className={styles.sectionLabel}>Principal</div>

      <NavLink
        to="/participant/dashboard"
        className={({ isActive }) =>
          `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
        }
      >
        <IconDashboard />
        Panel
      </NavLink>

      <div className={styles.sectionLabel}>Cuenta</div>

      <NavLink
        to="/participant/profile"
        className={({ isActive }) =>
          `${styles.navItem} ${isActive ? styles.navItemActive : ''}`
        }
      >
        <IconProfile />
        Perfil
      </NavLink>
    </nav>
  )
}

export default function Sidebar({ experimentCount = 0 }) {
  const { user, logout } = useAuthContext()
  const navigate = useNavigate()
  const [mobileOpen, setMobileOpen] = useState(false)

  const handleLogout = async () => {
    await logout()
    navigate('/')
  }

  const close = () => setMobileOpen(false)

  const initials = getInitials(user?.firstName || user?.name, user?.email)
  const displayName = user?.firstName
    ? `${user.firstName}${user.lastName ? ' ' + user.lastName : ''}`
    : user?.email || 'Usuario'
  const isParticipant = user?.role === 'PARTICIPANT'

  return (
    <>
      <button className={styles.hamburger} onClick={() => setMobileOpen(true)} aria-label="Abrir menú">
        <IconMenu />
      </button>

      {mobileOpen && (
        <div className={styles.mobileOverlay} onClick={close} />
      )}

      <aside className={`${styles.sidebar} ${mobileOpen ? styles.sidebarOpen : ''}`}>
        <div className={styles.closeRow}>
          <button className={styles.closeBtn} onClick={close} aria-label="Cerrar menú">
            <IconX />
          </button>
        </div>

        <div className={styles.sidebarHeader}>
        <div className={styles.logo}>
          <img src={iconOnDark} alt="Epistelaris" className={styles.logoIcon} />
          <span className={styles.logoText}>Epistelaris</span>
        </div>

        <div className={styles.userCard}>
          <div className={styles.userAvatar}>{initials}</div>
          <div className={styles.userInfo}>
            <div className={styles.userName}>{displayName}</div>
            <div className={styles.userPlan}>
              {isParticipant ? 'Participante' : user?.role === 'ADMIN' ? 'Equipo Epistelaris' : 'Investigador'}
            </div>
          </div>
          <div className={styles.userChevron}>
            <IconChevron />
          </div>
        </div>
      </div>

      {isParticipant ? (
        <ParticipantNav />
      ) : (
        <ResearcherNav experimentCount={experimentCount} isAdmin={user?.role === 'ADMIN'} />
      )}

      <div className={styles.sidebarFooter}>
        <button
          className={styles.navItem}
          onClick={() => navigate('/')}
        >
          <IconHome />
          Menu principal
        </button>
        <button
          className={`${styles.navItem} ${styles.navItemDanger}`}
          onClick={handleLogout}
        >
          <IconLogout />
          Cerrar sesion
        </button>
      </div>
    </aside>
    </>
  )
}
