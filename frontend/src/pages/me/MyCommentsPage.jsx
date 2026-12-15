import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { FiEdit2, FiHeart, FiMessageSquare, FiTrash2 } from 'react-icons/fi'
import { deleteMyComment, getMyComments } from '../../api/meApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppPagination from '../../components/common/AppPagination'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import CommentEditor from '../../components/common/CommentEditor'
import { PLACEHOLDER_POSTER } from '../../utils/constants'
import { formatTimeAgo } from '../../utils/formatters'

export default function MyCommentsPage() {
  const [data, setData] = useState(null)
  const [page, setPage] = useState(0)
  const [error, setError] = useState('')
  const [editingId, setEditingId] = useState(null)
  const [deleting, setDeleting] = useState(null)

  const load = useCallback(() => {
    getMyComments(page)
      .then(r => {
        // Son sayfadaki tek yorum silindiyse bir önceki sayfaya dön.
        if (!r.data.content.length && page > 0) setPage(page - 1)
        else { setData(r.data); setError('') }
      })
      .catch(e => setError(e.response?.data?.message || 'Yorumlar yüklenemedi.'))
  }, [page])

  useEffect(load, [load])

  const handleDelete = async () => {
    const target = deleting
    setDeleting(null)
    try {
      await deleteMyComment(target.id)
      load()
    } catch (e) {
      setError(e.response?.data?.message || 'Yorum silinemedi.')
    }
  }

  return (
    <div style={{ maxWidth: 800, margin: '0 auto', padding: '2rem 1rem' }}>
      <div className="page-header">
        <h1>Yorumlarım</h1>
        <p>{data ? `${data.totalElements} yorum ve yanıt` : 'Yazdığın yorum ve yanıtlar'}</p>
      </div>

      {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      {!data ? (!error && <AppSpinner />) : data.content.length === 0 ? (
        <div className="empty-state">
          <div className="empty-state-icon"><FiMessageSquare /></div>
          <h3>Henüz yorum yazmadın</h3>
          <p>İzlediğin filmlerin sayfasından yorum yapabilirsin.</p>
          <Link to="/browse" className="btn-primary-ct">Filmlere göz at</Link>
        </div>
      ) : data.content.map(c => (
        <div key={c.id} className="ct-card" style={{ display: 'flex', gap: '1rem', padding: '1rem', marginBottom: '.75rem' }}>
          <Link to={`/movies/${c.videoId}`} style={{ flexShrink: 0 }}>
            <img src={c.posterUrl || PLACEHOLDER_POSTER} alt="" style={{ width: 54, height: 81, objectFit: 'cover', borderRadius: 6 }} />
          </Link>
          <div style={{ flex: 1, minWidth: 0 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', gap: '.75rem', alignItems: 'flex-start' }}>
              <div style={{ minWidth: 0 }}>
                <Link to={`/movies/${c.videoId}`} style={{ fontWeight: 700, color: 'var(--ct-text)', textDecoration: 'none' }}>
                  {c.videoTitle || 'Silinmiş film'}
                </Link>
                <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)' }}>
                  {c.reply ? 'Yanıt' : 'Yorum'} · {formatTimeAgo(c.createdAt)}
                  {c.edited && ' · düzenlendi'}
                  {c.spoiler && <span style={{ color: 'var(--ct-warning)' }}> · spoiler olarak işaretlendi</span>}
                </div>
              </div>
              <div style={{ display: 'flex', flexShrink: 0 }}>
                <button className="btn-ghost-ct" title="Düzenle" aria-label="Düzenle" onClick={() => setEditingId(c.id)}><FiEdit2 size={14} /></button>
                <button className="btn-ghost-ct" title="Sil" aria-label="Sil" style={{ color: 'var(--ct-danger)' }} onClick={() => setDeleting(c)}><FiTrash2 size={14} /></button>
              </div>
            </div>
            {editingId === c.id ? (
              <CommentEditor commentId={c.id} initialText={c.comment} onCancel={() => setEditingId(null)}
                onSaved={() => { setEditingId(null); load() }} />
            ) : (
              <p style={{ margin: '.5rem 0', lineHeight: 1.6, overflowWrap: 'anywhere' }}>{c.comment}</p>
            )}
            <div style={{ display: 'flex', gap: '1rem', fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>
              <span><FiHeart size={12} /> {c.likeCount}</span>
              {!c.reply && <span><FiMessageSquare size={12} /> {c.replyCount}</span>}
            </div>
          </div>
        </div>
      ))}

      <AppPagination page={page} totalPages={data?.totalPages} onChange={setPage} />

      <ConfirmDialog open={!!deleting} title={deleting?.reply ? 'Yanıtı Sil' : 'Yorumu Sil'} danger confirmLabel="Sil"
        message={deleting?.replyCount > 0
          ? `Bu yorum ve altındaki ${deleting.replyCount} yanıt kalıcı olarak silinecek.`
          : 'Bu yorum kalıcı olarak silinecek.'}
        onCancel={() => setDeleting(null)} onConfirm={handleDelete} />
    </div>
  )
}
