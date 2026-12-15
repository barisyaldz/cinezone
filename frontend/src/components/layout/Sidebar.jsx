import { Link, NavLink } from 'react-router-dom'
import { FiGrid, FiUsers, FiFilm, FiMessageSquare, FiBarChart2, FiHome, FiFlag, FiLifeBuoy, FiAward, FiTarget, FiSlash, FiDownload, FiList } from 'react-icons/fi'
import { useEffect, useState } from 'react'
import { useSelector } from 'react-redux'
import { getAdminReportsPendingCount } from '../../api/reportsApi'
import { getStaffOpenCount } from '../../api/supportApi'
import logo from '../../assets/logo.png'

export const ADMIN_NAV_GROUPS = [
  {
    items: [
      { to: '/admin', label: 'Genel Bakış', icon: FiGrid, end: true },
      { to: '/admin/stats', label: 'İstatistikler', icon: FiBarChart2 },
    ],
  },
  {
    title: 'Topluluk',
    items: [
      { to: '/admin/users', label: 'Kullanıcılar', icon: FiUsers },
      { to: '/admin/reports', label: 'Şikâyetler', icon: FiFlag, badge: 'reports' },
      { to: '/admin/sanctions', label: 'Yaptırımlar', icon: FiSlash },
      { to: '/admin/support', label: 'Destek Talepleri', icon: FiLifeBuoy, badge: 'support' },
    ],
  },
  {
    title: 'İçerik',
    items: [
      { to: '/admin/videos', label: 'Videolar', icon: FiFilm },
      { to: '/admin/tmdb', label: "TMDB'den Ekle", icon: FiDownload },
      { to: '/admin/comments', label: 'Yorumlar', icon: FiMessageSquare },
    ],
  },
  {
    title: 'Oyunlaştırma',
    items: [
      { to: '/admin/quests', label: 'Görevler', icon: FiTarget },
      { to: '/admin/tags', label: 'Unvanlar', icon: FiAward },
    ],
  },
  {
    title: 'Güvenlik',
    superAdminOnly: true,
    items: [
      { to: '/admin/audit', label: 'İşlem Geçmişi', icon: FiList },
    ],
  },
]

export default function Sidebar({ open = false }) {
  const isSuperAdmin = useSelector(s => s.auth.user?.role === 'SUPERADMIN')
  const [counts, setCounts] = useState({ reports: 0, support: 0 })

  useEffect(() => {
    const load = () => {
      getAdminReportsPendingCount().then(r => setCounts(c => ({ ...c, reports: r.data.count }))).catch(() => {})
      getStaffOpenCount().then(r => setCounts(c => ({ ...c, support: r.data.count }))).catch(() => {})
    }
    load()
    const t = setInterval(load, 60000)
    return () => clearInterval(t)
  }, [])

  return (
    <aside className={`ct-sidebar${open ? ' open' : ''}`}>
      <div className="ct-sidebar-brand">
        <Link to="/admin" style={{ display: 'flex', alignItems: 'center', gap: '.5rem', textDecoration: 'none', color: 'inherit' }}>
          <img src={logo} alt="CineZone" style={{ height: 28, width: 'auto' }} />
          <div>
            <div style={{ fontSize: '1.2rem', fontWeight: 800 }}>
              Cine<span style={{ color: 'var(--ct-primary)' }}>Zone</span>
            </div>
            <div style={{ fontSize: '.72rem', color: 'var(--ct-text-muted)', fontWeight: 400, marginTop: '.1rem' }}>Admin Panel</div>
          </div>
        </Link>
      </div>

      <nav className="ct-sidebar-nav">
        {ADMIN_NAV_GROUPS.filter(g => !g.superAdminOnly || isSuperAdmin).map(({ title, items }, i) => (
          <div key={title || i}>
            {title && <div className="ct-sidebar-group-title">{title}</div>}
            {items.map(({ to, label, icon: Icon, end, badge }) => (
              <NavLink key={to} to={to} end={end}
                className={({ isActive }) => `ct-sidebar-item${isActive ? ' active' : ''}`}
                style={{ textDecoration: 'none', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}
              >
                <span style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
                  <Icon className="ct-sidebar-icon" /> {label}
                </span>
                {badge && counts[badge] > 0 && (
                  <span style={{ background: 'var(--ct-danger)', color: '#fff', borderRadius: 10, padding: '.05rem .45rem', fontSize: '.72rem', fontWeight: 800 }}>
                    {counts[badge]}
                  </span>
                )}
              </NavLink>
            ))}
          </div>
        ))}
      </nav>

      <div style={{ padding: '1rem', borderTop: '1px solid var(--ct-border)' }}>
        <NavLink to="/" className="ct-sidebar-item" style={{ textDecoration: 'none' }}>
          <FiHome className="ct-sidebar-icon" /> Siteye Dön
        </NavLink>
      </div>
    </aside>
  )
}
