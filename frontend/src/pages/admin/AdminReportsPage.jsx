import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import * as reportsApi from '../../api/reportsApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppBadge from '../../components/common/AppBadge'
import AppPagination from '../../components/common/AppPagination'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import { formatDate } from '../../utils/formatters'
import { FiFlag, FiMessageSquare, FiFilm, FiCheck, FiExternalLink, FiMail, FiUser } from 'react-icons/fi'

const STATUS_LABELS = { PENDING: { label: 'Bekliyor', variant: 'yellow' }, RESOLVED: { label: 'Çözüldü', variant: 'green' } }
const TYPE_LABELS = {
  COMMENT: { label: 'Yorum', icon: <FiMessageSquare size={11} />, variant: 'blue' },
  VIDEO: { label: 'Film', icon: <FiFilm size={11} />, variant: 'purple' },
  MESSAGE: { label: 'Mesaj', icon: <FiMail size={11} />, variant: 'yellow' },
}

export default function AdminReportsPage() {
  const navigate = useNavigate()
  const [reports, setReports] = useState(null)
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState(0)
  const [statusFilter, setStatusFilter] = useState('')
  const [dialog, setDialog] = useState({ open: false, reportId: null })
  const [response, setResponse] = useState('')
  const [resolving, setResolving] = useState(false)
  const [msg, setMsg] = useState('')

  const load = async () => {
    setLoading(true)
    try { setReports((await reportsApi.getAdminReports(statusFilter, page)).data) } catch {}
    setLoading(false)
  }

  useEffect(() => { load() }, [page, statusFilter])

  const openResolve = (id) => { setDialog({ open: true, reportId: id }); setResponse('') }
  const closeResolve = () => setDialog({ open: false, reportId: null })

  const handleResolve = async () => {
    if (!response.trim()) return
    setResolving(true)
    try {
      await reportsApi.resolveReport(dialog.reportId, response)
      setMsg('Şikâyet çözüme kavuşturuldu ve kullanıcıya bildirim gönderildi.')
      closeResolve()
      load()
    } catch (e) { setMsg(e.response?.data?.message || 'Hata oluştu') }
    setResolving(false)
    setTimeout(() => setMsg(''), 4000)
  }

  return (
    <div>
      {/* Resolve dialog */}
      {dialog.open && (
        <div onClick={closeResolve} style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,.82)', backdropFilter: 'blur(2px)', zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem' }}>
          <div onClick={e => e.stopPropagation()} style={{ background: 'var(--ct-bg-card)', border: '1px solid var(--ct-border)', borderRadius: '14px', padding: '2rem', maxWidth: 480, width: '100%' }}>
            <h3 style={{ fontWeight: 800, marginBottom: '.75rem' }}>Şikâyeti Çözüme Kavuştur</h3>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem', marginBottom: '1rem' }}>Kullanıcıya geri bildirim mesajı yazın:</p>
            <textarea
              className="ct-input"
              rows={4}
              style={{ width: '100%', resize: 'vertical' }}
              placeholder="Kullanıcıya gönderilecek yanıt..."
              value={response}
              onChange={e => setResponse(e.target.value)}
              autoFocus
            />
            <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1rem' }}>
              <button className="btn-ghost-ct" onClick={closeResolve}>İptal</button>
              <button className="btn-primary-ct" onClick={handleResolve} disabled={resolving || response.trim().length < 5}>
                <FiCheck /> {resolving ? 'Gönderiliyor…' : 'Çözüme Kavuştur'}
              </button>
            </div>
          </div>
        </div>
      )}

      <div className="page-header">
        <h1><FiFlag /> Şikâyetler</h1>
        <p>Kullanıcı bildirimleri ve şikayetler</p>
      </div>

      {msg && <div className="ct-alert ct-alert-success" style={{ marginBottom: '1rem' }}>{msg}</div>}

      <div className="ct-card" style={{ padding: '1.5rem' }}>
        <div style={{ display: 'flex', gap: '.5rem', marginBottom: '1.25rem', flexWrap: 'wrap' }}>
          {[['', 'Tümü'], ['PENDING', 'Bekleyenler'], ['RESOLVED', 'Çözülenler']].map(([val, lbl]) => (
            <button key={val} onClick={() => { setStatusFilter(val); setPage(0) }}
              className={statusFilter === val ? 'btn-primary-ct' : 'btn-outline-ct'}
              style={{ padding: '.4rem .9rem', fontSize: '.88rem' }}>
              {lbl}
            </button>
          ))}
        </div>

        {loading ? <AppSpinner /> : !reports?.content?.length ? (
          <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem 0' }}>Şikâyet yok.</p>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table className="ct-table">
              <thead>
                <tr><th>Tip</th><th>Gönderen</th><th>Bildirilen</th><th>İçerik</th><th>Mesaj</th><th>Durum</th><th>Tarih</th><th></th></tr>
              </thead>
              <tbody>
                {reports.content.map(r => {
                  const targetLink = r.link || (r.type === 'VIDEO' ? `/movies/${r.targetId}` : null)
                  return (
                    <tr key={r.id}>
                      <td>
                        <AppBadge variant={TYPE_LABELS[r.type]?.variant || 'gray'}>
                          {TYPE_LABELS[r.type]?.icon} {TYPE_LABELS[r.type]?.label}
                        </AppBadge>
                      </td>
                      <td style={{ fontSize: '.85rem' }}>{r.reporterEmail}</td>
                      <td style={{ fontSize: '.85rem' }}>
                        {/* Kullanıcı detayında yönetim kartı (uyarı, timeout, ban…) bulunur. */}
                        {r.reportedUserId ? (
                          <button onClick={() => navigate(`/admin/users/${r.reportedUserId}`)} title="Kullanıcı detayına git (yaptırım uygulamak için)"
                            style={{ background: 'none', border: 'none', padding: 0, cursor: 'pointer', color: 'var(--ct-secondary)', fontWeight: 600, display: 'inline-flex', alignItems: 'center', gap: '.3rem' }}>
                            <FiUser size={12} /> {r.reportedUserName || `Kullanıcı #${r.reportedUserId}`}
                          </button>
                        ) : <span style={{ color: 'var(--ct-text-dim)' }}>—</span>}
                      </td>
                      <td style={{ fontSize: '.82rem', maxWidth: 220 }}>
                        {targetLink ? (
                          <button
                            onClick={() => navigate(targetLink)}
                            title="İçeriğe git"
                            style={{ background: 'none', border: 'none', padding: 0, textAlign: 'left', cursor: 'pointer', color: 'var(--ct-secondary)', fontWeight: 600, display: 'flex', alignItems: 'flex-start', gap: '.3rem' }}
                          >
                            <FiExternalLink size={12} style={{ flexShrink: 0, marginTop: 3 }} />
                            <span style={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden', overflowWrap: 'anywhere' }}>
                              {r.targetPreview}
                            </span>
                          </button>
                        ) : (
                          <span style={{ color: 'var(--ct-text-muted)', display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
                            {r.targetPreview}
                          </span>
                        )}
                      </td>
                      <td style={{ fontSize: '.82rem', maxWidth: 250 }}>
                        <span style={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
                          {r.message}
                        </span>
                      </td>
                      <td>
                        <AppBadge variant={STATUS_LABELS[r.status]?.variant}>
                          {STATUS_LABELS[r.status]?.label}
                        </AppBadge>
                        {r.status === 'RESOLVED' && r.responseMessage && (
                          <p style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)', marginTop: '.25rem' }}>
                            Yanıt: {r.responseMessage.substring(0, 60)}...
                          </p>
                        )}
                      </td>
                      <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)', whiteSpace: 'nowrap' }}>{formatDate(r.createdAt)}</td>
                      <td>
                        <div style={{ display: 'flex', gap: '.4rem', alignItems: 'center' }}>
                          {targetLink && (
                            <button className="btn-outline-ct" style={{ fontSize: '.78rem', padding: '.3rem .6rem' }} onClick={() => navigate(targetLink)}>
                              <FiExternalLink size={12} /> Git
                            </button>
                          )}
                          {r.status === 'PENDING' && (
                            <button className="btn-primary-ct" style={{ fontSize: '.8rem', padding: '.3rem .7rem' }} onClick={() => openResolve(r.id)}>
                              <FiCheck /> Yanıtla
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
        <AppPagination page={page} totalPages={reports?.totalPages} onChange={setPage} />
      </div>
    </div>
  )
}
