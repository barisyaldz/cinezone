import VideoCard from './VideoCard'

/** Kartın yerini tutan gri kutu: film gelince sayfa zıplamaz. */
export function VideoCardSkeleton() {
  return (
    <div className="video-card ct-skeleton" aria-hidden="true">
      <div className="video-card-poster" />
      <div className="video-card-body"><div className="ct-skeleton-line" /><div className="ct-skeleton-line" style={{ width: '55%' }} /></div>
    </div>
  )
}

export default function VideoGrid({ videos, loading, minWidth = 200 }) {
  if (loading) return (
    <div role="status" aria-label="Yükleniyor" style={{ display: 'grid', gridTemplateColumns: `repeat(auto-fill, minmax(${minWidth}px, 1fr))`, gap: '1rem' }}>
      {Array.from({ length: 12 }, (_, i) => <VideoCardSkeleton key={i} />)}
    </div>
  )
  if (!videos?.length) return (
    <div className="empty-state">
      <div className="empty-state-icon">🎬</div>
      <h3>İçerik bulunamadı</h3>
      <p>Farklı bir arama veya filtre deneyin.</p>
    </div>
  )
  return (
    <div style={{ display: 'grid', gridTemplateColumns: `repeat(auto-fill, minmax(${minWidth}px, 1fr))`, gap: '1rem' }}>
      {videos.map(v => <VideoCard key={v.id} video={v} />)}
    </div>
  )
}
