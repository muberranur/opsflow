import { Navigate, Outlet, useLocation } from 'react-router'
import { useAuth } from './AuthContext'

// Giriş yapılmamışsa login sayfasına yönlendirir, sonra kaldığı sayfaya döner
export function RequireAuth() {
  const { isAuthenticated } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }
  return <Outlet />
}

// Yalnızca Admin'in görebileceği sayfalar
export function RequireAdmin() {
  const { isAdmin } = useAuth()
  return isAdmin ? <Outlet /> : <Navigate to="/" replace />
}
