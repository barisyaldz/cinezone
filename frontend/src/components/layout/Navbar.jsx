import { useState, useRef, useEffect } from 'react'
import { NavLink, useNavigate } from 'react-router-dom'
import { FiSearch, FiShield, FiSun, FiMoon, FiMenu } from 'react-icons/fi'
import { useAuth } from '../../hooks/useAuth'
import { getSearchSuggestions } from '../../api/videosApi'
import { useDebounce } from '../../hooks/useDebounce'
import { useTheme } from '../../hooks/useTheme'
import UserActions from './UserActions'
import logo from '../../assets/logo.png'

const MAIN_LINKS = [
  { to: '/', label: 'Ana Sayfa', end: true },
  { to: '/browse', label: 'Keşfet' },
  { to: '/trending', label: 'Trend' },
  { to: '/top-rated', label: 'En İyi' },
  { to: '/new-releases', label: 'Yeni' },
]

export default function Navbar() {
  const { isAuthenticated, isAdmin } = useAuth()
  const navigate = useNavigate()
  const { theme, toggleTheme } = useTheme()
  const [mobileNavOpen, setMobileNavOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [suggestions, setSuggestions] = useState([])
  const [showSuggestions, setShowSuggestions] = useState(false)
  const debouncedQuery = useDebounce(query, 300)
  const searchRef = useRef(null)

  useEffect(() => {
    if (debouncedQuery.length < 2) { setSuggestions([]); return }
    getSearchSuggestions(debouncedQuery)
    
      .then(res => setSuggestions(res.data || []))
      .catch(() => setSuggestions([]))
  }, [debouncedQuery])

  useEffect(() => {
    const handleClick = (e) => {
      if (searchRef.current && !searchRef.current.contains(e.target)) {
        setShowSuggestions(false)
      }
    }
    document.addEventListener('mousedown', handleClick)
    return () => document.removeEventListener('mousedown', handleClick)
  }, [])

  const handleSearch = (e) => {
    e.preventDefault()
    if (query.trim()) {
      navigate(`/search?q=${encodeURIComponent(query.trim())}`)
      setQuery('')
      setShowSuggestions(false)
    }
  }

  const handleSuggestionClick = (item) => {
    navigate(`/movies/${item.id}`)
    setQuery('')
    setShowSuggestions(false)
  }

  return (
    <nav className="ct-navbar">
      <NavLink to="/" className="ct-navbar-brand" style={{ display: 'flex', alignItems: 'center' }}>
        <img src={logo} alt="CineZone" style={{ height: 40, width: 'auto' }} />
      </NavLink>

      <div className="ct-navbar-links">
        {MAIN_LINKS.map(({ to, label, end }) => (
          <NavLink key={to} to={to} end={end} className={({ isActive }) => `ct-navbar-link${isActive ? ' active' : ''}`}>{label}</NavLink>
        ))}
      </div>

      <div ref={searchRef} className="ct-navbar-search-box" style={{ position: 'relative', flex: 1, maxWidth: 320 }}>
        <form className="ct-navbar-search search-bar" onSubmit={handleSearch}>
          <FiSearch className="search-bar-icon" size={16} />
          <input
            className="ct-input"
            placeholder="Film, dizi ara…"
            value={query}
            onChange={e => { setQuery(e.target.value); setShowSuggestions(true) }}
            onFocus={() => query.length >= 2 && setShowSuggestions(true)}
            style={{ height: '38px', fontSize: '.88rem' }}
          />
        </form>
        {showSuggestions && suggestions.length > 0 && (
          <div style={{
            position: 'absolute', top: '100%', left: 0, right: 0, zIndex: 9999,
            background: 'var(--ct-bg-card)', border: '1px solid var(--ct-border)',
            borderRadius: 'var(--ct-radius)', boxShadow: 'var(--ct-shadow)',
            marginTop: '.25rem', overflow: 'hidden',
          }}>
            {suggestions.map((s, i) => (
              <div
                key={s.id || i}
                onClick={() => handleSuggestionClick(s)}
                style={{
                  padding: '.45rem .75rem', cursor: 'pointer',
                  borderBottom: i < suggestions.length - 1 ? '1px solid var(--ct-border)' : 'none',
                  display: 'flex', alignItems: 'center', gap: '.6rem',
                }}
                onMouseEnter={e => e.currentTarget.style.background = 'var(--ct-bg-elevated)'}
                onMouseLeave={e => e.currentTarget.style.background = 'transparent'}
              >
                {s.posterUrl ? (
                  <img src={s.posterUrl} alt={s.title} loading="lazy" style={{ width: 32, height: 48, objectFit: 'cover', borderRadius: 4, flexShrink: 0 }} />
                ) : (
                  <div style={{ width: 32, height: 48, background: 'var(--ct-border)', borderRadius: 4, flexShrink: 0, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                    <FiSearch size={12} style={{ color: 'var(--ct-text-dim)' }} />
                  </div>
                )}
                <span style={{ fontSize: '.85rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{s.title}
                  {s.otherTitle && <span style={{ display: 'block', fontSize: '.75rem', color: 'var(--ct-text-muted)', overflow: 'hidden', textOverflow: 'ellipsis' }}>{s.otherTitle}</span>}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="ct-navbar-actions">
        <button className="btn-ghost-ct ct-mobile-only" onClick={() => setMobileNavOpen(o => !o)} title="Menü" aria-label="Menü" aria-expanded={mobileNavOpen}>
          <FiMenu size={16} />
        </button>
        {isAuthenticated ? (
          <>
            {isAdmin && (
              <NavLink to="/admin" className="btn-ghost-ct ct-desktop-only">
                <FiShield size={16} /> Admin
              </NavLink>
            )}
            <UserActions />
          </>
        ) : (
          <>
            <button
              className="btn-ghost-ct"
              onClick={toggleTheme}
              title={theme === 'dark' ? 'Aydınlık Mod' : 'Karanlık Mod'}
              style={{ padding: '.4rem .6rem' }}
            >
              {theme === 'dark' ? <FiSun size={16} /> : <FiMoon size={16} />}
            </button>
            <button className="btn-ghost-ct" onClick={() => navigate('/login')}>Giriş</button>
            <button className="btn-primary-ct" onClick={() => navigate('/register')}>Kayıt Ol</button>
          </>
        )}
      </div>

      {mobileNavOpen && (
        <div className="ct-mobile-nav" onClick={() => setMobileNavOpen(false)}>
          {MAIN_LINKS.map(({ to, label, end }) => (
            <NavLink key={to} to={to} end={end} className={({ isActive }) => `ct-navbar-link${isActive ? ' active' : ''}`}>{label}</NavLink>
          ))}
          {isAdmin && <NavLink to="/admin" className="ct-navbar-link"><FiShield size={14} /> Admin Paneli</NavLink>}
        </div>
      )}
    </nav>
  )
}
