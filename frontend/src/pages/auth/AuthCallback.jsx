import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { supabase } from '../../api/client'
import { useAuthContext } from '../../context/AuthContext'
import { syncUser, fetchMe } from '../../api/users'
import { syncResearcher } from '../../api/researcherSignup'
import { readPendingInvite } from '../../utils/pendingInvite'

export default function AuthCallback() {
  const [status, setStatus] = useState('processing')
  const [error, setError] = useState(null)
  const navigate = useNavigate()
  const { setUser } = useAuthContext()

  useEffect(() => {
    const confirmar = async () => {
      let session = null
      try {
        // Al cargar esta página, supabase-js ya detecta el access_token del hash
        // de la URL por su cuenta (detectSessionInUrl) y lo retira del hash antes
        // de que podamos leerlo nosotros mismos, así que no lo parseamos a mano:
        // preguntamos directamente por la sesión que la librería ya estableció.
        const hashParams = new URLSearchParams(window.location.hash.substring(1))
        const errorDescription = hashParams.get('error_description')
        if (errorDescription) {
          throw new Error(errorDescription.replace(/\+/g, ' '))
        }

        const { data, error: sessionError } = await supabase.auth.getSession()
        if (sessionError) throw sessionError
        session = data.session

        if (!session) {
          // La detección puede tardar un instante en completarse tras el redirect
          session = await new Promise((resolve) => {
            const { data: subscription } = supabase.auth.onAuthStateChange((_event, s) => {
              if (s) {
                subscription.subscription.unsubscribe()
                resolve(s)
              }
            })
            setTimeout(() => {
              subscription.subscription.unsubscribe()
              resolve(null)
            }, 5000)
          })
        }

        if (!session) throw new Error('No se pudo establecer la sesión')
      } catch (err) {
        console.error('Error en callback de autenticación:', err)
        setError('El enlace de confirmación no es válido o ha caducado.')
        setStatus('error')
        setTimeout(() => navigate('/?error=confirmation-failed'), 3000)
        return
      }

      // A partir de aquí el email YA está confirmado en Supabase: si algo falla, el usuario
      // debe saber que basta con iniciar sesión (el login completa el alta pendiente).
      // Vuelta desde el correo de confirmación de alguien que se estaba inscribiendo con una
      // invitación: se da de alta como PARTICIPANTE y vuelve a la invitación para terminar.
      const inviteToken = new URLSearchParams(window.location.search).get('invite')
        || readPendingInvite()?.token
      try {
        if (inviteToken) {
          const pending = readPendingInvite(inviteToken)
          const profile = await syncUser('PARTICIPANT', pending?.firstName || '', pending?.lastName || '')
            .then(() => fetchMe())
          setUser(profile)
          setStatus('success')
          setTimeout(() => navigate(`/invite/${encodeURIComponent(inviteToken)}`), 1000)
          return
        }

        let profile
        try {
          profile = await fetchMe()
        } catch (err) {
          if (err.status !== 404) throw err
          // El usuario aún no existe en el backend, lo sincronizamos. Sin invitación de por
          // medio (ver arriba), quien se registra es un investigador.
          await syncResearcher(session.user?.user_metadata)
          profile = await fetchMe()
          setUser(profile)
          setStatus('success')
          setTimeout(() => navigate('/onboarding'), 1000)
          return
        }
        setUser(profile)
        setStatus('success')
        const destino = profile.role === 'PARTICIPANT' ? '/participant/dashboard' : '/dashboard'
        setTimeout(() => navigate(destino), 1000)
      } catch (err) {
        console.error('Error completando el alta tras confirmar el email:', err)
        setStatus('error')
        if (inviteToken) {
          // La página de la invitación tiene su propio acceso y termina la inscripción
          setError('Tu email está confirmado, pero no pudimos terminar la inscripción. Vuelve a la invitación e inicia sesión para completarla.')
          setTimeout(() => navigate(`/invite/${encodeURIComponent(inviteToken)}`), 3000)
        } else {
          setError('Tu email está confirmado, pero no pudimos terminar de crear tu cuenta. Inicia sesión para completarla.')
          setTimeout(() => navigate('/?error=signup-incomplete'), 3000)
        }
      }
    }

    confirmar()
  }, [navigate, setUser])

  if (status === 'processing') {
    return (
      <div style={{ 
        display: 'flex', 
        flexDirection: 'column',
        alignItems: 'center', 
        justifyContent: 'center', 
        minHeight: '100vh',
        gap: '1rem',
        color: 'var(--text)'
      }}>
        <div style={{ fontSize: '2rem' }}>⏳</div>
        <div>Confirmando tu email...</div>
      </div>
    )
  }

  if (status === 'success') {
    return (
      <div style={{ 
        display: 'flex', 
        flexDirection: 'column',
        alignItems: 'center', 
        justifyContent: 'center', 
        minHeight: '100vh',
        gap: '1rem',
        color: 'var(--text)'
      }}>
        <div style={{ fontSize: '2rem' }}>✅</div>
        <div>¡Email confirmado!</div>
        <div style={{ opacity: 0.7 }}>Redirigiendo...</div>
      </div>
    )
  }

  if (status === 'error') {
    return (
      <div style={{ 
        display: 'flex', 
        flexDirection: 'column',
        alignItems: 'center', 
        justifyContent: 'center', 
        minHeight: '100vh',
        gap: '1rem',
        color: 'var(--text)'
      }}>
        <div style={{ fontSize: '2rem' }}>❌</div>
        <div>Error al confirmar el email</div>
        <div style={{ opacity: 0.7, maxWidth: '400px', textAlign: 'center' }}>
          {error}
        </div>
        <div style={{ opacity: 0.5, fontSize: '0.875rem' }}>
          Redirigiendo al inicio...
        </div>
      </div>
    )
  }

  return null
}
