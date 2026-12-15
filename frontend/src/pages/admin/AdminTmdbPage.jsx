import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { FiCheck, FiDownload, FiSearch, FiStar } from 'react-icons/fi'
import * as tmdbApi from '../../api/tmdbApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppPagination from '../../components/common/AppPagination'
import { useDebounce } from '../../hooks/useDebounce'
import { PLACEHOLDER_POSTER } from '../../utils/constants'
import { formatRating, formatYear } from '../../utils/formatters'

const SOURCES = [
  { value: 'popular', label: 'Popüler' },
  { value: 'top', label: 'En Yüksek Puanlı' },
  { value: 'genre', label: 'Türe Göre' },
  { value: 'search', label: 'Ara' },
]

/** TMDB'nin sabit film türü numaraları. */
const TMDB_GENRES = [
  [28, 'Aksiyon'], [12, 'Macera'], [16, 'Animasyon'], [35, 'Komedi'], [80, 'Suç'], [99, 'Belgesel'],
  [18, 'Dram'], [10751, 'Aile'], [14, 'Fantastik'], [36, 'Tarih'], [27, 'Korku'], [10402, 'Müzik'],
  [9648, 'Gizem'], [10749, 'Romantik'], [878, 'Bilim Kurgu'], [10770, 'TV Filmi'], [53, 'Gerilim'],
  [10752, 'Savaş'], [37, 'Vahşi Batı'],
]

/** TMDB 500. sayfadan sonrasını vermez. */
const MAX_PAGES = 500

export default function AdminTmdbPage() {
  const [source, setSource] = useState('popular')
  const [genreId, setGenreId] = useState(TMDB_GENRES[0][0])
  const [query, setQuery] = useState('')
  const debouncedQuery = useDebounce(query.trim(), 500)
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [existing, setExisting] = useState({})  // tmdbId → filmId
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [importing, setImporting] = useState(null) // { done, total }
  const [message, setMessage] = useState(null)
  const mounted = useRef(true)

  useEffect(() => {
    mounted.current = true
    return () => { mounted.current = false }
  }, [])

  useEffect(() => { setPage(0) }, [source, genreId, debouncedQuery])

  useEffect(() => {
    setError('')
    setMessage(null)
    if (source === 'search' && !debouncedQuery) { setData(null); setLoading(false); return undefined }
    let current = true
    setLoading(true)
    const request = {
      popular: () => tmdbApi.getTmdbPopular(page + 1),
      top: () => tmdbApi.getTmdbTopRated(page + 1),
      genre: () => tmdbApi.getTmdbByGenre(genreId, page + 1),
      search: () => tmdbApi.searchTmdb(debouncedQuery, page + 1),
    }[source]
    request()
      .then(async ({ data: list }) => {
        const ids = (list.results || []).map(m => m.id)
        const found = ids.length ? (await tmdbApi.getTmdbExisting(ids)).data : {}
        if (current) { setExisting(found); setData(list) }
      })
      .catch(e => { if (current) { setData(null); setError(e.response?.data?.message || 'TMDB listesi alınamadı.') } })
      .finally(() => { if (current) setLoading(false) })
    return () => { current = false }
  }, [source, genreId, debouncedQuery, page])

  const movies = data?.results || []
  const missing = movies.filter(m => !existing[m.id])

  /** Filmler sırayla eklenir; biri başarısız olursa diğerleri sürer. */
  const importMovies = async (list) => {
    setMessage(null)
    let added = 0
    const failed = []
    for (let i = 0; i < list.length; i++) {
      if (!mounted.current) return
      setImporting({ done: i, total: list.length })
      try {
        const res = await tmdbApi.importTmdbMovie(list[i].id)
        setExisting(prev => ({ ...prev, [list[i].id]: res.data.id }))
        added++
      } catch (e) {
        failed.push(`${list[i].title}: ${e.response?.data?.message || 'eklenemedi'}`)
      }
    }
    setImporting(null)
    setMessage({ added, failed })
  }

  return (
    <div>
      <div className="page-header">
        <h1>TMDB'den Film Ekle</h1>
        <p>Film bilgileri TMDB'den alınır. Katalogda olan filmler işaretlidir.</p>
      </div>

      <div className="ct-card" style={{ padding: '1.25rem', marginBottom: '1.25rem' }}>
        <div style={{ display: 'flex', gap: '.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
          {SOURCES.map(s => (
            <button key={s.value} className={source === s.value ? 'btn-primary-ct' : 'btn-outline-ct'} disabled={!!importing}
              onClick={() => setSource(s.value)}>{s.label}</button>
          ))}
          {source === 'genre' && (
            <select className="ct-input" style={{ width: 200 }} value={genreId} disabled={!!importing} aria-label="Tür"
              onChange={e => setGenreId(Number(e.target.value))}>
              {TMDB_GENRES.map(([id, label]) => <option key={id} value={id}>{label}</option>)}
            </select>
          )}
          {source === 'search' && (
            <div className="search-bar" style={{ flex: '1 1 240px' }}>
              <FiSearch className="search-bar-icon" />
              <input className="ct-input" placeholder="Film adı yaz…" value={query} autoFocus disabled={!!importing}
                onChange={e => setQuery(e.target.value)} style={{ paddingLeft: '2.5rem' }} />
            </div>
          )}
          {movies.length > 0 && (
            <button className="btn-primary-ct" style={{ marginLeft: 'auto' }} disabled={!!importing || loading || !missing.length}
              onClick={() => importMovies(missing)}>
              <FiDownload size={14} />{' '}
              {importing ? `Ekleniyor… ${importing.done}/${importing.total}`
                : missing.length ? `Bu sayfadaki ${missing.length} yeni filmi ekle` : 'Bu sayfadakilerin hepsi katalogda'}
            </button>
          )}
        </div>
      </div>

      {message && (
        <div className={`ct-alert ${message.failed.length ? 'ct-alert-error' : 'ct-alert-success'}`} style={{ marginBottom: '1rem' }}>
          <div>
            {message.added} film eklendi.
            {message.failed.map(f => <div key={f}>{f}</div>)}
          </div>
        </div>
      )}
      {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      {loading ? <AppSpinner /> : movies.length === 0 ? (!error && (
        <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem' }}>
          {source === 'search' && !debouncedQuery ? 'Aramak istediğin filmin adını yaz.' : 'Film bulunamadı.'}
        </p>
      )) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(160px, 1fr))', gap: '1rem' }}>
          {movies.map(m => (
            <div key={m.id} className="ct-card" style={{ overflow: 'hidden', display: 'flex', flexDirection: 'column' }}>
              <img loading="lazy" alt={m.title} src={m.poster_path ? `https://image.tmdb.org/t/p/w342${m.poster_path}` : PLACEHOLDER_POSTER}
                style={{ width: '100%', aspectRatio: '2 / 3', objectFit: 'cover' }} />
              <div style={{ padding: '.75rem', display: 'flex', flexDirection: 'column', gap: '.5rem', flex: 1 }}>
                <div style={{ fontWeight: 700, fontSize: '.9rem' }}>{m.title}</div>
                <div style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)', display: 'flex', justifyContent: 'space-between' }}>
                  <span>{formatYear(m.release_date)}</span>
                  <span style={{ color: 'var(--ct-warning)' }}><FiStar size={12} /> {formatRating(m.vote_average)}</span>
                </div>
                <div style={{ marginTop: 'auto' }}>
                  {existing[m.id] ? (
                    <Link to={`/movies/${existing[m.id]}`} style={{ color: 'var(--ct-success)', fontSize: '.85rem', fontWeight: 600 }}>
                      <FiCheck size={14} /> Katalogda
                    </Link>
                  ) : (
                    <button className="btn-outline-ct" style={{ width: '100%', justifyContent: 'center' }} disabled={!!importing}
                      onClick={() => importMovies([m])}>
                      <FiDownload size={14} /> Ekle
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {!importing && <AppPagination page={page} totalPages={Math.min(data?.total_pages || 0, MAX_PAGES)} onChange={setPage} />}
    </div>
  )
}
