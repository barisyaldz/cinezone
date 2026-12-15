import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import * as notificationsApi from '../../api/notificationsApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppPagination from '../../components/common/AppPagination'
import { formatTimeAgo } from '../../utils/formatters'
import { FiBell, FiCheck, FiCheckCircle, FiExternalLink } from 'react-icons/fi'

const TYPE_ICONS = {
  REPORT_NEW:      '🚨',
  REPORT_RESOLVED: '✅',
  ADMIN_MESSAGE:   '📩',
  NEW_MESSAGE:     '💬',
  SUPPORT:         '🛟',
  SUPPORT_REPLY:   '🛟',
  TAG_ASSIGNED:    '🏅',
  NEW_QUEST:       '🎯',
  COMMENT_SPOILER: '🙈',
  MODERATION_WARNING: '⚠️',
  MODERATION_RESTRICTION: '⛔',
  MODERATION_LIFTED: '✅',
}

export default function NotificationsPage() {
  const navigate = useNavigate()
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState(0)

  const load = async () => {
    setLoading(true)
    try { setData((await notificationsApi.getNotifications(page)).data) } catch {}
    setLoading(false)
  }

  useEffect(() => { load() }, [page])

  const handleRead = async (id) => {
    await notificationsApi.markRead(id)
    load()
  }

  const handleClick = async (n) => {
    if (!n.read) await notificationsApi.markRead(n.id).catch(() => {})
    if (n.link) navigate(n.link)
  }

  const handleReadAll = async () => {
    await notificationsApi.markAllRead()
    load()
  }

  return (
    <div style={{ maxWidth: 700, margin: '0 auto', padding: '2rem 1rem' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem' }}>
        <h1 style={{ fontSize: '1.4rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.5rem' }}>
          <FiBell /> Bildirimler
        </h1>
        {data?.content?.some(n => !n.read) && (
          <button className="btn-ghost-ct" onClick={handleReadAll} style={{ fontSize: '.85rem' }}>
            <FiCheckCircle size={14} /> Tümünü Okundu İşaretle
          </button>
        )}
      </div>

      {loading ? <AppSpinner /> : !data?.content?.length ? (
        <div className="ct-card" style={{ padding: '3rem', textAlign: 'center' }}>
          <FiBell size={36} style={{ color: 'var(--ct-text-muted)', marginBottom: '1rem' }} />
          <p style={{ color: 'var(--ct-text-muted)' }}>Henüz bildirim yok.</p>
        </div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '.75rem' }}>
          {data.content.map(n => (
            <div key={n.id} className="ct-card"
              onClick={() => n.link && handleClick(n)}
              style={{
                padding: '1rem 1.25rem',
                borderLeft: n.read ? '3px solid var(--ct-border)' : '3px solid var(--ct-secondary)',
                opacity: n.read ? .78 : 1,
                cursor: n.link ? 'pointer' : 'default',
                transition: 'background .15s',
              }}
              onMouseEnter={e => { if (n.link) e.currentTarget.style.background = 'var(--ct-bg-elevated)' }}
              onMouseLeave={e => { e.currentTarget.style.background = '' }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '1rem' }}>
                <div style={{ flex: 1 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem', marginBottom: '.3rem' }}>
                    <span>{TYPE_ICONS[n.type] || '🔔'}</span>
                    <span style={{ fontWeight: 700, fontSize: '.95rem' }}>{n.title}</span>
                    {!n.read && <span style={{ background: 'var(--ct-secondary)', borderRadius: '50%', width: 8, height: 8, display: 'inline-block' }} />}
                    {n.link && <FiExternalLink size={12} style={{ color: 'var(--ct-text-dim)' }} />}
                  </div>
                  <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', lineHeight: 1.6, whiteSpace: 'pre-line' }}>{n.message}</p>
                  <p style={{ color: 'var(--ct-text-dim)', fontSize: '.78rem', marginTop: '.4rem' }}>{formatTimeAgo(n.createdAt)}</p>
                </div>
                {!n.read && (
                  <button className="btn-ghost-ct" onClick={e => { e.stopPropagation(); handleRead(n.id) }} title="Okundu işaretle" style={{ flexShrink: 0 }}>
                    <FiCheck size={14} />
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
      <div style={{ marginTop: '1.5rem' }}>
        <AppPagination page={page} totalPages={data?.totalPages} onChange={setPage} />
      </div>
    </div>
  )
}
