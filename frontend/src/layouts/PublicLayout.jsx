import { Suspense } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import Navbar from '../components/layout/Navbar'
import AppSpinner from '../components/common/AppSpinner'
import Footer from '../components/layout/Footer'
import GlobalFilterSidebar from '../components/layout/GlobalFilterSidebar'

const SIDEBAR_PATHS = ['/', '/browse', '/search', '/trending', '/top-rated', '/new-releases']

function useSidebarVisible() {
  const { pathname } = useLocation()
  if (SIDEBAR_PATHS.includes(pathname)) return true
  if (pathname.startsWith('/genre/')) return true
  return false
}

export default function PublicLayout() {
  const showSidebar = useSidebarVisible()

  return (
    <div style={{ display: 'flex', flexDirection: 'column', minHeight: '100vh' }}>
      <Navbar />
      <div className="ct-public-body">
        {showSidebar && (
          <div className="ct-filter-column">
            <GlobalFilterSidebar />
          </div>
        )}
        <main style={{ flex: 1, minWidth: 0 }}>
          <Suspense fallback={<AppSpinner />}>
            <Outlet />
          </Suspense>
        </main>
      </div>
      <Footer />
    </div>
  )
}
