import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { supabase } from '../api/client'
import { fetchMe } from '../api/users'
import { syncResearcher } from '../api/researcherSignup'
import { readPendingInvite } from '../utils/pendingInvite'
import { useAuthContext } from '../context/AuthContext'

export const EMAIL_YA_REGISTRADO =
  'Este email ya tiene una cuenta. Inicia sesión o, si no recuerdas la contraseña, recupérala.'

// Con la confirmación por email activa, Supabase NO devuelve error al registrar un email que
// ya existe (para no revelar qué emails tienen cuenta): devuelve un usuario sin identidades y
// no envía ningún correo. Sin esta comprobación la app decía "te hemos enviado un enlace"
// aunque ese correo nunca iba a llegar.
const esEmailYaRegistrado = (user) => Array.isArray(user?.identities) && user.identities.length === 0

export function useAuth() {
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [registeredEmail, setRegisteredEmail] = useState(null)
  const navigate = useNavigate()
  const { setUser, logout } = useAuthContext()

  const clearError = () => setError(null)
  const clearRegisteredEmail = () => setRegisteredEmail(null)

  // Registro solo para investigadores (los participantes se invitan)
  const register = async ({ email, password, name, institution }) => {
    setLoading(true)
    setError(null)
    try {
      const { data, error: signUpError } = await supabase.auth.signUp({
        email,
        password,
        options: {
          // La institución se guarda también en Supabase para no perderla cuando el alta en el
          // backend se completa más tarde, desde el enlace de confirmación (AuthCallback).
          data: { name, institution: institution?.trim() || undefined },
          emailRedirectTo: `${window.location.origin}/auth/callback`
        }
      })
      if (signUpError) throw signUpError

      if (esEmailYaRegistrado(data?.user)) {
        setError(EMAIL_YA_REGISTRADO)
        return
      }

      // Sin sesión = Supabase exige confirmar el email: el alta en el backend la completa
      // AuthCallback cuando el usuario pulse el enlace.
      if (!data?.session) {
        setRegisteredEmail(email)
        return
      }

      await syncResearcher({ name, institution })

      const profile = await fetchMe()
      setUser(profile)
      navigate('/onboarding')
    } catch (err) {
      console.error('Error en el registro:', err.message)
      // El interceptor de api/client.js expone el código como err.status
      if ((err.status ?? err.response?.status) === 409) {
        try {
          const profile = await fetchMe()
          setUser(profile)
          navigate('/onboarding')
          return
        } catch (_) {
          // Si fetchMe también falla, hacemos logout normal
        }
      }
      await logout()
      const msg = err.message || ''
      // Con la confirmación por email desactivada, Supabase sí devuelve este error
      setError(msg.includes('User already registered')
        ? EMAIL_YA_REGISTRADO
        : (msg || 'Error al registrar la cuenta.'))
    } finally {
      setLoading(false)
    }
  }

  const login = async ({ email, password }) => {
    setLoading(true)
    setError(null)
    try {
      const { data, error: signInError } = await supabase.auth.signInWithPassword({ email, password })
      if (signInError) throw signInError

      let profile
      try {
        profile = await fetchMe()
      } catch (err) {
        if (err.status !== 404) throw err
        // Cuenta confirmada en Supabase pero sin alta en el backend: pasa si el enlace de
        // confirmación funcionó pero AuthCallback no pudo completar el alta (backend caído,
        // red...). Sin esto, la cuenta quedaba bloqueada: ni registro ni login la recuperaban.
        const pendingInvite = readPendingInvite()
        if (pendingInvite?.token) {
          // Se estaba inscribiendo como participante: la invitación termina el alta con ese rol
          navigate(`/invite/${encodeURIComponent(pendingInvite.token)}`)
          return
        }
        await syncResearcher(data?.user?.user_metadata)
        profile = await fetchMe()
        setUser(profile)
        navigate('/onboarding')
        return
      }
      setUser(profile)

      const destino = profile.role === 'PARTICIPANT' ? '/participant/dashboard' : '/dashboard'
      navigate(destino)
    } catch (err) {
      const msg = err.message || ''
      if (msg.includes('Email not confirmed')) {
        setError('Necesitas confirmar tu email antes de entrar. Revisa tu bandeja de entrada.')
      } else if (msg.includes('Invalid login credentials')) {
        setError('Email o contraseña incorrectos.')
      } else {
        setError(msg || 'No se pudo iniciar sesión.')
      }
    } finally {
      setLoading(false)
    }
  }

  const handleLogout = async () => {
    await logout()
    navigate('/')
  }

  return { login, register, logout: handleLogout, loading, error, clearError, registeredEmail, clearRegisteredEmail }
}
