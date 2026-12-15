import { useSelector, useDispatch } from 'react-redux'
import { logout } from '../features/auth/authSlice'

export function useAuth() {
  const dispatch = useDispatch()
  const { token, user, loading, error } = useSelector((s) => s.auth)

  return {
    token,
    user,
    loading,
    error,
    isAuthenticated: !!token,
    isAdmin: user?.role === 'ADMIN' || user?.role === 'SUPERADMIN',
    logout: () => dispatch(logout()),
  }
}
