import { Navigate, useLocation } from 'react-router-dom'
import { useSelector } from 'react-redux'

export function PrivateRoute({ children }) {
  const { token } = useSelector((s) => s.auth)
  const location = useLocation()
  if (!token) return <Navigate to="/login" state={{ from: location }} replace />
  return children
}

export function AdminRoute({ children }) {
  const { token, user } = useSelector((s) => s.auth)
  const location = useLocation()
  if (!token) return <Navigate to="/login" state={{ from: location }} replace />
  if (user?.role !== 'ADMIN' && user?.role !== 'SUPERADMIN') return <Navigate to="/" replace />
  return children
}

/** İşlem geçmişi gibi yalnız site yöneticisinin gördüğü sayfalar (AdminRoute'un içinde). */
export function SuperAdminRoute({ children }) {
  const { user } = useSelector((s) => s.auth)
  if (user?.role !== 'SUPERADMIN') return <Navigate to="/admin" replace />
  return children
}

/** Giriş yapılınca gelinen sayfaya, yöneticiyse panele gider. */
export function GuestRoute({ children }) {
  const { token, user } = useSelector((s) => s.auth)
  const { state } = useLocation()
  if (token) {
    const isAdmin = user?.role === 'ADMIN' || user?.role === 'SUPERADMIN'
    const target = state?.from ? `${state.from.pathname.replace(/^[\\/]+/, '/')}${state.from.search || ''}` : isAdmin ? '/admin' : '/'
    return <Navigate to={target} replace />
  }
  return children
}
