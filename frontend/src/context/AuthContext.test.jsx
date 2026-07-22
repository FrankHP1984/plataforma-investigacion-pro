import { describe, it, expect, vi, afterEach } from 'vitest'
import { renderHook, waitFor, act } from '@testing-library/react'
import { AuthProvider, useAuthContext } from './AuthContext'
import { supabase } from '../api/client'
import { fetchMe } from '../api/users'

vi.mock('../api/client', () => ({
  supabase: {
    auth: {
      signOut: vi.fn(),
      getSession: vi.fn(),
      onAuthStateChange: vi.fn(),
    },
  },
}))
vi.mock('../api/users')

afterEach(() => vi.restoreAllMocks())

function wrapper({ children }) {
  return <AuthProvider>{children}</AuthProvider>
}

describe('AuthContext', () => {
  it('sin sesión activa, termina de cargar con user=null', async () => {
    supabase.auth.getSession.mockResolvedValue({ data: { session: null } })
    supabase.auth.onAuthStateChange.mockReturnValue({ data: { subscription: { unsubscribe: vi.fn() } } })

    const { result } = renderHook(() => useAuthContext(), { wrapper })

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.user).toBeNull()
    expect(result.current.isAuthenticated).toBe(false)
  })

  it('con sesión activa, carga el perfil del usuario', async () => {
    supabase.auth.getSession.mockResolvedValue({ data: { session: { access_token: 'x' } } })
    supabase.auth.onAuthStateChange.mockReturnValue({ data: { subscription: { unsubscribe: vi.fn() } } })
    fetchMe.mockResolvedValue({ id: 1, role: 'RESEARCHER' })

    const { result } = renderHook(() => useAuthContext(), { wrapper })

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.user).toEqual({ id: 1, role: 'RESEARCHER' })
    expect(result.current.isAuthenticated).toBe(true)
  })

  it('el evento SIGNED_OUT limpia el usuario', async () => {
    supabase.auth.getSession.mockResolvedValue({ data: { session: { access_token: 'x' } } })
    fetchMe.mockResolvedValue({ id: 1, role: 'RESEARCHER' })
    let authChangeCallback
    supabase.auth.onAuthStateChange.mockImplementation((cb) => {
      authChangeCallback = cb
      return { data: { subscription: { unsubscribe: vi.fn() } } }
    })

    const { result } = renderHook(() => useAuthContext(), { wrapper })
    await waitFor(() => expect(result.current.user).toEqual({ id: 1, role: 'RESEARCHER' }))

    act(() => authChangeCallback('SIGNED_OUT'))

    expect(result.current.user).toBeNull()
  })

  it('logout llama a supabase.auth.signOut y limpia el usuario', async () => {
    supabase.auth.getSession.mockResolvedValue({ data: { session: null } })
    supabase.auth.onAuthStateChange.mockReturnValue({ data: { subscription: { unsubscribe: vi.fn() } } })
    supabase.auth.signOut.mockResolvedValue()

    const { result } = renderHook(() => useAuthContext(), { wrapper })
    await waitFor(() => expect(result.current.isLoading).toBe(false))

    await act(async () => {
      await result.current.logout()
    })

    expect(supabase.auth.signOut).toHaveBeenCalled()
    expect(result.current.user).toBeNull()
  })
})
