import { Suspense, useEffect, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { FiMenu } from 'react-icons/fi'
import Sidebar, { ADMIN_NAV_GROUPS } from '../components/layout/Sidebar'
import UserActions from '../components/layout/UserActions'
import AppSpinner from '../components/common/AppSpinner'
import { injectReducer } from '../app/store'
import adminReducer from '../features/admin/adminSlice'

// Yönetim verisi ancak panel açılınca store'a eklenir; ziyaretçi bu kodu indirmez.
injectReducer('admin', adminReducer)

function pageTitle(pathname) {
  const items = ADMIN_NAV_GROUPS.flatMap(g => g.items)
  const match = items.find(i => (i.end ? pathname === i.to : pathname === i.to || pathname.startsWith(`${i.to}/`)))
  return match?.label || 'Admin Panel'
}

export default function AdminLayout() {
  const { pathname } = useLocation()
  const [sidebarOpen, setSidebarOpen] = useState(false)

  useEffect(() => { setSidebarOpen(false) }, [pathname])

  return (
    <div className="admin-layout">
      <Sidebar open={sidebarOpen} />
      {sidebarOpen && <div className="ct-sidebar-backdrop" onClick={() => setSidebarOpen(false)} />}
      <div className="admin-main">
        <div className="admin-topbar">
          <button className="btn-ghost-ct ct-mobile-only" onClick={() => setSidebarOpen(o => !o)} title="Menü" aria-label="Menü">
            <FiMenu size={17} />
          </button>
          <div style={{ flex: 1, minWidth: 0 }}>
            <h2 style={{ fontSize: '1rem', fontWeight: 700, color: 'var(--ct-text-muted)', margin: 0 }}>{pageTitle(pathname)}</h2>
          </div>
          <UserActions />
        </div>
        <div className="admin-content">
          <Suspense fallback={<AppSpinner />}>
            <Outlet />
          </Suspense>
        </div>
      </div>
    </div>
  )
}
