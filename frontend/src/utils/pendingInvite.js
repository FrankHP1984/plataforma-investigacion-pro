// Invitacion a medio completar mientras la persona confirma su correo.
//
// Si Supabase exige confirmar el email, signUp no devuelve sesion: la persona sale de la pagina,
// abre el correo y vuelve por /auth/callback. Sin esto se perdia el token y AuthCallback la daba de
// alta como investigadora. Se guarda solo lo imprescindible (nada de contrasenas) y caduca en un dia.

const KEY = 'epistelaris.pendingInvite'
const MAX_AGE_MS = 24 * 60 * 60 * 1000

export function savePendingInvite({ token, firstName, lastName, consentVersionId }) {
  try {
    localStorage.setItem(KEY, JSON.stringify({
      token, firstName, lastName, consentVersionId: consentVersionId ?? null, savedAt: Date.now(),
    }))
  } catch {
    // Sin almacenamiento el flujo sigue funcionando: al volver, la persona repasa el consentimiento.
  }
}

export function readPendingInvite(token) {
  try {
    const data = JSON.parse(localStorage.getItem(KEY) || 'null')
    if (!data || Date.now() - data.savedAt > MAX_AGE_MS) return null
    if (token && data.token !== token) return null
    return data
  } catch {
    return null
  }
}

export function clearPendingInvite() {
  try {
    localStorage.removeItem(KEY)
  } catch {
    // nada que limpiar
  }
}
