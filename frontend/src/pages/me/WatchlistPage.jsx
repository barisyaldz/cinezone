import { useEffect, useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import * as meApi from '../../api/meApi'
import AppSpinner from '../../components/common/AppSpinner'
import { PLACEHOLDER_POSTER } from '../../utils/constants'
import { formatYear, formatRating } from '../../utils/formatters'
import { FiBookmark, FiRefreshCw, FiTrash2, FiPlay, FiStar } from 'react-icons/fi'

export default function WatchlistPage() {
  const [videos, setVideos] = useState([])
  const [loading, setLoading] = useState(true)
  const [removing, setRemoving] = useState(null)
  const navigate = useNavigate()

  const load = async () => {
    setLoading(true)
    try { setVideos((await meApi.getWatchlist()).data) } catch {}
    setLoading(false)
  }

  useEffect(() => { load() }, [])

  const handleRemove = async (e, videoId) => {
    e.stopPropagation()
    setRemoving(videoId)
    try {
      await meApi.removeFromWatchlist(videoId)
      setVideos(prev => prev.filter(v => v.id !== videoId))
    } catch {}
    setRemoving(null)
  }

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <h1 style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
            <FiBookmark color="var(--ct-primary)" /> İzleme Listesi
          </h1>
          <p>{videos.length} içerik kaydedildi</p>
        </div>
        <button className="btn-ghost-ct" onClick={load}><FiRefreshCw /> Yenile</button>
      </div>

      {loading ? <AppSpinner /> : videos.length === 0 ? (
        <div className="empty-state">
          <div className="empty-state-icon"><FiBookmark /></div>
          <h3>Liste boş</h3>
          <p>Film detay sayfasından "Listeye Ekle" diyerek buraya ekleyebilirsin.</p><Link to="/browse" className="btn-primary-ct" style={{ marginTop: '1rem' }}>Filmleri Keşfet</Link>
        </div>
      ) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(160px, 1fr))', gap: '1rem' }}>
          {videos.map(v => (
            <div
              key={v.id}
              className="video-card"
              onClick={() => navigate(`/movies/${v.id}`)}
              style={{ position: 'relative' }}
            >
              <div style={{ position: 'relative' }}>
                <img
                  src={v.posterUrl || PLACEHOLDER_POSTER}
                  alt={v.title}
                  className="video-card-poster"
                  onError={e => { e.target.src = PLACEHOLDER_POSTER }}
                />
                <div className="video-card-overlay">
                  <div className="video-card-play"><FiPlay size={20} /></div>
                </div>
                {v.rating != null && (
                  <div style={{
                    position: 'absolute', top: '.5rem', right: '.5rem',
                    background: 'rgba(14,14,26,.85)', border: '1px solid var(--ct-border)',
                    borderRadius: 6, padding: '.2rem .4rem',
                    display: 'flex', alignItems: 'center', gap: '.2rem',
                    fontSize: '.78rem', fontWeight: 700, color: 'var(--ct-warning)',
                  }}>
                    <FiStar size={11} /> {formatRating(v.rating)}
                  </div>
                )}
                {/* Remove button */}
                <button
                  onClick={e => handleRemove(e, v.id)}
                  disabled={removing === v.id}
                  title="Listeden Kaldır"
                  style={{
                    position: 'absolute', top: '.5rem', left: '.5rem',
                    background: 'rgba(239,68,68,.85)', border: 'none',
                    borderRadius: 6, padding: '.25rem .35rem',
                    cursor: 'pointer', color: '#fff', display: 'flex',
                    alignItems: 'center', opacity: 0,
                    transition: 'opacity .2s',
                  }}
                  onMouseEnter={e => e.currentTarget.style.opacity = '1'}
                  onMouseLeave={e => e.currentTarget.style.opacity = '0'}
                  className="watchlist-remove-btn"
                >
                  <FiTrash2 size={13} />
                </button>
              </div>
              <div className="video-card-body">
                <div className="video-card-title" title={v.title}>{v.title}</div>
                <div className="video-card-meta">
                  {v.releaseDate && <span>{formatYear(v.releaseDate)}</span>}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
