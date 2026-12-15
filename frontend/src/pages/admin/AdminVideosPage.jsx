import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchAdminVideos, deleteVideoThunk } from '../../features/admin/adminSlice'
import AppPagination from '../../components/common/AppPagination'
import AppSpinner from '../../components/common/AppSpinner'
import AppModal from '../../components/common/AppModal'
import { useDebounce } from '../../hooks/useDebounce'
import { formatDate, formatRating } from '../../utils/formatters'
import { FiSearch, FiPlus, FiEdit2, FiTrash2, FiStar, FiFilter, FiX, FiExternalLink, FiTag } from 'react-icons/fi'
import { useNavigate } from 'react-router-dom'
import { PLACEHOLDER_POSTER, SORT_OPTIONS } from '../../utils/constants'
import { fetchGenres } from '../../features/videos/videosSlice'
import { replaceGenre } from '../../api/adminApi'

export default function AdminVideosPage() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { videosPage, loading } = useSelector(s => s.admin)
  const { genres } = useSelector(s => s.videos)

  const [query, setQuery] = useState('')
  const [genre, setGenre] = useState('')
  const [sort, setSort] = useState('newest')
  const [minRating, setMinRating] = useState('')
  const [maxRating, setMaxRating] = useState('')
  const [fromYear, setFromYear] = useState('')
  const [toYear, setToYear] = useState('')
  const [page, setPage] = useState(0)
  const [showFilters, setShowFilters] = useState(false)
  const [deleting, setDeleting] = useState(null)
  const [genreEdit, setGenreEdit] = useState(null)   // { from, to, error, busy }
  const [genreMsg, setGenreMsg] = useState('')
  const [reload, setReload] = useState(0)

  const debouncedQuery = useDebounce(query)

  useEffect(() => { dispatch(fetchGenres()) }, [dispatch])

  useEffect(() => {
    setPage(0)
  }, [debouncedQuery, genre, sort, minRating, maxRating, fromYear, toYear])

  useEffect(() => {
    dispatch(fetchAdminVideos({
      query: debouncedQuery || undefined,
      genre: genre || undefined,
      sort,
      minRating: minRating || undefined,
      maxRating: maxRating || undefined,
      fromYear: fromYear || undefined,
      toYear: toYear || undefined,
      page,
      size: 20,
    }))
  }, [dispatch, debouncedQuery, genre, sort, minRating, maxRating, fromYear, toYear, page, reload])

  const handleDelete = async () => {
    if (!deleting) return
    await dispatch(deleteVideoThunk(deleting.id))
    setDeleting(null)
  }

  const handleGenreReplace = async (e) => {
    e.preventDefault()
    const from = genreEdit.from
    const to = genreEdit.to.trim()
    setGenreEdit(g => ({ ...g, busy: true, error: '' }))
    try {
      const { data } = await replaceGenre(from, to)
      setGenreEdit(null)
      setGenreMsg(`"${from}" türü "${to}" yapıldı; ${data} film güncellendi.`)
      if (genre === from) setGenre('')
      dispatch(fetchGenres())
      setReload(n => n + 1)
    } catch (err) {
      setGenreEdit(g => ({ ...g, busy: false, error: err.response?.data?.message || 'Tür adı değiştirilemedi.' }))
    }
  }

  const clearFilters = () => {
    setGenre(''); setSort('newest'); setMinRating(''); setMaxRating(''); setFromYear(''); setToYear('')
  }

  const hasActiveFilters = genre || sort !== 'newest' || minRating || maxRating || fromYear || toYear

  return (
    <div>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <h1>🎬 Video Yönetimi</h1>
          <p>{videosPage?.totalElements ?? 0} video mevcut</p>
        </div>
        <div style={{ display: 'flex', gap: '.5rem', flexWrap: 'wrap', justifyContent: 'flex-end' }}>
          <button className="btn-outline-ct" onClick={() => { setGenreMsg(''); setGenreEdit({ from: genre, to: '', error: '', busy: false }) }}>
            <FiTag /> Tür Adı Değiştir
          </button>
          <button className="btn-primary-ct" onClick={() => navigate('/admin/videos/new')}>
            <FiPlus /> Yeni Video Ekle
          </button>
        </div>
      </div>

      {genreMsg && <div className="ct-alert ct-alert-success" style={{ marginBottom: '1rem' }}>{genreMsg}</div>}

      <div className="ct-card" style={{ padding: '1.5rem' }}>
   
        <div style={{ display: 'flex', gap: '.75rem', marginBottom: '1rem', flexWrap: 'wrap', alignItems: 'center' }}>
          <div className="search-bar" style={{ flex: 1, minWidth: 200 }}>
            <FiSearch className="search-bar-icon" />
            <input
              className="ct-input"
              placeholder="Video başlığı ile ara…"
              value={query}
              onChange={e => setQuery(e.target.value)}
              style={{ paddingLeft: '2.5rem' }}
            />
          </div>
          <button
            className={hasActiveFilters ? 'btn-primary-ct' : 'btn-outline-ct'}
            onClick={() => setShowFilters(f => !f)}
            style={{ whiteSpace: 'nowrap' }}
          >
            <FiFilter /> Filtreler {hasActiveFilters ? '●' : ''}
          </button>
          {hasActiveFilters && (
            <button className="btn-ghost-ct" onClick={clearFilters}><FiX size={14} /> Temizle</button>
          )}
        </div>

      
        {showFilters && (
          <div style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fill, minmax(180px, 1fr))',
            gap: '1rem',
            padding: '1rem',
            background: 'var(--ct-bg-elevated)',
            borderRadius: 'var(--ct-radius-sm)',
            marginBottom: '1.25rem',
            border: '1px solid var(--ct-border)',
          }}>
            <div>
              <label className="ct-label">Tür</label>
              <select className="ct-input" value={genre} onChange={e => setGenre(e.target.value)}>
                <option value="">Tümü</option>
                {genres.map(g => <option key={g} value={g}>{g}</option>)}
              </select>
            </div>
            <div>
              <label className="ct-label">Sıralama</label>
              <select className="ct-input" value={sort} onChange={e => setSort(e.target.value)}>
                {SORT_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
              </select>
            </div>
            <div>
              <label className="ct-label">En Az Puan</label>
              <input type="number" className="ct-input" min={0} max={10} step={0.5} value={minRating} onChange={e => setMinRating(e.target.value)} placeholder="0" />
            </div>
            <div>
              <label className="ct-label">En Çok Puan</label>
              <input type="number" className="ct-input" min={0} max={10} step={0.5} value={maxRating} onChange={e => setMaxRating(e.target.value)} placeholder="10" />
            </div>
            <div>
              <label className="ct-label">Yıldan</label>
              <input type="number" className="ct-input" min={1900} max={2026} value={fromYear} onChange={e => setFromYear(e.target.value)} placeholder="1900" />
            </div>
            <div>
              <label className="ct-label">Yıla</label>
              <input type="number" className="ct-input" min={1900} max={2026} value={toYear} onChange={e => setToYear(e.target.value)} placeholder="2026" />
            </div>
          </div>
        )}

        {loading ? <AppSpinner /> : (
          <div style={{ overflowX: 'auto' }}>
            <table className="ct-table">
              <thead>
                <tr>
                  <th>Poster</th>
                  <th>Başlık</th>
                  <th>Tür</th>
                  <th>Puan</th>
                  <th>Yıl</th>
                  <th>Eklenme</th>
                  <th>İşlem</th>
                </tr>
              </thead>
              <tbody>
                {videosPage?.content?.map(v => (
                  <tr key={v.id}>
                    <td>
                      <img src={v.posterUrl || PLACEHOLDER_POSTER} alt={v.title} style={{ width: 36, height: 54, objectFit: 'cover', borderRadius: 4 }} />
                    </td>
                    <td style={{ fontWeight: 600, maxWidth: 240 }}>
                      <div style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{v.title}</div>
                    </td>
                    <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)', maxWidth: 160 }}>
                      <div style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{v.genre || '—'}</div>
                    </td>
                    <td style={{ color: 'var(--ct-warning)', display: 'flex', alignItems: 'center', gap: '.2rem', paddingTop: '1.1rem' }}>
                      <FiStar size={13} /> {formatRating(v.rating)}
                    </td>
                    <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>{v.releaseDate ? new Date(v.releaseDate).getFullYear() : '—'}</td>
                    <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>{formatDate(v.createdAt)}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '.4rem' }}>
                        <button className="btn-ghost-ct" onClick={() => navigate(`/movies/${v.id}`)} title="Sitede Gör"><FiExternalLink size={14} /></button>
                        <button className="btn-ghost-ct" onClick={() => navigate(`/admin/videos/${v.id}/edit`)} title="Düzenle"><FiEdit2 size={15} /></button>
                        <button className="btn-ghost-ct" style={{ color: 'var(--ct-accent)' }} onClick={() => setDeleting(v)} title="Sil"><FiTrash2 size={15} /></button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <AppPagination page={page} totalPages={videosPage?.totalPages} onChange={setPage} />
      </div>

      <AppModal open={!!deleting} onClose={() => setDeleting(null)} title="Videoyu Sil">
        <p style={{ color: 'var(--ct-text-muted)', marginBottom: '1.5rem' }}>
          <strong style={{ color: 'var(--ct-text)' }}>{deleting?.title}</strong> başlıklı video silinecek. Bu işlem geri alınamaz.
        </p>
        <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
          <button className="btn-ghost-ct" onClick={() => setDeleting(null)}>İptal</button>
          <button className="btn-danger-ct" onClick={handleDelete}><FiTrash2 /> Sil</button>
        </div>
      </AppModal>

      <AppModal open={!!genreEdit} onClose={() => setGenreEdit(null)} title="Tür Adı Değiştir">
        {genreEdit && (
          <form onSubmit={handleGenreReplace}>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem', marginBottom: '1rem' }}>
              Değişiklik bu türdeki bütün filmlere uygulanır. Var olan bir türün adını yazarsan iki tür birleşir ve sonradan ayrılamaz.
            </p>
            <label className="ct-label" htmlFor="genre-from">Şimdiki tür</label>
            <select id="genre-from" className="ct-input" value={genreEdit.from} onChange={e => setGenreEdit(g => ({ ...g, from: e.target.value }))}>
              <option value="">Seç…</option>
              {genres.map(g => <option key={g} value={g}>{g}</option>)}
            </select>
            <label className="ct-label" htmlFor="genre-to" style={{ marginTop: '1rem' }}>Yeni adı</label>
            <input id="genre-to" className="ct-input" maxLength={40} value={genreEdit.to} onChange={e => setGenreEdit(g => ({ ...g, to: e.target.value }))} />
            {genreEdit.error && <div className="ct-alert ct-alert-error" style={{ marginTop: '.75rem' }}>{genreEdit.error}</div>}
            <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1.25rem' }}>
              <button type="button" className="btn-ghost-ct" onClick={() => setGenreEdit(null)}>İptal</button>
              <button type="submit" className="btn-primary-ct" disabled={genreEdit.busy || !genreEdit.from || !genreEdit.to.trim()}>
                {genreEdit.busy ? 'Değiştiriliyor…' : 'Değiştir'}
              </button>
            </div>
          </form>
        )}
      </AppModal>
    </div>
  )
}
