import { useEffect } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchHomeRows } from '../../features/home/homeSlice'
import HeroBanner from '../../components/video/HeroBanner'
import VideoCarousel from '../../components/video/VideoCarousel'
import { VideoCardSkeleton } from '../../components/video/VideoGrid'

export default function HomePage() {
  const dispatch = useDispatch()
  const { hero, rows, loading, error } = useSelector(s => s.home)

  useEffect(() => {
    dispatch(fetchHomeRows())
  }, [dispatch])

  if (loading && !rows.length) return (
    <div role="status" aria-label="Ana sayfa yükleniyor" style={{ padding: '3rem 2rem', maxWidth: 1400, margin: '0 auto' }}>
      {[0, 1].map(r => (
        <div key={r} className="carousel-scroll" style={{ marginBottom: '2.5rem', overflow: 'hidden' }}>
          {Array.from({ length: 7 }, (_, i) => <VideoCardSkeleton key={i} />)}
        </div>
      ))}
    </div>
  )
  if (error) return <div className="ct-alert ct-alert-error" style={{ margin: '2rem' }}>{error}</div>

  return (
    <div>
      {hero && <HeroBanner video={hero} />}
      <div style={{ padding: '3rem 2rem', maxWidth: 1400, margin: '0 auto' }}>
        {rows.map((row, i) => (
          <VideoCarousel
            key={i}
            title={row.title}
            type={row.type}
            genre={row.genre}
            items={row.items}
          />
        ))}
      </div>
    </div>
  )
}
