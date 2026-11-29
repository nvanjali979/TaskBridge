import { Navigate, Outlet, useLocation } from 'react-router'
import type { Role } from '../../api/types'
import { PageLoader } from '../../components/PageLoader'
import { homePathFor, useAuth } from './authContext'

/** Route guard: renders child routes only for signed-in users with one of the given roles. */
export function RequireRole({ roles }: { roles: Role[] }) {
  const { user, status } = useAuth()
  const location = useLocation()

  if (status === 'loading') return <PageLoader />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  if (!roles.includes(user.role)) return <Navigate to={homePathFor(user.role)} replace />
  return <Outlet />
}
