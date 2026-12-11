import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { useAuthContext } from '../context/AuthContext'
import { useAuth, EMAIL_YA_REGISTRADO } from './useAuth'
import { supabase } from '../api/client'
import { fetchMe, syncUser, updateProfile } from '../api/users'
import { withAuth } from '../test/utils'

vi.mock('../api/client', () => ({
  supabase: {
    auth: {
      signUp: vi.fn(),
      signInWithPassword: vi.fn(),
      signOut: vi.fn(),
      getSession: vi.fn().mockResolvedValue({ data: { session: null } }),
      onAuthStateChange: vi.fn().mockReturnValue({ data: { subscription: { unsubscribe: vi.fn() } } }),
    },
  },
}))
vi.mock('../api/users')

afterEach(() => { vi.clearAllMocks(); vi.restoreAllMocks() })

function useAuthAndContext() {
  return { auth: useAuth(), ctx: useAuthContext() }
}

describe('useAuth', () => {
  it('login exitoso guarda el perfil y navega al dashboard del investigador', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ error: null })
    fetchMe.mockResolvedValue({ id: 1, role: 'RESEARCHER' })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'a@a.com', password: 'x' })
    })

    expect(result.current.ctx.user).toEqual({ id: 1, role: 'RESEARCHER' })
    expect(result.current.auth.error).toBeNull()
  })

  it('login exitoso de un participante no lanza error (destino distinto)', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ error: null })
    fetchMe.mockResolvedValue({ id: 2, role: 'PARTICIPANT' })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'p@p.com', password: 'x' })
    })

    expect(result.current.ctx.user).toEqual({ id: 2, role: 'PARTICIPANT' })
  })

  it('login con credenciales invalidas muestra un mensaje traducido', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ error: { message: 'Invalid login credentials' } })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'a@a.com', password: 'bad' })
    })

    expect(result.current.auth.error).toBe('Email o contraseña incorrectos.')
  })

  it('login con email no confirmado muestra el mensaje correspondiente', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ error: { message: 'Email not confirmed' } })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'a@a.com', password: 'x' })
    })

    expect(result.current.auth.error).toContain('confirmar tu email')
  })

  it('register exitoso sincroniza el perfil como RESEARCHER', async () => {
    supabase.auth.signUp.mockResolvedValue({ data: { session: {} }, error: null })
    syncUser.mockResolvedValue()
    updateProfile.mockResolvedValue()
    fetchMe.mockResolvedValue({ id: 3, role: 'RESEARCHER' })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.register({
        email: 'nuevo@a.com', password: 'x', name: 'Ana Pérez', institution: 'UNED',
      })
    })

    expect(syncUser).toHaveBeenCalledWith('RESEARCHER', 'Ana', 'Pérez')
    expect(updateProfile).toHaveBeenCalledWith({ institution: 'UNED' })
    expect(result.current.ctx.user).toEqual({ id: 3, role: 'RESEARCHER' })
  })

  it('register con conflicto 409 recupera el perfil existente igualmente', async () => {
    supabase.auth.signUp.mockResolvedValue({ data: { session: {} }, error: null })
    // Así llega el error tras pasar por el interceptor de api/client.js
    syncUser.mockRejectedValue(Object.assign(new Error('Conflict'), { status: 409 }))
    fetchMe.mockResolvedValue({ id: 4, role: 'RESEARCHER' })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.register({ email: 'ya@existe.com', password: 'x', name: 'Ya Existe' })
    })

    expect(result.current.ctx.user).toEqual({ id: 4, role: 'RESEARCHER' })
    expect(result.current.auth.error).toBeNull()
  })

  it('register con un email que ya tiene cuenta avisa en vez de decir que se envió el correo', async () => {
    // Supabase no da error: devuelve un usuario sin identidades y no envía nada
    supabase.auth.signUp.mockResolvedValue({ data: { user: { identities: [] }, session: null }, error: null })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.register({ email: 'ya@existe.com', password: 'x', name: 'Ya Existe' })
    })

    expect(result.current.auth.error).toBe(EMAIL_YA_REGISTRADO)
    expect(result.current.auth.registeredEmail).toBeNull()
    expect(syncUser).not.toHaveBeenCalled()
  })

  it('register que exige confirmar el email muestra el aviso de correo enviado', async () => {
    supabase.auth.signUp.mockResolvedValue({ data: { user: { identities: [{ id: 'i1' }] }, session: null }, error: null })

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.register({ email: 'nuevo@a.com', password: 'x', name: 'Ana', institution: 'UNED' })
    })

    expect(result.current.auth.registeredEmail).toBe('nuevo@a.com')
    expect(result.current.auth.error).toBeNull()
    expect(supabase.auth.signUp).toHaveBeenCalledWith(expect.objectContaining({
      options: expect.objectContaining({ data: { name: 'Ana', institution: 'UNED' } }),
    }))
  })

  it('login de una cuenta confirmada sin alta en el backend la completa con sus metadatos', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({
      data: { user: { user_metadata: { name: 'Ana Pérez', institution: 'UNED' } } },
      error: null,
    })
    fetchMe
      .mockRejectedValueOnce(Object.assign(new Error('User not found'), { status: 404 }))
      .mockResolvedValueOnce({ id: 5, role: 'RESEARCHER' })
    syncUser.mockResolvedValue()
    updateProfile.mockResolvedValue()

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'ana@a.com', password: 'x' })
    })

    expect(syncUser).toHaveBeenCalledWith('RESEARCHER', 'Ana', 'Pérez')
    expect(updateProfile).toHaveBeenCalledWith({ institution: 'UNED' })
    expect(result.current.ctx.user).toEqual({ id: 5, role: 'RESEARCHER' })
    expect(result.current.auth.error).toBeNull()
  })

  it('login no intenta dar de alta si el backend falla por otro motivo', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ data: { user: {} }, error: null })
    fetchMe.mockRejectedValue(Object.assign(new Error('Error interno'), { status: 500 }))

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'ana@a.com', password: 'x' })
    })

    expect(syncUser).not.toHaveBeenCalled()
    expect(result.current.auth.error).toBe('Error interno')
  })

  it('login sin alta en el backend con una invitación pendiente no crea un investigador', async () => {
    localStorage.setItem('epistelaris.pendingInvite', JSON.stringify({ token: 'tok-1', savedAt: Date.now() }))
    supabase.auth.signInWithPassword.mockResolvedValue({ data: { user: { user_metadata: { name: 'Pepa' } } }, error: null })
    fetchMe.mockRejectedValue(Object.assign(new Error('User not found'), { status: 404 }))

    const { result } = renderHook(() => useAuthAndContext(), { wrapper: withAuth })
    await waitFor(() => expect(result.current.ctx.isLoading).toBe(false))

    await act(async () => {
      await result.current.auth.login({ email: 'pepa@a.com', password: 'x' })
    })

    expect(syncUser).not.toHaveBeenCalled()
    expect(result.current.auth.error).toBeNull()
    localStorage.removeItem('epistelaris.pendingInvite')
  })
})
