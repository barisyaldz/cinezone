import { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { useSelector } from 'react-redux'
import * as adminApi from '../../api/adminApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppBadge from '../../components/common/AppBadge'
import AppPagination from '../../components/common/AppPagination'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import { formatDate } from '../../utils/formatters'
import UserTagsCard from '../../components/admin/UserTagsCard'
import UserActivityTab, { formatMinutes } from '../../components/admin/UserActivityTab'
import AuditList from '../../components/admin/AuditList'
import ModerationPanel from '../../components/admin/ModerationPanel'
import { FiArrowLeft, FiShield, FiUser, FiToggleLeft, FiToggleRight, FiTrash2, FiMessageSquare, FiFilm, FiAlertCircle, FiAward, FiLock, FiSend, FiExternalLink, FiStar, FiHeart, FiBookmark, FiEye, FiClock, FiMonitor, FiFlag, FiList } from 'react-icons/fi'

function RoleBadge({ role }) {
  if (role === 'SUPERADMIN') return <AppBadge variant="yellow"><FiAward size={10} /> Site Yöneticisi</AppBadge>
  if (role === 'ADMIN')      return <AppBadge variant="purple"><FiShield size={10} /> Admin</AppBadge>
  return                            <AppBadge variant="gray"><FiUser size={10} /> Kullanıcı</AppBadge>
}

const TABS = [
  { id: 'profile', label: 'Profil', icon: <FiUser size={14} /> },
  { id: 'ratings', label: 'Puanlar', icon: <FiStar size={14} />, activity: true, count: 'ratings' },
  { id: 'comments', label: 'Yorumlar', icon: <FiMessageSquare size={14} />, count: 'comments' },
  { id: 'likes', label: 'Beğeniler', icon: <FiHeart size={14} />, activity: true, count: 'likes' },
  { id: 'watchlist', label: 'İzleme Listesi', icon: <FiBookmark size={14} />, activity: true, count: 'watchlist' },
  { id: 'must-watch', label: 'Mutlaka İzle', icon: <FiEye size={14} />, activity: true, count: 'mustWatch' },
  { id: 'watch-time', label: 'İzleme Süreleri', icon: <FiClock size={14} />, activity: true },
  { id: 'history', label: 'İzleme Geçmişi', icon: <FiFilm size={14} />, count: 'watched' },
  { id: 'logins', label: 'Girişler', icon: <FiMonitor size={14} />, activity: true },
  { id: 'reports', label: 'Şikâyetler', icon: <FiFlag size={14} />, activity: true },
  { id: 'audit', label: 'Yapılan İşlemler', icon: <FiList size={14} />, superAdminOnly: true },
]

/** Bu kullanıcıyı etkileyen yönetici işlemleri (yalnız site yöneticisi görür). */
function UserAudit({ userId }) {
  const [data, setData] = useState(null)
  const [page, setPage] = useState(0)
  useEffect(() => {
    adminApi.getAudit({ subjectUserId: userId, page }).then(r => setData(r.data)).catch(() => setData({ content: [], totalPages: 0 }))
  }, [userId, page])
  if (!data) return <AppSpinner />
  return (
    <div className="ct-card" style={{ padding: '1.5rem' }}>
      {data.content.length === 0
        ? <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem 0' }}>Bu kullanıcıya yapılmış kayıtlı bir işlem yok.</p>
        : <AuditList entries={data.content} />}
      <AppPagination page={page} totalPages={data.totalPages} onChange={setPage} />
    </div>
  )
}

export default function AdminUserDetailPage() {
  const { userId } = useParams()
  const navigate = useNavigate()
  const { user: me } = useSelector(s => s.auth)
  const isSuperAdmin = me?.role === 'SUPERADMIN'

  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [msg, setMsg] = useState({ text: '', type: 'success' })
  const [activeTab, setActiveTab] = useState('profile')
  const [summary, setSummary] = useState(null)
  const [dialog, setDialog] = useState({ open: false, title: '', message: '', onConfirm: null, danger: false, confirmLabel: 'Onayla' })
  const closeDialog = () => setDialog(d => ({ ...d, open: false }))
  const showConfirm = (title, message, onConfirm, danger = false, confirmLabel = 'Onayla') =>
    setDialog({ open: true, title, message, onConfirm, danger, confirmLabel })

  const [comments, setComments] = useState(null)
  const [commentsPage, setCommentsPage] = useState(0)
  const [commentsLoading, setCommentsLoading] = useState(false)

  const [history, setHistory] = useState(null)
  const [historyPage, setHistoryPage] = useState(0)
  const [historyLoading, setHistoryLoading] = useState(false)

  const loadUser = async () => {
    setLoading(true)
    try { setUser((await adminApi.getAdminUser(userId)).data) } catch {}
    setLoading(false)
  }

  const loadComments = async (page = 0) => {
    setCommentsLoading(true)
    try { setComments((await adminApi.getUserComments(userId, page)).data) } catch {}
    setCommentsLoading(false)
  }

  const loadHistory = async (page = 0) => {
    setHistoryLoading(true)
    try { setHistory((await adminApi.getUserWatchHistory(userId, page)).data) } catch {}
    setHistoryLoading(false)
  }

  useEffect(() => {
    loadUser()
    setSummary(null)
    adminApi.getUserActivitySummary(userId).then(r => setSummary(r.data)).catch(() => {})
  }, [userId])

  useEffect(() => {
    if (activeTab === 'comments' && !comments) loadComments(0)
    if (activeTab === 'history' && !history) loadHistory(0)
  }, [activeTab])

  useEffect(() => { loadComments(commentsPage) }, [commentsPage])
  useEffect(() => { loadHistory(historyPage) }, [historyPage])

  const notify = (text, type = 'success') => {
    setMsg({ text, type })
    setTimeout(() => setMsg({ text: '', type: 'success' }), 3000)
  }

  const handleMakeAdmin = () => showConfirm(
    'Admin Yap',
    `"${user.email}" kullanıcısı Admin rolüne atanacak. Admin paneline erişim yetkisi kazanacak.`,
    async () => { closeDialog(); try { setUser((await adminApi.updateUserRole(userId, 'ADMIN')).data); notify('Rol Admin olarak güncellendi') } catch (e) { notify(e.response?.data?.message || 'Hata', 'error') } }
  )

  const handleMakeSuperAdmin = () => showConfirm(
    'Site Yöneticisi Yap',
    `"${user.email}" kullanıcısı Site Yöneticisi yapılacak. Bu rol tam yetki verir — dikkatli kullanın.`,
    async () => { closeDialog(); try { setUser((await adminApi.updateUserRole(userId, 'SUPERADMIN')).data); notify('Site Yöneticisi olarak güncellendi') } catch (e) { notify(e.response?.data?.message || 'Hata', 'error') } },
    false, 'Site Yöneticisi Yap'
  )

  const handleDemote = () => showConfirm(
    'Rolü Düşür',
    `"${user.email}" kullanıcısının Admin yetkisi kaldırılacak ve standart kullanıcıya dönecek.`,
    async () => { closeDialog(); try { setUser((await adminApi.updateUserRole(userId, 'USER')).data); notify('Rol User olarak güncellendi') } catch (e) { notify(e.response?.data?.message || 'Hata', 'error') } },
    true, 'Rolü Düşür'
  )

  const handleStatusToggle = () => showConfirm(
    user.enabled ? 'Devre Dışı Bırak' : 'Hesabı Aktifleştir',
    user.enabled
      ? `"${user.email}" hesabı devre dışı bırakılacak. Kullanıcı giriş yapamayacak.`
      : `"${user.email}" hesabı yeniden aktifleştirilecek.`,
    async () => { closeDialog(); try { setUser((await adminApi.updateUserStatus(userId, !user.enabled)).data); notify('Durum güncellendi') } catch (e) { notify(e.response?.data?.message || 'Hata', 'error') } },
    user.enabled
  )

  const handleSendMessage = () => {
    let msg = ''
    showConfirm(
      'Kullanıcıya Mesaj Gönder',
      <div>
        <p style={{ color: 'var(--ct-text-muted)', marginBottom: '.75rem', fontSize: '.9rem' }}>
          Bu mesaj kullanıcının bildirim kutusuna gönderilecek.
        </p>
        <textarea className="ct-input" rows={3} style={{ width: '100%', resize: 'vertical' }}
          placeholder="Mesajınızı yazın..."
          onChange={e => { msg = e.target.value }}
          autoFocus />
      </div>,
      async () => {
        closeDialog()
        if (!msg.trim()) return
        try { await adminApi.sendUserMessage(userId, msg); notify('Mesaj gönderildi') }
        catch (e) { notify(e.response?.data?.message || 'Hata', 'error') }
      },
      false, 'Gönder'
    )
  }

  const handleDelete = () => showConfirm(
    'Kullanıcıyı Kalıcı Olarak Sil',
    `"${user.email}" hesabı ve tüm verileri (yorumlar, izleme geçmişi, favoriler) kalıcı olarak silinecek. Bu işlem geri alınamaz.`,
    async () => { closeDialog(); try { await adminApi.deleteUser(userId); navigate('/admin/users') } catch (e) { notify(e.response?.data?.message || 'Silme başarısız', 'error') } },
    true, 'Kalıcı Olarak Sil'
  )

  const handleDeleteComment = (commentId) => showConfirm(
    'Yorumu Sil',
    'Bu yorum kalıcı olarak silinecek.',
    async () => { closeDialog(); try { await adminApi.deleteComment(commentId); loadComments(commentsPage); notify('Yorum silindi') } catch { notify('Yorum silinemedi', 'error') } },
    true, 'Yorumu Sil'
  )

  if (loading) return <AppSpinner />
  if (!user) return <div className="ct-alert ct-alert-error">Kullanıcı bulunamadı</div>

  const isSuperTarget  = user.role === 'SUPERADMIN'
  const isAdminTarget  = user.role === 'ADMIN'
  const isProtected    = isSuperTarget || (isAdminTarget && !isSuperAdmin)

  return (
    <div style={{ maxWidth: 960 }}>
      <ConfirmDialog {...dialog} onCancel={closeDialog} />

      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '.5rem', marginBottom: '1.5rem' }}>
        <button className="btn-ghost-ct" onClick={() => navigate('/admin/users')}>
          <FiArrowLeft /> Kullanıcılar
        </button>
        <div style={{ display: 'flex', gap: '.5rem', flexWrap: 'wrap' }}>
          <button className="btn-outline-ct" onClick={() => navigate(`/users/${userId}`)}>
            <FiExternalLink /> Sitedeki Profili
          </button>
          {String(me?.id) !== String(userId) && (
            <button className="btn-outline-ct" onClick={() => navigate(`/messages/${userId}`)}>
              <FiSend /> Mesaj Gönder
            </button>
          )}
        </div>
      </div>

      <div className="page-header"><h1>Kullanıcı Detayı</h1></div>

      {msg.text && (
        <div className={`ct-alert ct-alert-${msg.type}`} style={{ marginBottom: '1rem' }}>{msg.text}</div>
      )}

  
      <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '1rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
            <div style={{ width: 56, height: 56, borderRadius: '50%', background: 'linear-gradient(135deg, var(--ct-primary), var(--ct-secondary))', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: '1.4rem', fontWeight: 800, color: '#fff', flexShrink: 0 }}>
              {(user.displayName || user.email)[0].toUpperCase()}
            </div>
            <div>
              <h2 style={{ fontWeight: 800, marginBottom: '.15rem' }}>{user.displayName || '—'}</h2>
              <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>{user.email}</p>
            </div>
          </div>
          <div style={{ display: 'flex', gap: '.5rem', flexWrap: 'wrap' }}>
            <RoleBadge role={user.role} />
            {user.banned ? (
              <AppBadge variant="red">Banlı</AppBadge>
            ) : (
              <AppBadge variant={user.enabled ? 'green' : 'red'}>
                {user.enabled ? 'Aktif' : 'Devre Dışı'}
              </AppBadge>
            )}
          </div>
        </div>
      </div>


      {summary && (
        <div className="ct-card" style={{ padding: '1rem 1.5rem', marginBottom: '1rem', display: 'flex', gap: '1.75rem', flexWrap: 'wrap' }}>
          {[
            ['İzlediği süre', formatMinutes(summary.watchedSeconds)],
            ['Verdiği ortalama puan', summary.averageRating == null ? '—' : summary.averageRating.toFixed(1).replace('.', ',')],
            ['Yaptığı şikâyet', summary.reportsMade],
            ['Hakkındaki şikâyet', summary.reportsAbout],
          ].map(([label, value]) => (
            <div key={label}>
              <div style={{ fontWeight: 800, fontSize: '1.15rem' }}>{value}</div>
              <div style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>{label}</div>
            </div>
          ))}
        </div>
      )}

      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '.5rem', marginBottom: '1rem', borderBottom: '1px solid var(--ct-border)', paddingBottom: '.5rem' }}>
        {TABS.filter(t => !t.superAdminOnly || isSuperAdmin).map(tab => (
          <button key={tab.id} onClick={() => setActiveTab(tab.id)}
            style={{ display: 'flex', alignItems: 'center', gap: '.4rem', padding: '.5rem 1rem', borderRadius: '6px', border: 'none', cursor: 'pointer', fontWeight: activeTab === tab.id ? 700 : 400, background: activeTab === tab.id ? 'var(--ct-primary)' : 'transparent', color: activeTab === tab.id ? '#fff' : 'var(--ct-text-muted)', fontSize: '.9rem' }}>
            {tab.icon} {tab.label}{tab.count && summary ? ` (${summary[tab.count]})` : ''}
          </button>
        ))}
      </div>

  
      {TABS.find(t => t.id === activeTab)?.activity && <UserActivityTab key={`${userId}-${activeTab}`} userId={userId} kind={activeTab} />}
      {activeTab === 'audit' && isSuperAdmin && <UserAudit userId={userId} />}

      {activeTab === 'profile' && (
        <>
          <ModerationPanel userId={userId} onChange={() => adminApi.getAdminUser(userId).then(r => setUser(r.data)).catch(() => {})} />
          <UserTagsCard userId={userId} />
        </>
      )}

      {activeTab === 'profile' && (
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          <div style={{ display: 'grid', gap: '.5rem', marginBottom: '1.5rem' }}>
            {[
              ['ID', `#${user.id}`],
              ['Kayıt Tarihi', formatDate(user.createdAt)],
              ['Son Güncelleme', formatDate(user.updatedAt)],
            ].map(([k, v]) => (
              <div key={k} style={{ display: 'flex', justifyContent: 'space-between', padding: '.6rem 0', borderBottom: '1px solid var(--ct-border)' }}>
                <span style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>{k}</span>
                <span style={{ fontWeight: 600, fontSize: '.88rem' }}>{v}</span>
              </div>
            ))}
          </div>

          {isSuperTarget ? (
            <div className="ct-alert" style={{ display: 'flex', alignItems: 'center', gap: '.5rem', color: 'var(--ct-warning)', fontSize: '.88rem' }}>
              <FiLock /> Site Yöneticisi hesabı değiştirilemez veya silinemez.
            </div>
          ) : isProtected ? (
            <div className="ct-alert" style={{ display: 'flex', alignItems: 'center', gap: '.5rem', color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>
              <FiAlertCircle /> Admin hesaplarını yönetmek için Site Yöneticisi yetkisi gereklidir.
            </div>
          ) : (
            <div style={{ display: 'flex', gap: '.75rem', flexWrap: 'wrap' }}>
            
              {user.role === 'USER' && isSuperAdmin && (
                <button className="btn-outline-ct" onClick={handleMakeAdmin}
                  style={{ display: 'flex', alignItems: 'center', gap: '.4rem' }}>
                  <FiShield size={14} /> Admin Yap
                </button>
              )}
             
              {user.role === 'ADMIN' && isSuperAdmin && (
                <button className="btn-outline-ct" onClick={handleDemote}
                  style={{ display: 'flex', alignItems: 'center', gap: '.4rem' }}>
                  <FiUser size={14} /> User'a Düşür
                </button>
              )}
            
              {isSuperAdmin && user.role !== 'SUPERADMIN' && (
                <button className="btn-outline-ct" onClick={handleMakeSuperAdmin}
                  style={{ display: 'flex', alignItems: 'center', gap: '.4rem', color: 'var(--ct-warning)', borderColor: 'var(--ct-warning)' }}>
                  <FiAward size={14} /> Site Yöneticisi Yap
                </button>
              )}
         
              <button className="btn-outline-ct" onClick={handleSendMessage}
                style={{ display: 'flex', alignItems: 'center', gap: '.4rem' }}>
                <FiMessageSquare size={14} /> Mesaj Gönder
              </button>
          
              <button className={user.enabled ? 'btn-outline-ct' : 'btn-primary-ct'}
                onClick={handleStatusToggle}
                style={{ display: 'flex', alignItems: 'center', gap: '.4rem' }}>
                {user.enabled ? <><FiToggleLeft size={14} /> Devre Dışı Bırak</> : <><FiToggleRight size={14} /> Aktifleştir</>}
              </button>
            
              <button className="btn-danger-ct" onClick={handleDelete}
                style={{ display: 'flex', alignItems: 'center', gap: '.4rem', marginLeft: 'auto' }}>
                <FiTrash2 size={14} /> Kullanıcıyı Sil
              </button>
            </div>
          )}
        </div>
      )}

  
      {activeTab === 'comments' && (
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          {commentsLoading ? <AppSpinner /> : !comments || comments.content.length === 0 ? (
            <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem 0' }}>Henüz yorum yapılmamış.</p>
          ) : (
            <>
              <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginBottom: '1rem' }}>
                Toplam {comments.totalElements} yorum
              </p>
              <div style={{ overflowX: 'auto' }}>
                <table className="ct-table">
                  <thead>
                    <tr>
                      <th>Film</th>
                      <th>Yorum</th>
                      <th>Tür</th>
                      <th>Tarih</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {comments.content.map(c => (
                      <tr key={c.id}>
                        <td style={{ fontWeight: 600, fontSize: '.85rem', maxWidth: 160, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{c.videoTitle}</td>
                        <td style={{ maxWidth: 300, fontSize: '.85rem', color: 'var(--ct-text-muted)' }}>
                          <span style={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>{c.comment}</span>
                        </td>
                        <td>
                          <AppBadge variant={c.reply ? 'gray' : 'blue'}>{c.reply ? 'Yanıt' : 'Yorum'}</AppBadge>
                        </td>
                        <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)', whiteSpace: 'nowrap' }}>{formatDate(c.createdAt)}</td>
                        <td>
                          <button className="btn-ghost-ct" onClick={() => handleDeleteComment(c.id)}
                            title="Yorumu Sil" style={{ color: 'var(--ct-danger)' }}>
                            <FiTrash2 size={14} />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <AppPagination page={commentsPage} totalPages={comments.totalPages}
                onChange={(p) => setCommentsPage(p)} />
            </>
          )}
        </div>
      )}

     
      {activeTab === 'history' && (
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          {historyLoading ? <AppSpinner /> : !history || history.content.length === 0 ? (
            <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem 0' }}>İzleme geçmişi bulunamadı.</p>
          ) : (
            <>
              <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginBottom: '1rem' }}>
                Toplam {history.totalElements} film izlendi
              </p>
              <div style={{ display: 'grid', gap: '.75rem' }}>
                {history.content.map((h, i) => (
                  <div key={i} style={{ display: 'flex', alignItems: 'center', gap: '1rem', padding: '.75rem', background: 'var(--ct-bg-elevated)', borderRadius: '8px' }}>
                    {h.posterUrl
                      ? <img src={h.posterUrl} alt={h.videoTitle} style={{ width: 40, height: 60, objectFit: 'cover', borderRadius: '4px', flexShrink: 0 }} />
                      : <div style={{ width: 40, height: 60, background: 'var(--ct-border)', borderRadius: '4px', flexShrink: 0 }} />
                    }
                    <div style={{ flex: 1, minWidth: 0 }}>
                      <p style={{ fontWeight: 600, fontSize: '.9rem', marginBottom: '.2rem', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{h.videoTitle}</p>
                      <p style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>{formatDate(h.watchedAt)}</p>
                    </div>
                  </div>
                ))}
              </div>
              <AppPagination page={historyPage} totalPages={history.totalPages}
                onChange={(p) => setHistoryPage(p)} />
            </>
          )}
        </div>
      )}
    </div>
  )
}
