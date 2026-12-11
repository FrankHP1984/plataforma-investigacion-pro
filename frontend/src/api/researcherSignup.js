import { syncUser, updateProfile } from './users'

// Da de alta (o completa) en el backend a un investigador a partir de los datos que se
// guardaron en Supabase al registrarse (user_metadata: name, institution). Se usa en los
// tres puntos por los que puede terminar un registro: el propio formulario (si Supabase
// devuelve sesión al momento), el enlace de confirmación por email y, como red de
// seguridad, el login de una cuenta confirmada en Supabase que nunca llegó al backend.
export async function syncResearcher(metadata = {}) {
  const partes = (metadata?.name || '').trim().split(/\s+/)
  await syncUser('RESEARCHER', partes[0] || '', partes.slice(1).join(' ') || '')

  const institution = metadata?.institution?.trim()
  if (institution) {
    await updateProfile({ institution })
  }
}
