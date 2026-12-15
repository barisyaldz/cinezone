import { Suspense } from 'react'
import { Outlet, NavLink } from 'react-router-dom'
import AppSpinner from '../components/common/AppSpinner'
import logo from '../assets/logo.png'

export default function AuthLayout() {
  return (
    <div style={{
      minHeight: '100vh',
      display: 'flex',
      flexDirection: 'column',
      alignItems: 'center',
      justifyContent: 'center',
      background: 'radial-gradient(ellipse at top, #1a0a2e 0%, var(--ct-bg) 70%)',
      padding: '2rem',
    }}>
      <NavLink to="/" style={{ marginBottom: '2rem', display: 'inline-block' }}>
        <img src={logo} alt="CineZone" style={{ height: 56, width: 'auto' }} />
      </NavLink>
      <Suspense fallback={<AppSpinner />}>
        <Outlet />
      </Suspense>
    </div>
  )
}
