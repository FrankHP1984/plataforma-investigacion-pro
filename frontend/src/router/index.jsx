import { Routes, Route, Navigate } from 'react-router-dom'
import { useAuthContext } from '../context/AuthContext'

// Public pages
import Landing           from '../pages/public/Landing'
import ParticipantInvite from '../pages/public/ParticipantInvite'
import AuthCallback      from '../pages/auth/AuthCallback'
import LegalNotice       from '../pages/public/LegalNotice'
import CookiesPolicy     from '../pages/public/CookiesPolicy'
import PrivacyPolicy     from '../pages/public/PrivacyPolicy'

// Researcher pages
import Onboarding          from '../pages/researcher/Onboarding'
import Dashboard           from '../pages/researcher/Dashboard'
import ExperimentDetail    from '../pages/researcher/ExperimentDetail'
import ResponsesAnalytics  from '../pages/researcher/ResponsesAnalytics'
import ProfileResearcher   from '../pages/researcher/ProfileResearcher'
import McpIntegration      from '../pages/researcher/McpIntegration'
import Organizations       from '../pages/researcher/Organizations'
import Invitations         from '../pages/researcher/Invitations'

// Epistelaris (rol ADMIN)
import VerificationReview  from '../pages/admin/VerificationReview'
import AdminUsers          from '../pages/admin/AdminUsers'
import AdminOrganizations  from '../pages/admin/AdminOrganizations'
import AdminAuditLog       from '../pages/admin/AdminAuditLog'

// Participant pages
import DashboardParticipant from '../pages/participant/DashboardParticipant'
import Questionnaire        from '../pages/participant/Questionnaire'
import ProfileParticipant   from '../pages/participant/ProfileParticipant'

// Error pages
import NotFound from '../pages/errors/NotFound'
import AccountSuspended from '../pages/errors/AccountSuspended'

// Una cuenta TESTER es funcionalmente un investigador (ver PLAN_BANCO_DE_PRUEBAS.md): el backend
// ya la admite en los endpoints de RESEARCHER, asi que el router tiene que dejarla pasar igual.
// Sin esto, un TESTER acababa en /404 nada mas iniciar sesion. Lo mismo para ADMIN: el equipo de
// Epistelaris usa la aplicacion como investigador y ademas tiene sus paginas de revision.
const ROLES_EQUIVALENTES = {
  RESEARCHER: ['RESEARCHER', 'TESTER', 'ADMIN'],
}

function PrivateRoute({ children, role }) {
  const { user, isAuthenticated, isLoading } = useAuthContext()

  if (isLoading) return null

  if (!isAuthenticated || !user) {
    return <Navigate to="/" replace />
  }

  if (role && !(ROLES_EQUIVALENTES[role] ?? [role]).includes(user.role)) {
    return <Navigate to="/404" replace />
  }

  return children
}

export default function AppRouter() {
  return (
    <Routes>
      {/* Public */}
      <Route path="/" element={<Landing />} />
      <Route path="/auth/callback" element={<AuthCallback />} />
      <Route path="/invite/:token" element={<ParticipantInvite />} />
      <Route path="/aviso-legal" element={<LegalNotice />} />
      <Route path="/politica-cookies" element={<CookiesPolicy />} />
      <Route path="/politica-privacidad" element={<PrivacyPolicy />} />
      <Route path="/cuenta-suspendida" element={<AccountSuspended />} />

      {/* Researcher */}
      <Route path="/onboarding" element={
        <PrivateRoute role="RESEARCHER"><Onboarding /></PrivateRoute>
      } />
      <Route path="/dashboard" element={
        <PrivateRoute role="RESEARCHER"><Dashboard /></PrivateRoute>
      } />
      <Route path="/experiments" element={
        <PrivateRoute role="RESEARCHER"><Dashboard /></PrivateRoute>
      } />
      <Route path="/experiments/:id" element={
        <PrivateRoute role="RESEARCHER"><ExperimentDetail /></PrivateRoute>
      } />
      <Route path="/experiments/:id/analytics" element={
        <PrivateRoute role="RESEARCHER"><ResponsesAnalytics /></PrivateRoute>
      } />
      <Route path="/profile" element={
        <PrivateRoute role="RESEARCHER"><ProfileResearcher /></PrivateRoute>
      } />
      <Route path="/integracion-ia" element={
        <PrivateRoute role="RESEARCHER"><McpIntegration /></PrivateRoute>
      } />
      <Route path="/organizaciones" element={
        <PrivateRoute role="RESEARCHER"><Organizations /></PrivateRoute>
      } />
      <Route path="/invitaciones" element={
        <PrivateRoute role="RESEARCHER"><Invitations /></PrivateRoute>
      } />

      {/* Epistelaris */}
      <Route path="/admin/verificaciones" element={
        <PrivateRoute role="ADMIN"><VerificationReview /></PrivateRoute>
      } />
      <Route path="/admin/usuarios" element={
        <PrivateRoute role="ADMIN"><AdminUsers /></PrivateRoute>
      } />
      <Route path="/admin/organizaciones" element={
        <PrivateRoute role="ADMIN"><AdminOrganizations /></PrivateRoute>
      } />
      <Route path="/admin/registro" element={
        <PrivateRoute role="ADMIN"><AdminAuditLog /></PrivateRoute>
      } />

      {/* Participant */}
      <Route path="/participant/dashboard" element={
        <PrivateRoute role="PARTICIPANT"><DashboardParticipant /></PrivateRoute>
      } />
      <Route path="/participant/study/:enrollmentId/questionnaire" element={
        <PrivateRoute role="PARTICIPANT"><Questionnaire /></PrivateRoute>
      } />
      <Route path="/participant/profile" element={
        <PrivateRoute role="PARTICIPANT"><ProfileParticipant /></PrivateRoute>
      } />

      {/* Catch-all */}
      <Route path="*" element={<NotFound />} />
    </Routes>
  )
}
