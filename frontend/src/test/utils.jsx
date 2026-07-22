import { MemoryRouter } from 'react-router-dom'
import { AuthProvider } from '../context/AuthContext'

// Wrappers para usar como `wrapper` de renderHook/render de RTL, que exige un
// componente ({ children }) => JSX, no una función que reciba children posicional.
export function withRouter({ children }) {
  return <MemoryRouter>{children}</MemoryRouter>
}

export function withAuth({ children }) {
  return (
    <MemoryRouter>
      <AuthProvider>{children}</AuthProvider>
    </MemoryRouter>
  )
}
