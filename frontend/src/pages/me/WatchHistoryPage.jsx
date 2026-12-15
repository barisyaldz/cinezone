import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchWatchHistory } from '../../features/me/meSlice'
import * as meApi from '../../api/meApi'
import AppPagination from '../../components/common/AppPagination'
import AppSpinner from '../../components/common/AppSpinner'
import AppModal from '../../components/common/AppModal'
import { formatTimeAgo } from '../../utils/formatters'
import { FiClock, FiTrash2, FiPlay } from 'react-icons/fi'
import { useNavigate, Link } from 'react-router-dom'

export default function WatchHistoryPage() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { watchHistory, loading } = useSelector(s => s.me)
  const [page, setPage] = useState(0)
  const [confirmClear, setConfirmClear] = useState(false)

  useEffect(() => { dispatch(fetchWatchHistory({ page, size: 20 })) }, [dispatch, page])

  const handleDelete = async (videoId) => {
    try { await meApi.deleteWatchHistory(videoId); dispatch(fetchWatchHistory({ page, size: 20 })) } catch {}
  }

  const handleClear = async () => {
    try { await meApi.clearWatchHistory(); setConfirmClear(false); dispatch(fetchWatchHistory({ page: 0, size: 20 })) } catch {}
  }

  if (loading && !watchHistory) return <AppSpinner text="Geçmiş yükleniyor…" />

  const items = watchHistory?.content || []

  return (
    <div style={{ padding: '2rem', maxWidth: 900, margin: '0 auto' }}>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <h1 style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}><FiClock color="var(--ct-primary)" /> İzleme Geçmişi</h1>
          <p>{watchHistory?.totalElements ?? 0} içerik izlendi</p>
        </div>
        {items.length > 0 && (
          <button className="btn-danger-ct" onClick={() => setConfirmClear(true)}>
            <FiTrash2 /> Tümünü Temizle
          </button>
        )}
      </div>

      {items.length === 0 ? (
        <div className="empty-state"><div className="empty-state-icon"><FiClock /></div><h3>Geçmiş boş</h3><p>Henüz hiç film izlemediniz.</p><Link to="/browse" className="btn-primary-ct" style={{ marginTop: '1rem' }}>Filmleri Keşfet</Link></div>
      ) : (
        <div className="ct-card">
          {items.map(item => (
            <div key={item.video?.id} className="comment-item" style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
              <img src={item.video?.posterUrl || ''} alt={item.video?.title} style={{ width: 50, height: 75, objectFit: 'cover', borderRadius: 6, flexShrink: 0 }} />
              <div style={{ flex: 1 }}>
                <div style={{ fontWeight: 700, marginBottom: '.2rem' }}>{item.video?.title}</div>
                <div style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>{formatTimeAgo(item.watchedAt)}</div>
              </div>
              <div style={{ display: 'flex', gap: '.5rem' }}>
                <button className="btn-ghost-ct" onClick={() => navigate(`/movies/${item.video?.id}`)}><FiPlay size={15} /></button>
                <button className="btn-ghost-ct" style={{ color: 'var(--ct-accent)' }} onClick={() => handleDelete(item.video?.id)}><FiTrash2 size={15} /></button>
              </div>
            </div>
          ))}
        </div>
      )}

      <AppPagination page={page} totalPages={watchHistory?.totalPages} onChange={setPage} />

      <AppModal open={confirmClear} onClose={() => setConfirmClear(false)} title="Geçmişi Temizle">
        <p style={{ color: 'var(--ct-text-muted)', marginBottom: '1.5rem' }}>Tüm izleme geçmişiniz silinecek. Bu işlem geri alınamaz.</p>
        <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
          <button className="btn-ghost-ct" onClick={() => setConfirmClear(false)}>İptal</button>
          <button className="btn-danger-ct" onClick={handleClear}>Evet, Temizle</button>
        </div>
      </AppModal>
    </div>
  )
}
