import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams, Link } from 'react-router-dom'
import { FiLifeBuoy, FiUsers, FiUser } from 'react-icons/fi'
import AppSpinner from '../../components/common/AppSpinner'
import AppBadge from '../../components/common/AppBadge'
import AppPagination from '../../components/common/AppPagination'
import TicketThread, { STATUS_VARIANT } from '../../components/support/TicketThread'
import { useAuth } from '../../hooks/useAuth'
import {
  getStaffTickets, getStaffTicket, replyStaffTicket, closeStaffTicket, getMyStaffCategories,
  getSupportCategories, apiErrorMessage,
} from '../../api/supportApi'
import StaffRolesTab from '../../components/admin/StaffRolesTab'

const STATUS_OPTIONS = [
  { value: '', label: 'Tüm durumlar' },
  { value: 'OPEN', label: 'Yanıt Bekliyor' },
  { value: 'ANSWERED', label: 'Yanıtlandı' },
  { value: 'CLOSED', label: 'Kapatıldı' },
]

const formatDate = (iso) => iso ? new Date(iso).toLocaleString('tr-TR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : ''

export default function AdminSupportPage() {
  const { user } = useAuth()
  const isSuper = user?.role === 'SUPERADMIN'
  const [tab, setTab] = useState('tickets')

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.25rem', flexWrap: 'wrap', gap: '.75rem' }}>
        <h1 style={{ fontSize: '1.4rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.5rem' }}>
          <FiLifeBuoy /> Destek Talepleri
        </h1>
        {isSuper && (
          <div style={{ display: 'flex', gap: '.5rem' }}>
            <button className={tab === 'tickets' ? 'btn-primary-ct' : 'btn-ghost-ct'} onClick={() => setTab('tickets')}>
              <FiLifeBuoy size={14} /> Talepler
            </button>
            <button className={tab === 'team' ? 'btn-primary-ct' : 'btn-ghost-ct'} onClick={() => setTab('team')}>
              <FiUsers size={14} /> Ekip Unvanları
            </button>
          </div>
        )}
      </div>
      {tab === 'team' && isSuper ? <StaffRolesTab /> : <TicketsTab isSuper={isSuper} />}
    </div>
  )
}

function TicketsTab({ isSuper }) {
  const { ticketId } = useParams()
  const navigate = useNavigate()
  const [categories, setCategories] = useState([])
  const [myCategories, setMyCategories] = useState(null)
  const [filters, setFilters] = useState({ status: 'OPEN', category: '' })
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [detail, setDetail] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    getSupportCategories().then(r => setCategories(r.data)).catch(() => {})
    getMyStaffCategories().then(r => setMyCategories(r.data)).catch(() => setMyCategories([]))
  }, [])

  const loadList = useCallback(() =>
    getStaffTickets({ ...filters, page }).then(r => setData(r.data)).catch(() => setData({ content: [], totalPages: 0 })),
  [filters, page])

  useEffect(() => { loadList() }, [loadList])

  useEffect(() => {
    setDetail(null); setError('')
    if (!ticketId) return
    getStaffTicket(ticketId).then(r => setDetail(r.data)).catch(err => setError(apiErrorMessage(err, 'Talep yüklenemedi.')))
  }, [ticketId])

  const reply = async (text) => {
    try { setDetail((await replyStaffTicket(ticketId, text)).data); loadList() }
    catch (err) { throw new Error(apiErrorMessage(err)) }
  }
  const close = async () => {
    try { setDetail((await closeStaffTicket(ticketId)).data); loadList() }
    catch (err) { setError(apiErrorMessage(err)) }
  }

  const visibleCategories = isSuper ? categories : categories.filter(c => myCategories?.includes(c.code))
  const labelOf = (code) => categories.find(c => c.code === code)?.label || code

  if (!data || myCategories === null) return <AppSpinner text="Talepler yükleniyor…" />

  return (
    <>
      {!isSuper && (
        <div className="ct-alert ct-alert-info" style={{ marginBottom: '1rem', fontSize: '.86rem' }}>
          {myCategories.length === 0
            ? 'Henüz bir ekip unvanınız yok. Site yöneticisi size bir unvan (örn. Moderasyon Ekibi) verdiğinde ilgili talepler burada görünecek.'
            : <>Unvanlarınızın baktığı kategoriler: <strong>{myCategories.map(labelOf).join(', ')}</strong></>}
        </div>
      )}

      <div style={{ display: 'flex', gap: '.75rem', marginBottom: '1rem', flexWrap: 'wrap' }}>
        <select className="ct-input" style={{ width: 'auto' }} value={filters.status}
          onChange={e => { setFilters(f => ({ ...f, status: e.target.value })); setPage(0) }}>
          {STATUS_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
        </select>
        <select className="ct-input" style={{ width: 'auto' }} value={filters.category}
          onChange={e => { setFilters(f => ({ ...f, category: e.target.value })); setPage(0) }}>
          <option value="">Tüm kategoriler</option>
          {visibleCategories.map(c => <option key={c.code} value={c.code}>{c.label}</option>)}
        </select>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(260px, 360px) 1fr', gap: '1.25rem', alignItems: 'start' }} className="support-grid">
        <div className="ct-card" style={{ padding: '.5rem' }}>
          {data.content.length === 0 ? (
            <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '1.5rem .5rem', fontSize: '.9rem' }}>Bu filtrede talep yok.</p>
          ) : data.content.map(t => (
            <button
              key={t.id}
              onClick={() => navigate(`/admin/support/${t.id}`)}
              style={{
                width: '100%', textAlign: 'left', cursor: 'pointer',
                background: String(t.id) === ticketId ? 'var(--ct-primary-light)' : 'transparent',
                border: 'none', borderRadius: 8, padding: '.7rem .75rem', color: 'var(--ct-text)',
                display: 'flex', flexDirection: 'column', gap: '.3rem',
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', gap: '.5rem', alignItems: 'center' }}>
                <span style={{ fontWeight: 700, fontSize: '.88rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{t.subject}</span>
                <AppBadge variant={STATUS_VARIANT[t.status]}>{t.statusLabel}</AppBadge>
              </div>
              <span style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)' }}>
                #{t.id} · {t.categoryLabel} · {t.userDisplayName}
              </span>
              <span style={{ fontSize: '.72rem', color: 'var(--ct-text-dim)' }}>
                {formatDate(t.lastMessageAt)}{t.assignedStaffName ? ` · Sorumlu: ${t.assignedStaffName}` : ''}
              </span>
            </button>
          ))}
          {data.totalPages > 1 && (
            <div style={{ padding: '.5rem' }}>
              <AppPagination page={page} totalPages={data.totalPages} onChange={setPage} />
            </div>
          )}
        </div>

        <div className="ct-card" style={{ padding: '1.25rem', minWidth: 0 }}>
          {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}
          {detail
            ? (
              <>
                <Link to={`/admin/users/${detail.ticket.userId}`} style={{ display: 'inline-flex', alignItems: 'center', gap: '.35rem', fontSize: '.85rem', fontWeight: 600, color: 'var(--ct-secondary)', marginBottom: '.75rem' }}>
                  <FiUser size={13} /> {detail.ticket.userDisplayName || detail.ticket.userEmail}
                </Link>
                <TicketThread detail={detail} staffView onReply={reply} onClose={close} />
              </>
            )
            : !error && <p style={{ color: 'var(--ct-text-muted)' }}>Yanıtlamak için soldan bir talep seçin.</p>}
        </div>
      </div>
    </>
  )
}
