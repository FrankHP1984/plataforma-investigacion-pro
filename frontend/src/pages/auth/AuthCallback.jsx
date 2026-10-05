import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { supabase } from '../../api/client'
import { useAuthContext } from '../../context/AuthContext'
import { syncUser, fetchMe } from '../../api/users'
import { readPendingInvite } from '../../utils/pendingInvite'

export default function AuthCallback() {
  const [status, setStatus] = useState('processing')
  const [error, setError] = useState(null)
  const navigate = useNavigate()
  const { setUser } = useAuthContext()

  useEffect(() => {
    const confirmar = async () => {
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

        let { data: { session }, error: sessionError } = await supabase.auth.getSession()
        if (sessionError) throw sessionError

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

        // Vuelta desde el correo de confirmación de alguien que se estaba inscribiendo con una
        // invitación: se da de alta como PARTICIPANTE y vuelve a la invitación para terminar.
        const inviteToken = new URLSearchParams(window.location.search).get('invite')
          || readPendingInvite()?.token
        if (inviteToken) {
          const pending = readPendingInvite(inviteToken)
          const profile = await syncUser('PARTICIPANT', pending?.firstName || '', pending?.lastName || '')
            .then(() => fetchMe())
          setUser(profile)
          setStatus('success')
          setTimeout(() => navigate(`/invite/${encodeURIComponent(inviteToken)}`), 1000)
          return
        }

        try {
          const profile = await fetchMe()
          setUser(profile)
          setStatus('success')
          const destino = profile.role === 'PARTICIPANT' ? '/participant/dashboard' : '/dashboard'
          setTimeout(() => navigate(destino), 1000)
        } catch {
          // El usuario aún no existe en el backend, lo sincronizamos
          // Los participantes se invitan, así que aquí siempre es un investigador
          await syncUser('RESEARCHER')
          const profile = await fetchMe()
          setUser(profile)
          setStatus('success')
          setTimeout(() => navigate('/onboarding'), 1000)
        }
      } catch (err) {
        console.error('Error en callback de autenticación:', err)
        setError(err.message || 'Error al confirmar el email')
        setStatus('error')
        setTimeout(() => navigate('/?error=confirmation-failed'), 3000)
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
