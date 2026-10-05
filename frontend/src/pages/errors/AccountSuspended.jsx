import { useNavigate } from 'react-router-dom'
import { supabase } from '../../api/client'
import styles from './NotFound.module.css'

// Destino de cualquier petición rechazada con code ACCOUNT_SUSPENDED (ver api/client.js). La
// sesión de Supabase sigue abierta, así que se cierra al salir para no volver a caer aquí.
const IconLock = () => (
  <svg width="38" height="38" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round">
    <rect x="4" y="11" width="16" height="10" rx="2" />
    <path d="M8 11V7a4 4 0 0 1 8 0v4" />
  </svg>
)

export default function AccountSuspended() {
  const navigate = useNavigate()

  const salir = async () => {
    try {
      await supabase.auth.signOut()
    } finally {
      navigate('/')
    }
  }

  return (
    <div className={styles.container}>
      <div className={styles.errorPanel}>
        <div className={styles.iconWrap}>
          <div className={styles.icon}>
            <IconLock />
          </div>
        </div>

        <h1 className={styles.errorTitle}>Cuenta suspendida</h1>
        <p className={styles.errorDesc}>
          El equipo de Epistelaris ha suspendido el acceso de esta cuenta. Tus estudios no se han borrado.
          Si crees que es un error, escríbenos desde el formulario de contacto de la página principal.
        </p>

        <div className={styles.actions}>
          <button className={styles.btnPrimary} onClick={salir}>Cerrar sesión</button>
        </div>
      </div>
    </div>
  )
}
