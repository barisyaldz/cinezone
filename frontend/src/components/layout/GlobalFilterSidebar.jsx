import { useEffect, useState } from 'react'
import { useNavigate, useLocation, useSearchParams } from 'react-router-dom'
import { FiFilter, FiX, FiSearch, FiStar, FiCalendar, FiFilm, FiClock } from 'react-icons/fi'
import { getGenres } from '../../api/videosApi'
import { SORT_OPTIONS } from '../../utils/constants'

const MAX_YEAR = new Date().getFullYear() + 1

export default function GlobalFilterSidebar() {
  const [genres, setGenres] = useState([])
  const [open, setOpen] = useState(false) // yalnız dar ekranda: filtreler kapalı başlar
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams] = useSearchParams()

  const [selectedGenre, setSelectedGenre] = useState(searchParams.get('genre') || '')
  const [sort, setSort] = useState(searchParams.get('sort') || 'newest')
  const [minRating, setMinRating] = useState(searchParams.get('minRating') || '')
  const [maxRating, setMaxRating] = useState(searchParams.get('maxRating') || '')
  const [fromYear, setFromYear] = useState(searchParams.get('fromYear') || '')
  const [toYear, setToYear] = useState(searchParams.get('toYear') || '')
  const [minDuration, setMinDuration] = useState(searchParams.get('minDuration') || '')
  const [maxDuration, setMaxDuration] = useState(searchParams.get('maxDuration') || '')

  useEffect(() => {
    getGenres().then(res => setGenres(res.data || [])).catch(() => {})
  }, [])

  useEffect(() => {
    if (location.pathname === '/browse') {
      setSelectedGenre(searchParams.get('genre') || '')
      setSort(searchParams.get('sort') || 'newest')
      setMinRating(searchParams.get('minRating') || '')
      setMaxRating(searchParams.get('maxRating') || '')
      setFromYear(searchParams.get('fromYear') || '')
      setToYear(searchParams.get('toYear') || '')
      setMinDuration(searchParams.get('minDuration') || '')
      setMaxDuration(searchParams.get('maxDuration') || '')
    }
  }, [searchParams, location.pathname])

  const buildParams = (overrides = {}) => {
    const p = new URLSearchParams()
    const g   = overrides.genre       !== undefined ? overrides.genre       : selectedGenre
    const s   = overrides.sort        !== undefined ? overrides.sort        : sort
    const min = overrides.minRating   !== undefined ? overrides.minRating   : minRating
    const max = overrides.maxRating   !== undefined ? overrides.maxRating   : maxRating
    const fy  = overrides.fromYear    !== undefined ? overrides.fromYear    : fromYear
    const ty  = overrides.toYear      !== undefined ? overrides.toYear      : toYear
    const mnd = overrides.minDuration !== undefined ? overrides.minDuration : minDuration
    const mxd = overrides.maxDuration !== undefined ? overrides.maxDuration : maxDuration
    if (g)   p.set('genre', g)
    if (s && s !== 'newest') p.set('sort', s)
    if (min) p.set('minRating', min)
    if (max) p.set('maxRating', max)
    if (fy)  p.set('fromYear', fy)
    if (ty)  p.set('toYear', ty)
    if (mnd) p.set('minDuration', mnd)
    if (mxd) p.set('maxDuration', mxd)
    return p.toString()
  }

  const apply = (overrides = {}) => {
    const params = buildParams(overrides)
    navigate(`/browse${params ? '?' + params : ''}`)
  }

  const handleGenreToggle = (g) => {
    const newGenre = selectedGenre === g ? '' : g
    setSelectedGenre(newGenre)
    apply({ genre: newGenre })
  }

  const clearAll = () => {
    setSelectedGenre(''); setSort('newest')
    setMinRating(''); setMaxRating('')
    setFromYear(''); setToYear('')
    setMinDuration(''); setMaxDuration('')
    navigate('/browse')
  }

  const hasFilters = selectedGenre || sort !== 'newest' || minRating || maxRating
    || fromYear || toYear || minDuration || maxDuration

  return (
    <aside className={`ct-filter${open ? ' open' : ''}`} style={{
      flexShrink: 0,
      background: 'var(--ct-bg-card)', border: '1px solid var(--ct-border)',
      borderRadius: 'var(--ct-radius)', overflow: 'hidden',
      alignSelf: 'flex-start',
    }}>
      {/* Header */}
      <div style={{
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        padding: '.75rem 1rem', borderBottom: '1px solid var(--ct-border)',
        background: 'var(--ct-bg-elevated)',
      }}>
        <span style={{ fontWeight: 700, fontSize: '.88rem', display: 'flex', alignItems: 'center', gap: '.35rem' }}>
          <FiFilter size={14} /> Filtreler
        </span>
        {hasFilters && (
          <button onClick={clearAll} style={{
            background: 'none', border: 'none', cursor: 'pointer',
            color: 'var(--ct-accent)', display: 'flex', alignItems: 'center',
            gap: '.2rem', fontSize: '.75rem', padding: 0,
          }}>
            <FiX size={12} /> Temizle
          </button>
        )}
        <button className="btn-ghost-ct ct-mobile-only" style={{ padding: '.25rem .7rem', fontSize: '.8rem' }}
          onClick={() => setOpen(o => !o)} aria-expanded={open}>{open ? 'Gizle' : 'Göster'}</button>
      </div>

      <div className="ct-filter-body" style={{ padding: '.85rem 1rem' }}>

        {/* Sort */}
        <div style={{ marginBottom: '.85rem' }}>
          <div style={labelStyle}>Sıralama</div>
          <select
            className="ct-input" value={sort}
            onChange={e => { setSort(e.target.value); apply({ sort: e.target.value }) }}
            style={{ fontSize: '.83rem', padding: '.35rem .6rem' }}
          >
            {SORT_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
        </div>

        {/* Rating */}
        <div style={{ marginBottom: '.85rem' }}>
          <div style={{ ...labelStyle, display: 'flex', alignItems: 'center', gap: '.3rem' }}>
            <FiStar size={11} /> Puan Aralığı
          </div>
          <div style={{ display: 'flex', gap: '.4rem', alignItems: 'center' }}>
            <input type="number" className="ct-input" min={0} max={10} step={0.5}
              value={minRating} onChange={e => setMinRating(e.target.value)}
              placeholder="Min" style={inputStyle} />
            <span style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>–</span>
            <input type="number" className="ct-input" min={0} max={10} step={0.5}
              value={maxRating} onChange={e => setMaxRating(e.target.value)}
              placeholder="Max" style={inputStyle} />
          </div>
        </div>

        {/* Year */}
        <div style={{ marginBottom: '.85rem' }}>
          <div style={{ ...labelStyle, display: 'flex', alignItems: 'center', gap: '.3rem' }}>
            <FiCalendar size={11} /> Yıl Aralığı
          </div>
          <div style={{ display: 'flex', gap: '.4rem', alignItems: 'center' }}>
            <input type="number" className="ct-input" min={1900} max={MAX_YEAR}
              value={fromYear} onChange={e => setFromYear(e.target.value)}
              placeholder="İlk" style={inputStyle} />
            <span style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>–</span>
            <input type="number" className="ct-input" min={1900} max={MAX_YEAR}
              value={toYear} onChange={e => setToYear(e.target.value)}
              placeholder="Son" style={inputStyle} />
          </div>
        </div>

        {/* Duration */}
        <div style={{ marginBottom: '.85rem' }}>
          <div style={{ ...labelStyle, display: 'flex', alignItems: 'center', gap: '.3rem' }}>
            <FiClock size={11} /> Süre (dakika)
          </div>
          <div style={{ display: 'flex', gap: '.4rem', alignItems: 'center' }}>
            <input type="number" className="ct-input" min={1} max={600}
              value={minDuration} onChange={e => setMinDuration(e.target.value)}
              placeholder="Min" style={inputStyle} />
            <span style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>–</span>
            <input type="number" className="ct-input" min={1} max={600}
              value={maxDuration} onChange={e => setMaxDuration(e.target.value)}
              placeholder="Max" style={inputStyle} />
          </div>
          <div style={{ fontSize: '.7rem', color: 'var(--ct-text-dim)', marginTop: '.25rem' }}>
            Ör: kısa film &lt;60, standart 90-120, uzun &gt;150
          </div>
        </div>

        {/* Apply button for numeric filters */}
        {(minRating || maxRating || fromYear || toYear || minDuration || maxDuration) && (
          <button className="btn-primary-ct" onClick={() => apply({})}
            style={{ width: '100%', justifyContent: 'center', padding: '.35rem', fontSize: '.82rem', marginBottom: '.85rem' }}>
            <FiSearch size={13} /> Uygula
          </button>
        )}

        {/* Genres */}
        <div>
          <div style={{ ...labelStyle, display: 'flex', alignItems: 'center', gap: '.3rem' }}>
            <FiFilm size={11} /> Türler
          </div>
          <div style={{ maxHeight: 260, overflowY: 'auto' }}>
            <label className="ct-checkbox-label">
              <input type="checkbox" className="ct-checkbox" checked={!selectedGenre} onChange={() => handleGenreToggle('')} />
              <span style={{ fontSize: '.83rem' }}>Tümü</span>
            </label>
            {genres.map(g => (
              <label key={g} className="ct-checkbox-label">
                <input type="checkbox" className="ct-checkbox" checked={selectedGenre === g} onChange={() => handleGenreToggle(g)} />
                <span style={{ fontSize: '.83rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{g}</span>
              </label>
            ))}
          </div>
        </div>
      </div>
    </aside>
  )
}

const labelStyle = {
  fontSize: '.72rem', fontWeight: 700, color: 'var(--ct-text-muted)',
  textTransform: 'uppercase', letterSpacing: '.05em', marginBottom: '.35rem',
}

const inputStyle = { fontSize: '.8rem', padding: '.3rem .5rem', width: '50%' }
