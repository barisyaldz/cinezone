import { useEffect, useState, useCallback } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { FiLifeBuoy, FiPlus } from 'react-icons/fi'
import AppSpinner from '../../components/common/AppSpinner'
import { openSupport } from '../../components/common/SupportWidget'
import AppBadge from '../../components/common/AppBadge'
import TicketThread, { STATUS_VARIANT } from '../../components/support/TicketThread'
import { getMyTickets, getMyTicket, replyMyTicket, closeMyTicket, apiErrorMessage } from '../../api/supportApi'

const formatDate = (iso) => iso ? new Date(iso).toLocaleDateString('tr-TR', { day: 'numeric', month: 'short', year: 'numeric' }) : ''

/** Kullanıcının destek talepleri: solda liste, sağda seçili talebin yazışması. */
export default function SupportPage() {
  const { ticketId } = useParams()
  const navigate = useNavigate()
  const [tickets, setTickets] = useState(null)
  const [detail, setDetail] = useState(null)
  const [error, setError] = useState('')

  const loadList = useCallback(() => getMyTickets().then(r => setTickets(r.data)).catch(() => setTickets([])), [])

  useEffect(() => { loadList() }, [loadList])

  useEffect(() => {
    setDetail(null); setError('')
    if (!ticketId) return
    getMyTicket(ticketId)
      .then(r => { setDetail(r.data); loadList() })
      .catch(err => setError(apiErrorMessage(err, 'Talep yüklenemedi.')))
  }, [ticketId, loadList])

  const reply = async (text) => {
    try {
      setDetail((await replyMyTicket(ticketId, text)).data)
      loadList()
    } catch (err) {
      throw new Error(apiErrorMessage(err))
    }
  }

  const close = async () => {
    try {
      setDetail((await closeMyTicket(ticketId)).data)
      loadList()
    } catch (err) {
      setError(apiErrorMessage(err))
    }
  }

  if (!tickets) return <AppSpinner text="Talepler yükleniyor…" />

  return (
    <div style={{ maxWidth: 1100, margin: '0 auto', padding: '2rem 1rem' }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '.75rem', marginBottom: '1.25rem' }}>
        <h1 style={{ fontSize: '1.4rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.5rem', margin: 0 }}>
          <FiLifeBuoy /> Destek Taleplerim
        </h1>
        <button className="btn-primary-ct" onClick={() => openSupport()}><FiPlus /> Yeni Talep</button>
      </div>

      {tickets.length === 0 ? (
        <div className="ct-card" style={{ padding: '2rem', textAlign: 'center', color: 'var(--ct-text-muted)' }}>
          Henüz bir destek talebiniz yok. Yukarıdaki düğmeden yeni talep oluşturabilirsiniz.
        </div>
      ) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'minmax(240px, 320px) 1fr', gap: '1.25rem', alignItems: 'start' }} className="support-grid">
          <div className="ct-card" style={{ padding: '.5rem' }}>
            {tickets.map(t => (
              <button
                key={t.id}
                onClick={() => navigate(`/support/${t.id}`)}
                style={{
                  width: '100%', textAlign: 'left', cursor: 'pointer',
                  background: String(t.id) === ticketId ? 'var(--ct-primary-light)' : 'transparent',
                  border: 'none', borderRadius: 8, padding: '.7rem .75rem', color: 'var(--ct-text)',
                  display: 'flex', flexDirection: 'column', gap: '.3rem',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', gap: '.5rem', alignItems: 'center' }}>
                  <span style={{ fontWeight: 700, fontSize: '.88rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {t.userUnread && <span style={{ color: 'var(--ct-danger)' }}>● </span>}{t.subject}
                  </span>
                  <AppBadge variant={STATUS_VARIANT[t.status]}>{t.statusLabel}</AppBadge>
                </div>
                <span style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)' }}>
                  #{t.id} · {t.categoryLabel} · {formatDate(t.lastMessageAt)}
                </span>
              </button>
            ))}
          </div>

          <div className="ct-card" style={{ padding: '1.25rem', minWidth: 0 }}>
            {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}
            {detail
              ? <TicketThread detail={detail} onReply={reply} onClose={close} />
              : !error && <p style={{ color: 'var(--ct-text-muted)' }}>Yazışmayı görmek için soldan bir talep seçin.</p>}
          </div>
        </div>
      )}
    </div>
  )
}
