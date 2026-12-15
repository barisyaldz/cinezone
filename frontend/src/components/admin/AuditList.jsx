import { Link } from 'react-router-dom'
import AppBadge from '../common/AppBadge'
import { formatDateTime } from '../../utils/restrictions'

const GROUP_COLORS = {
  USER: 'blue', SANCTION: 'red', COMMENT: 'purple', REPORT: 'yellow', SUPPORT: 'blue',
  VIDEO: 'green', GAME: 'purple', SESSION: 'gray', OTHER: 'gray',
}
const TARGET_LINKS = { USER: (id) => `/admin/users/${id}`, VIDEO: (id) => `/movies/${id}`, TICKET: (id) => `/admin/support/${id}` }
const ROLES = { SUPERADMIN: 'Site Yöneticisi', ADMIN: 'Admin' }

/** İşlem geçmişi satırları: kim, ne zaman, ne yaptı, ne değişti. */
export default function AuditList({ entries }) {
  return entries.map(e => {
    // Silinen kayda bağlantı verilmez: sayfası artık yok.
    const href = e.targetId && !e.action.endsWith('_DELETE') ? TARGET_LINKS[e.targetType]?.(e.targetId) : null
    return (
      <div key={e.id} style={{ padding: '.9rem 0', borderTop: '1px solid var(--ct-border)' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem', flexWrap: 'wrap' }}>
          <AppBadge variant={GROUP_COLORS[e.group]}>{e.groupLabel}</AppBadge>
          <strong style={{ fontSize: '.92rem' }}>{e.actionLabel}</strong>
          {e.targetLabel && (href
            ? <Link to={href} style={{ fontSize: '.9rem', color: 'var(--ct-secondary)', overflowWrap: 'anywhere' }}>{e.targetLabel}</Link>
            : <span style={{ fontSize: '.9rem', color: 'var(--ct-text-muted)', overflowWrap: 'anywhere' }}>{e.targetLabel}</span>)}
          <span style={{ marginLeft: 'auto', fontSize: '.8rem', color: 'var(--ct-text-muted)', whiteSpace: 'nowrap' }}>{formatDateTime(e.createdAt)}</span>
        </div>
        {e.details.length > 0 && (
          <ul style={{ listStyle: 'none', margin: '.45rem 0 0', padding: '.5rem .75rem', background: 'var(--ct-bg-elevated)', borderRadius: 8, fontSize: '.84rem', lineHeight: 1.6 }}>
            {e.details.map((d, i) => <li key={i} style={{ overflowWrap: 'anywhere' }}>{d}</li>)}
          </ul>
        )}
        <div style={{ marginTop: '.4rem', fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>
          {e.actorId ? <Link to={`/admin/users/${e.actorId}`} style={{ color: 'inherit', fontWeight: 600 }}>{e.actorName}</Link> : e.actorName}
          {[ROLES[e.actorRole], e.actorEmail, e.ipAddress].filter(Boolean).map(x => ` · ${x}`).join('')}
        </div>
      </div>
    )
  })
}
