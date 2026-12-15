import { useRef } from 'react'
import { FiChevronLeft, FiChevronRight, FiArrowRight } from 'react-icons/fi'
import { useNavigate } from 'react-router-dom'
import VideoCard from './VideoCard'

export default function VideoCarousel({ title, type, genre, items = [] }) {
  const scrollRef = useRef(null)
  const navigate = useNavigate()

  const scroll = (dir) => {
    if (scrollRef.current) scrollRef.current.scrollLeft += dir * 600
  }

  const handleSeeAll = () => {
    if (type === 'TRENDING') navigate('/trending')
    else if (type === 'TOP_RATED') navigate('/top-rated')
    else if (type === 'NEW_RELEASES') navigate('/new-releases')
    else if (type === 'GENRE' && genre) navigate(`/genre/${encodeURIComponent(genre)}`)
    else navigate('/browse')
  }

  if (!items.length) return null

  return (
    <div style={{ marginBottom: '2.5rem' }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '1rem' }}>
        <h2 className="ct-section-title">{title}</h2>
        <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
          <button
            onClick={handleSeeAll}
            style={{ background: 'none', border: 'none', color: 'var(--ct-secondary)', fontSize: '.85rem', fontWeight: 600, cursor: 'pointer', display: 'flex', alignItems: 'center', gap: '.25rem' }}
          >
            Tümünü Gör <FiArrowRight size={14} />
          </button>
          <button className="btn-ghost-ct" style={{ padding: '.3rem .5rem' }} onClick={() => scroll(-1)}><FiChevronLeft /></button>
          <button className="btn-ghost-ct" style={{ padding: '.3rem .5rem' }} onClick={() => scroll(1)}><FiChevronRight /></button>
        </div>
      </div>
      <div className="carousel-scroll" ref={scrollRef}>
        {items.map(v => <VideoCard key={v.id} video={v} />)}
      </div>
    </div>
  )
}
