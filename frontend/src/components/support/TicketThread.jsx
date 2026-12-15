import { useEffect, useRef, useState } from 'react'
import { FiSend, FiXCircle } from 'react-icons/fi'
import UserAvatar from '../common/UserAvatar'
import AppBadge from '../common/AppBadge'

export const STATUS_VARIANT = { OPEN: 'yellow', ANSWERED: 'green', CLOSED: 'gray' }

const formatDateTime = (iso) => iso
  ? new Date(iso).toLocaleString('tr-TR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })
  : ''

/**
 * Bir destek talebinin yazışması. Hem kullanıcı hem ekip ekranında kullanılır;
 * hangi API'nin çağrılacağı onReply / onClose ile dışarıdan verilir.
 */
export default function TicketThread({ detail, staffView = false, onReply, onClose }) {
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')
  const bottomRef = useRef(null)
  const t = detail.ticket

  useEffect(() => { bottomRef.current?.scrollIntoView({ block: 'end' }) }, [detail.messages.length])

  const submit = async (e) => {
    e.preventDefault()
    if (text.trim().length < 2 || sending) return
    setSending(true); setError('')
    try {
      await onReply(text.trim())
      setText('')
    } catch (err) {
      setError(err?.message || 'Mesaj gönderilemedi.')
    } finally {
      setSending(false)
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem', minWidth: 0 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', gap: '1rem', flexWrap: 'wrap', alignItems: 'flex-start' }}>
        <div style={{ minWidth: 0 }}>
          <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginBottom: '.2rem' }}>
            #{t.id} · {t.categoryLabel}
            {staffView && <> · {t.userDisplayName} ({t.userEmail})</>}
          </div>
          <h3 style={{ fontWeight: 800, fontSize: '1.05rem' }}>{t.subject}</h3>
          {t.assignedStaffName && (
            <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.2rem' }}>
              Sorumlu: {t.assignedStaffName}
            </div>
          )}
        </div>
        <div style={{ display: 'flex', gap: '.5rem', alignItems: 'center' }}>
          <AppBadge variant={STATUS_VARIANT[t.status]}>{t.statusLabel}</AppBadge>
          {t.status !== 'CLOSED' && onClose && (
            <button className="btn-ghost-ct" style={{ fontSize: '.8rem' }} onClick={onClose}>
              <FiXCircle size={14} /> Talebi Kapat
            </button>
          )}
        </div>
      </div>

      <div style={{ display: 'flex', flexDirection: 'column', gap: '.75rem', maxHeight: 460, overflowY: 'auto', paddingRight: '.25rem' }}>
        {detail.messages.map(m => (
          <div key={m.id} style={{ display: 'flex', gap: '.6rem', flexDirection: m.own ? 'row-reverse' : 'row', alignItems: 'flex-start' }}>
            <UserAvatar displayName={m.senderName} avatarUrl={m.senderAvatarUrl} size={30} />
            <div style={{
              maxWidth: '78%', minWidth: 0,
              background: m.fromStaff ? 'var(--ct-primary-light)' : 'var(--ct-bg-elevated)',
              border: '1px solid var(--ct-border)',
              borderRadius: 12, padding: '.6rem .8rem',
            }}>
              <div style={{ fontSize: '.74rem', color: 'var(--ct-text-muted)', marginBottom: '.25rem' }}>
                <strong style={{ color: m.fromStaff ? 'var(--ct-secondary)' : 'var(--ct-text)' }}>{m.senderName}</strong>
                {' · '}{formatDateTime(m.createdAt)}
              </div>
              <div style={{ whiteSpace: 'pre-wrap', fontSize: '.9rem' }}>{m.content}</div>
            </div>
          </div>
        ))}
        <div ref={bottomRef} />
      </div>

      {detail.canReply ? (
        <form onSubmit={submit} style={{ display: 'flex', flexDirection: 'column', gap: '.5rem' }}>
          {error && <div className="ct-alert ct-alert-error" style={{ fontSize: '.85rem' }}>{error}</div>}
          <textarea
            className="ct-input"
            rows={3}
            maxLength={2000}
            value={text}
            onChange={e => setText(e.target.value)}
            placeholder={staffView ? 'Kullanıcıya yanıtınızı yazın…' : 'Mesajınızı yazın…'}
            style={{ resize: 'vertical', minHeight: 80 }}
          />
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <span style={{ fontSize: '.75rem', color: 'var(--ct-text-dim)' }}>{text.length}/2000</span>
            <button type="submit" className="btn-primary-ct" disabled={sending || text.trim().length < 2}>
              <FiSend size={14} /> {sending ? 'Gönderiliyor…' : 'Gönder'}
            </button>
          </div>
        </form>
      ) : (
        <div className="ct-alert ct-alert-info" style={{ fontSize: '.85rem' }}>
          Bu talep kapatıldı. {staffView ? '' : 'Sorununuz devam ediyorsa yeni bir talep oluşturabilirsiniz.'}
        </div>
      )}
    </div>
  )
}
