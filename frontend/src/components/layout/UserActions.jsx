import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import {
  FiBell, FiBookmark, FiChevronDown, FiClock, FiEdit3, FiFolder, FiLifeBuoy, FiLogOut,
  FiMessageSquare, FiMoon, FiPlayCircle, FiSun, FiTarget, FiUser,
} from 'react-icons/fi'
import { useAuth } from '../../hooks/useAuth'
import { useTheme } from '../../hooks/useTheme'
import { getUnreadCount } from '../../api/notificationsApi'
import { fetchUnreadCount } from '../../features/messages/messagesSlice'
import { NOTIFICATION_EVENT } from '../common/LiveUpdates'
import { fetchProfile } from '../../features/me/meSlice'
import UserAvatar from '../common/UserAvatar'

const MENU_GROUPS = [
  [
    { to: '/profile', label: 'Profilim', icon: FiUser },
  ],
  [
    { to: '/library', label: 'Kütüphanem', icon: FiFolder },
    { to: '/watchlist', label: 'İzleme Listesi', icon: FiBookmark },
    { to: '/continue-watching', label: 'Devam Et', icon: FiPlayCircle },
    { to: '/history', label: 'İzleme Geçmişi', icon: FiClock },
    { to: '/my-comments', label: 'Yorumlarım', icon: FiEdit3 },
  ],
  [
    { to: '/quests', label: 'Görevler ve Unvanlar', icon: FiTarget },
    { to: '/support', label: 'Destek Taleplerim', icon: FiLifeBuoy },
  ],
]

function CountLink({ to, title, icon: Icon, count }) {
  return (
    <NavLink to={to} className="btn-ghost-ct ct-icon-action" title={title} aria-label={title}>
      <Icon size={16} />
      {count > 0 && <span className="ct-count-badge">{count > 9 ? '9+' : count}</span>}
    </NavLink>
  )
}

function UserMenu() {
  const { user, logout } = useAuth()
  const { theme, toggleTheme } = useTheme()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const profile = useSelector(s => s.me.profile)
  const [open, setOpen] = useState(false)
  const rootRef = useRef(null)

  useEffect(() => { setOpen(false) }, [pathname])

  useEffect(() => {
    if (!open) return
    const onClick = (e) => { if (!rootRef.current?.contains(e.target)) setOpen(false) }
    const onKey = (e) => { if (e.key === 'Escape') setOpen(false) }
    document.addEventListener('mousedown', onClick)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onClick)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const handleLogout = () => { logout(); navigate('/login') }

  return (
    <div className="ct-user-menu" ref={rootRef}>
      <button className="btn-ghost-ct" onClick={() => setOpen(o => !o)} aria-haspopup="menu" aria-expanded={open}>
        <UserAvatar avatarUrl={profile?.avatarUrl || user?.avatarUrl} displayName={user?.displayName} size={26} fontSize={11} />
        <span className="ct-user-name">{user?.displayName || user?.email}</span>
        <FiChevronDown size={14} />
      </button>

      {open && (
        <div className="ct-user-dropdown" role="menu">
          <div className="ct-user-dropdown-head">
            <div style={{ fontWeight: 700 }}>{user?.displayName || 'Hesabım'}</div>
            <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)' }}>{user?.email}</div>
          </div>
          {MENU_GROUPS.map((group, i) => (
            <div key={i} className="ct-user-dropdown-group">
              {group.map(({ to, label, icon: Icon }) => (
                <Link key={to} to={to} className="ct-user-dropdown-item" role="menuitem">
                  <Icon size={15} /> {label}
                </Link>
              ))}
            </div>
          ))}
          <div className="ct-user-dropdown-group">
            <button className="ct-user-dropdown-item" role="menuitem" onClick={toggleTheme}>
              {theme === 'dark' ? <FiSun size={15} /> : <FiMoon size={15} />}
              {theme === 'dark' ? 'Aydınlık Mod' : 'Karanlık Mod'}
            </button>
            <button className="ct-user-dropdown-item ct-user-dropdown-danger" role="menuitem" onClick={handleLogout}>
              <FiLogOut size={15} /> Çıkış Yap
            </button>
          </div>
        </div>
      )}
    </div>
  )
}

/**
 * Oturum açmış kullanıcının sağ üst alanı: mesajlar, bildirimler ve hesap menüsü.
 * Site üst çubuğu ile admin üst çubuğu aynı bileşeni kullanır; böylece kişisel
 * sayfalara ve çıkışa her yerden aynı yoldan ulaşılır.
 */
export default function UserActions() {
  const dispatch = useDispatch()
  const messageCount = useSelector(s => s.messages.unreadCount)
  const [notificationCount, setNotificationCount] = useState(0)

  useEffect(() => {
    const loadNotifications = () => getUnreadCount().then(r => setNotificationCount(r.data.count)).catch(() => {})
    const loadCounts = () => {
      loadNotifications()
      dispatch(fetchUnreadCount())
    }
    dispatch(fetchProfile())
    loadCounts()
    const interval = setInterval(loadCounts, 60000)
    window.addEventListener(NOTIFICATION_EVENT, loadNotifications)
    return () => {
      clearInterval(interval)
      window.removeEventListener(NOTIFICATION_EVENT, loadNotifications)
    }
  }, [dispatch])

  return (
    <>
      <CountLink to="/messages" title="Mesajlar" icon={FiMessageSquare} count={messageCount} />
      <CountLink to="/notifications" title="Bildirimler" icon={FiBell} count={notificationCount} />
      <UserMenu />
    </>
  )
}
