import { Link } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchAdminComments, deleteCommentThunk } from '../../features/admin/adminSlice'
import AppPagination from '../../components/common/AppPagination'
import AppSpinner from '../../components/common/AppSpinner'
import AppModal from '../../components/common/AppModal'
import { formatTimeAgo } from '../../utils/formatters'
import { FiTrash2, FiMessageSquare, FiUser, FiSearch } from 'react-icons/fi'
import { useDebounce } from '../../hooks/useDebounce'

export default function AdminCommentsPage() {
  const dispatch = useDispatch()
  const { commentsPage, loading } = useSelector(s => s.admin)
  const [page, setPage] = useState(0)
  const [query, setQuery] = useState('')
  const [deleting, setDeleting] = useState(null)
  const debouncedQuery = useDebounce(query)

  useEffect(() => { setPage(0) }, [debouncedQuery])

  useEffect(() => {
    dispatch(fetchAdminComments({ page, size: 20, query: debouncedQuery || undefined }))
  }, [dispatch, page, debouncedQuery])

  const handleDelete = async () => {
    if (!deleting) return
    await dispatch(deleteCommentThunk(deleting.id))
    setDeleting(null)
  }

  return (
    <div>
      <div className="page-header">
        <h1>💬 Yorum Yönetimi</h1>
        <p>{commentsPage?.totalElements ?? 0} yorum mevcut</p>
      </div>

      <div className="ct-card" style={{ padding: '1.5rem' }}>
        <div className="search-bar" style={{ marginBottom: '1rem' }}>
          <FiSearch className="search-bar-icon" />
          <input
            className="ct-input"
            placeholder="Yorum, kullanıcı e-postası veya video başlığı ile ara…"
            value={query}
            onChange={e => setQuery(e.target.value)}
            style={{ paddingLeft: '2.5rem' }}
          />
        </div>
        {loading ? <AppSpinner /> : (
          <div>
            {commentsPage?.content?.length === 0 ? (
              <div className="empty-state"><div className="empty-state-icon"><FiMessageSquare /></div><h3>Henüz yorum yok</h3></div>
            ) : commentsPage?.content?.map(c => (
              <div key={c.id} className="comment-item" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '1rem' }}>
                <div style={{ flex: 1 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '.75rem', marginBottom: '.35rem', flexWrap: 'wrap' }}>
                    <Link to={`/admin/users/${c.userId}`} className="comment-user" style={{ textDecoration: 'none' }}><FiUser size={12} /> {c.userEmail || `User #${c.userId}`}</Link>
                    <span style={{ color: 'var(--ct-text-muted)', fontSize: '.78rem' }}>→</span>
                    <Link to={`/movies/${c.videoId}`} style={{ color: 'var(--ct-info)', fontSize: '.82rem', fontWeight: 600, textDecoration: 'none' }}>{c.videoTitle || `Video #${c.videoId}`}</Link>
                    <span className="comment-time">{formatTimeAgo(c.createdAt)}</span>
                  </div>
                  <p className="comment-text" style={{ marginLeft: 0 }}>{c.comment}</p>
                </div>
                <button className="btn-ghost-ct" style={{ color: 'var(--ct-accent)', flexShrink: 0 }} onClick={() => setDeleting(c)}>
                  <FiTrash2 size={15} />
                </button>
              </div>
            ))}
          </div>
        )}
        <AppPagination page={page} totalPages={commentsPage?.totalPages} onChange={setPage} />
      </div>

      <AppModal open={!!deleting} onClose={() => setDeleting(null)} title="Yorumu Sil">
        <p style={{ color: 'var(--ct-text-muted)', marginBottom: '.75rem' }}>Bu yorum silinecek:</p>
        {deleting && <div className="ct-alert ct-alert-info" style={{ marginBottom: '1.5rem' }}>"{deleting.comment?.slice(0, 100)}…"</div>}
        <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
          <button className="btn-ghost-ct" onClick={() => setDeleting(null)}>İptal</button>
          <button className="btn-danger-ct" onClick={handleDelete}><FiTrash2 /> Sil</button>
        </div>
      </AppModal>
    </div>
  )
}
