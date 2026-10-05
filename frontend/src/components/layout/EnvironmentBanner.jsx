import { APP_ENVIRONMENT, isProduction } from '../../config/environment'
import styles from './EnvironmentBanner.module.css'

// Franja fija que recuerda en qué entorno se está fuera de producción, para no confundir
// staging con la plataforma real (y viceversa al hacer capturas o pruebas).
export default function EnvironmentBanner() {
  if (isProduction) return null
  return (
    <div className={styles.banner} role="status">
      {APP_ENVIRONMENT === 'staging' ? 'STAGING' : 'LOCAL'} · entorno de pruebas, los datos no son reales
    </div>
  )
}
