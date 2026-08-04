import { describe, it, expect, vi, afterEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Dashboard from './Dashboard'
import { AuthProvider } from '../../context/AuthContext'
import * as experimentsApi from '../../api/experiments'

vi.mock('../../api/experiments')
vi.mock('../../api/client', () => ({
  supabase: {
    auth: {
      getSession: vi.fn().mockResolvedValue({ data: { session: { access_token: 'x' } } }),
      onAuthStateChange: vi.fn().mockReturnValue({ data: { subscription: { unsubscribe: vi.fn() } } }),
    },
  },
}))
vi.mock('../../api/users', () => ({
  fetchMe: vi.fn().mockResolvedValue({ id: 1, role: 'RESEARCHER', name: 'Ana' }),
}))

afterEach(() => vi.restoreAllMocks())

function renderDashboard() {
  return render(
    <MemoryRouter>
      <AuthProvider>
        <Dashboard />
      </AuthProvider>
    </MemoryRouter>
  )
}

describe('Dashboard — modal Nuevo experimento', () => {
  it('explica que Entre grupos puede contener pretest, postest y seguimientos', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [] })

    renderDashboard()
    const user = userEvent.setup()

    await user.click((await screen.findAllByRole('button', { name: /nuevo experimento/i }))[0])

    expect(screen.getByLabelText(/estrategia principal de ejecución/i)).toBeInTheDocument()
    expect(screen.getByText(/elige Entre grupos aunque también haya pretest/i)).toBeInTheDocument()
  })

  it('enviar con titulo vacio muestra el error de validación sin llamar a la API', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [] })

    renderDashboard()
    const user = userEvent.setup()

    await user.click((await screen.findAllByRole('button', { name: /nuevo experimento/i }))[0])
    await user.click(screen.getByRole('button', { name: /crear experimento/i }))

    expect(await screen.findByText(/es obligatorio/i)).toBeInTheDocument()
    expect(experimentsApi.createExperiment).not.toHaveBeenCalled()
  })

  it('enviar con datos validos crea el experimento y cierra el modal', async () => {
    experimentsApi.getMyExperiments.mockResolvedValue({ content: [] })
    experimentsApi.createExperiment.mockResolvedValue({ id: 1, title: 'Mi estudio', designType: 'PRETEST_POSTTEST' })

    renderDashboard()
    const user = userEvent.setup()

    await user.click((await screen.findAllByRole('button', { name: /nuevo experimento/i }))[0])
    await user.type(screen.getByLabelText(/titulo del experimento/i), 'Mi estudio')
    await user.click(screen.getByRole('button', { name: /crear experimento/i }))

    expect(experimentsApi.createExperiment).toHaveBeenCalledWith(
      expect.objectContaining({ title: 'Mi estudio', designType: 'PRETEST_POSTTEST' })
    )
    expect(screen.queryByRole('button', { name: /crear experimento/i })).not.toBeInTheDocument()
  })
})
