import { useNavigate } from 'react-router-dom'
import { FiPlay, FiInfo, FiStar } from 'react-icons/fi'
import { PLACEHOLDER_BACKDROP } from '../../utils/constants'
import { formatRating, formatYear, truncate } from '../../utils/formatters'
import AppBadge from '../common/AppBadge'

export default function HeroBanner({ video }) {
  const navigate = useNavigate()
  if (!video) return null

  const bg = video.backdropUrl || video.posterUrl || PLACEHOLDER_BACKDROP
  const hasTrailer = !!video.youtubeTrailerId

  return (
    <div className="hero-section">
      <img src={bg} alt={video.title} className="hero-backdrop" onError={e => { e.target.src = PLACEHOLDER_BACKDROP }} />
      <div className="hero-overlay" />
      <div className="hero-content">
        <div style={{ display: 'flex', alignItems: 'center', gap: '.75rem', marginBottom: '.75rem' }}>
          {video.genre && <AppBadge variant="purple">{video.genre.split(',')[0]?.trim()}</AppBadge>}
          {video.releaseDate && <span style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>{formatYear(video.releaseDate)}</span>}
          {video.rating != null && (
            <span style={{ display: 'flex', alignItems: 'center', gap: '.25rem', color: 'var(--ct-warning)', fontSize: '.88rem', fontWeight: 700 }}>
              <FiStar size={13} /> {formatRating(video.rating)}
            </span>
          )}
        </div>
        <h1 className="hero-title">{video.title}</h1>
        <p className="hero-desc">{truncate(video.description, 160)}</p>
        <div className="hero-actions">
          {hasTrailer && (
            <button
              className="btn-primary-ct"
              style={{ padding: '.65rem 1.75rem', fontSize: '1rem' }}
              onClick={() => navigate(`/watch/${video.id}?mode=trailer`)}
            >
              <FiPlay /> Fragmanı İzle
            </button>
          )}
          <button
            className="btn-outline-ct"
            style={{ padding: '.65rem 1.5rem', fontSize: '1rem' }}
            onClick={() => navigate(`/movies/${video.id}`)}
          >
            <FiInfo /> Detaylar
          </button>
        </div>
      </div>
    </div>
  )
}
