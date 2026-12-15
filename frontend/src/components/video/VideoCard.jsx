import { Link } from 'react-router-dom'
import { FiPlay, FiStar } from 'react-icons/fi'
import { PLACEHOLDER_POSTER } from '../../utils/constants'
import { formatYear, formatRating } from '../../utils/formatters'
import AppBadge from '../common/AppBadge'

export default function VideoCard({ video }) {
  if (!video) return null

  const genres = video.genre
    ? video.genre.split(',').map(g => g.trim()).filter(Boolean)
    : []

    
  const shortDesc = video.description
    ? video.description.length > 90
      ? video.description.slice(0, 90) + '…'
      : video.description
    : null

  return (
    <Link className="video-card" to={`/movies/${video.id}`}>
      <div style={{ position: 'relative' }}>
        <img
          src={video.posterUrl || PLACEHOLDER_POSTER}
          alt={video.title}
          className="video-card-poster"
          loading="lazy"
          decoding="async"
          onError={e => { e.target.src = PLACEHOLDER_POSTER }}
        />
        <div className="video-card-overlay">
          <div className="video-card-play"><FiPlay size={20} /></div>
        </div>
        {video.rating != null && (
          <div style={{
            position: 'absolute', top: '.5rem', right: '.5rem',
            background: 'rgba(14,14,26,.85)',
            border: '1px solid var(--ct-border)',
            borderRadius: '6px',
            padding: '.2rem .4rem',
            display: 'flex', alignItems: 'center', gap: '.2rem',
            fontSize: '.78rem', fontWeight: '700', color: 'var(--ct-warning)',
          }}>
            <FiStar size={11} /> {formatRating(video.rating)}
          </div>
        )}
        {video.releaseDate && (
          <div style={{
            position: 'absolute', top: '.5rem', left: '.5rem',
            background: 'rgba(14,14,26,.75)',
            borderRadius: '4px',
            padding: '.15rem .35rem',
            fontSize: '.72rem', color: 'var(--ct-text-muted)',
          }}>
            {formatYear(video.releaseDate)}
          </div>
        )}
      </div>
      <div className="video-card-body">
        <div className="video-card-title" title={video.title}>{video.title}</div>
        {genres.length > 0 && (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '.25rem', marginBottom: '.35rem' }}>
            {genres.slice(0, 2).map(g => (
              <AppBadge key={g} variant="purple" style={{ fontSize: '.68rem', padding: '.08rem .4rem' }}>{g}</AppBadge>
            ))}
          </div>
        )}
        {shortDesc && (
          <div style={{ fontSize: '.76rem', color: 'var(--ct-text-muted)', lineHeight: 1.4, marginTop: '.25rem' }}>
            {shortDesc}
          </div>
        )}
        <div className="video-card-meta" style={{ marginTop: '.3rem', flexWrap: 'wrap', gap: '.35rem' }}>
          {video.rating != null && (
            <span style={{ color: 'var(--ct-warning)', fontSize: '.78rem', fontWeight: 600, display: 'flex', alignItems: 'center', gap: '.2rem' }}>
              <FiStar size={11} /> {formatRating(video.rating)}
            </span>
          )}
          {video.durationMinutes != null && (
            <span style={{ color: 'var(--ct-text-dim)', fontSize: '.74rem' }}>
              {video.durationMinutes} dk
            </span>
          )}
        </div>
      </div>
    </Link>
  )
}
