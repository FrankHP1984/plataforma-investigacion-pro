import { describe, it, expect, vi, afterEach, beforeAll } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { HelmetProvider } from 'react-helmet-async'
import Landing from './Landing'
import { AuthProvider } from '../../context/AuthContext'
import { supabase } from '../../api/client'
import { fetchMe } from '../../api/users'

vi.mock('../../api/client', () => ({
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
vi.mock('../../api/users')

beforeAll(() => {
  // Landing usa IntersectionObserver para animaciones de scroll, no disponible en jsdom.
  globalThis.IntersectionObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  }
})

afterEach(() => vi.restoreAllMocks())

function renderLanding(initialEntries = ['/']) {
  return render(
    <HelmetProvider>
      <MemoryRouter initialEntries={initialEntries}>
        <AuthProvider>
          <Landing />
        </AuthProvider>
      </MemoryRouter>
    </HelmetProvider>
  )
}

describe('Landing — acceso y registro', () => {
  it('inicia sesión con credenciales correctas', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ error: null })
    fetchMe.mockResolvedValue({ id: 1, role: 'RESEARCHER' })

    renderLanding()
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: /^acceder$/i }))
    await user.type(screen.getByLabelText(/^email$/i), 'ana@uni.edu')
    await user.type(screen.getByLabelText(/^contrasena$/i), 'secreto123')
    await user.click(screen.getByRole('button', { name: /^entrar/i }))

    expect(supabase.auth.signInWithPassword).toHaveBeenCalledWith({ email: 'ana@uni.edu', password: 'secreto123' })
  })

  it('muestra un mensaje traducido con credenciales invalidas', async () => {
    supabase.auth.signInWithPassword.mockResolvedValue({ error: { message: 'Invalid login credentials' } })

    renderLanding()
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: /^acceder$/i }))
    await user.type(screen.getByLabelText(/^email$/i), 'ana@uni.edu')
    await user.type(screen.getByLabelText(/^contrasena$/i), 'mala')
    await user.click(screen.getByRole('button', { name: /^entrar/i }))

    expect(await screen.findByText(/email o contraseña incorrectos/i)).toBeInTheDocument()
  })

  it('cambiar a la pestaña de registro muestra el formulario correspondiente', async () => {
    renderLanding()
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: /^acceder$/i }))
    expect(screen.getByRole('button', { name: /^entrar/i })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /^registrarse$/i }))

    expect(screen.getByLabelText(/nombre completo/i)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /crear cuenta gratuita/i })).toBeInTheDocument()
  })

  it('al volver de un enlace de confirmación fallido abre el login con el aviso', async () => {
    renderLanding(['/?error=signup-incomplete'])

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu email está confirmado, pero no pudimos terminar de crear tu cuenta. Inicia sesión para completarla.'
    )
    expect(screen.getByText('Bienvenido de nuevo')).toBeInTheDocument()
  })

  it('ignora códigos de error desconocidos en la URL', () => {
    renderLanding(['/?error=otra-cosa'])

    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})
