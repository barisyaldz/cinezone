import { useEffect } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchContinueWatching } from '../../features/me/meSlice'
import * as meApi from '../../api/meApi'
import AppSpinner from '../../components/common/AppSpinner'
import { formatProgressPercent, formatDuration } from '../../utils/formatters'
import { FiPlay, FiTrash2 } from 'react-icons/fi'
import { useNavigate, Link } from 'react-router-dom'

export default function ContinueWatchingPage() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { continueWatching, loading } = useSelector(s => s.me)

  useEffect(() => { dispatch(fetchContinueWatching()) }, [dispatch])

  const handleClear = async (videoId) => {
    try { await meApi.clearProgress(videoId); dispatch(fetchContinueWatching()) } catch {}
  }

  if (loading && !continueWatching?.length) return <AppSpinner />

  return (
    <div style={{ padding: '2rem', maxWidth: 900, margin: '0 auto' }}>
      <div className="page-header">
        <h1>▶️ Kaldığın Yerden Devam Et</h1>
        <p>{continueWatching?.length ?? 0} içerik yarım kaldı</p>
      </div>

      {!continueWatching?.length ? (
        <div className="empty-state"><div className="empty-state-icon">▶️</div><h3>Devam edecek içerik yok</h3><p>Bir film izlemeye başlayın ve kaldığınız yerden devam edin.</p><Link to="/browse" className="btn-primary-ct" style={{ marginTop: '1rem' }}>Filmleri Keşfet</Link></div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          {continueWatching.map(item => {
            const pct = formatProgressPercent(item.positionSeconds, item.durationSeconds)
            return (
              <div key={item.video?.id} className="ct-card" style={{ padding: '1.25rem', display: 'flex', gap: '1.25rem', alignItems: 'center' }}>
                <img src={item.video?.posterUrl || ''} alt={item.video?.title} style={{ width: 80, height: 120, objectFit: 'cover', borderRadius: 8, flexShrink: 0 }} />
                <div style={{ flex: 1 }}>
                  <h3 style={{ fontWeight: 700, marginBottom: '.3rem' }}>{item.video?.title}</h3>
                  <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginBottom: '.75rem' }}>
                    {formatDuration(item.positionSeconds)} / {formatDuration(item.durationSeconds)} ({pct}%)
                  </p>
                  <div className="ct-progress" style={{ height: 8 }}>
                    <div className="ct-progress-bar" style={{ width: `${pct}%` }} />
                  </div>
                </div>
                <div style={{ display: 'flex', flexDirection: 'column', gap: '.5rem' }}>
                  <button className="btn-primary-ct" onClick={() => navigate(item.video?.localVideoUrl ? `/watch/${item.video.id}` : `/movies/${item.video?.id}`)}>
                    <FiPlay /> Devam Et
                  </button>
                  <button className="btn-ghost-ct" onClick={() => handleClear(item.video?.id)}>
                    <FiTrash2 /> Sıfırla
                  </button>
                </div>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
