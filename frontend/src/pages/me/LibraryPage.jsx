import { Link } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchLibrary } from '../../features/me/meSlice'
import VideoGrid from '../../components/video/VideoGrid'
import AppSpinner from '../../components/common/AppSpinner'
import { formatProgressPercent, formatTimeAgo } from '../../utils/formatters'
import { FiBookmark, FiHeart, FiStar, FiClock, FiPlay } from 'react-icons/fi'

const TABS = [
  { key: 'watchlist', label: 'İzleme Listesi', icon: FiBookmark },
  { key: 'liked', label: 'Beğendiklerim', icon: FiHeart },
  { key: 'rated', label: 'Puanladıklarım', icon: FiStar },
  { key: 'continueWatching', label: 'Devam Et', icon: FiPlay },
  { key: 'watchHistory', label: 'Geçmiş', icon: FiClock },
]

export default function LibraryPage() {
  const dispatch = useDispatch()
  const { library, loading } = useSelector(s => s.me)
  const [tab, setTab] = useState('watchlist')

  useEffect(() => { dispatch(fetchLibrary()) }, [dispatch])

  if (loading && !library) return <AppSpinner text="Kütüphane yükleniyor…" />

  const renderContent = () => {
    if (!library) return null
    if (tab === 'watchlist') return <VideoGrid videos={library.watchlist} />
    if (tab === 'liked') return <VideoGrid videos={library.liked} />
    if (tab === 'rated') return (
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(180px, 1fr))', gap: '1rem' }}>
        {library.rated?.map(item => (
          <div key={item.video?.id} style={{ position: 'relative' }}>
            <div style={{ position: 'absolute', top: '.5rem', right: '.5rem', zIndex: 2, background: 'rgba(14,14,26,.9)', borderRadius: 6, padding: '.2rem .5rem', fontWeight: 700, color: 'var(--ct-warning)', fontSize: '.85rem' }}>
              {item.myRating}/10
            </div>
            <VideoGrid videos={[item.video]} />
          </div>
        ))}
      </div>
    )
    if (tab === 'continueWatching') return (
      <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
        {library.continueWatching?.map(item => (
          <div key={item.video?.id} className="ct-card" style={{ padding: '1rem', display: 'flex', gap: '1rem', alignItems: 'center' }}>
            <img src={item.video?.posterUrl || ''} alt={item.video?.title} style={{ width: 60, height: 90, objectFit: 'cover', borderRadius: 8 }} />
            <div style={{ flex: 1 }}>
              <div style={{ fontWeight: 700, marginBottom: '.35rem' }}>{item.video?.title}</div>
              <div style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)', marginBottom: '.5rem' }}>{formatProgressPercent(item.positionSeconds, item.durationSeconds)}% izlendi</div>
              <div className="ct-progress"><div className="ct-progress-bar" style={{ width: `${formatProgressPercent(item.positionSeconds, item.durationSeconds)}%` }} /></div>
            </div>
            <Link to={item.video?.localVideoUrl ? `/watch/${item.video.id}` : `/movies/${item.video?.id}`} className="btn-primary-ct" style={{ padding: '.4rem .9rem' }}><FiPlay /> Devam</Link>
          </div>
        ))}
      </div>
    )
    if (tab === 'watchHistory') return (
      <div style={{ display: 'flex', flexDirection: 'column', gap: '.5rem' }}>
        {library.watchHistory?.map(item => (
          <div key={item.video?.id} className="ct-card" style={{ padding: '1rem', display: 'flex', gap: '1rem', alignItems: 'center' }}>
            <img src={item.video?.posterUrl || ''} alt={item.video?.title} style={{ width: 50, height: 75, objectFit: 'cover', borderRadius: 6 }} />
            <div style={{ flex: 1 }}>
              <div style={{ fontWeight: 700 }}>{item.video?.title}</div>
              <div style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>{formatTimeAgo(item.watchedAt)}</div>
            </div>
            <Link to={`/movies/${item.video?.id}`} className="btn-ghost-ct"><FiPlay /></Link>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div style={{ padding: '2rem', maxWidth: 1200, margin: '0 auto' }}>
      <div className="page-header">
        <h1>📚 Kütüphanem</h1>
        <p>Tüm listeleriniz tek yerde</p>
      </div>
      <div className="ct-tabs">
        {TABS.map(t => (
          <button key={t.key} className={`ct-tab ${tab === t.key ? 'active' : ''}`} onClick={() => setTab(t.key)} style={{ display: 'flex', alignItems: 'center', gap: '.4rem', background: 'none', border: 'none', cursor: 'pointer' }}>
            <t.icon size={14} /> {t.label}
            {library && (
              <span className="ct-badge ct-badge-gray" style={{ fontSize: '.7rem', padding: '.1rem .4rem' }}>
                {library[t.key]?.length ?? 0}
              </span>
            )}
          </button>
        ))}
      </div>
      {renderContent()}
      {library && !library[tab]?.length && (
        <div className="empty-state"><div className="empty-state-icon">📭</div><h3>Henüz içerik yok</h3><p>Bu liste boş görünüyor.</p><Link to="/browse" className="btn-primary-ct" style={{ marginTop: '1rem' }}>Filmleri Keşfet</Link></div>
      )}
    </div>
  )
}
