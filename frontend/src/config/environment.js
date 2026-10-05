// Entorno de esta compilación del frontend: production, staging o local (VITE_APP_ENVIRONMENT,
// fijado en el servicio de Render de cada entorno). Si falta se asume production, igual que en
// el backend (APP_ENVIRONMENT): olvidarla nunca debe sacar herramientas de pruebas al público.
const raw = (import.meta.env.VITE_APP_ENVIRONMENT || 'production').trim().toLowerCase()

export const APP_ENVIRONMENT = ['production', 'staging', 'local'].includes(raw) ? raw : 'production'

export const isProduction = APP_ENVIRONMENT === 'production'

// El Banco de Pruebas y el rol TESTER solo existen fuera de producción.
export const isTestBenchEnabled = !isProduction
