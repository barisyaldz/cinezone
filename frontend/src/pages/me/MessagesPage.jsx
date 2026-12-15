import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { Link, useParams, useNavigate } from 'react-router-dom'
import {
  fetchConversations, fetchMessages, fetchOlderMessages, sendMessage, retryFailed, discarded,
  deleteMessageThunk, blockUserThunk, unblockUserThunk, setActiveUser, setDraft, clearError,
} from '../../features/messages/messagesSlice'
import UserAvatar from '../../components/common/UserAvatar'
import AppSpinner from '../../components/common/AppSpinner'
import AppModal from '../../components/common/AppModal'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import {
  FiSend, FiTrash2, FiSlash, FiArrowLeft, FiArrowDown, FiMessageSquare, FiShield, FiFlag, FiLock, FiClock, FiAlertCircle,
} from 'react-icons/fi'
import { BsCheck, BsCheckAll } from 'react-icons/bs'
import { formatClock, formatDayLabel, formatListTime } from '../../utils/formatters'
import { getUserProfile } from '../../api/usersApi'
import { isBlocked as fetchIsBlocked, sendTyping } from '../../api/messagesApi'
import { submitReport } from '../../api/reportsApi'
import { getMyRestrictions } from '../../api/meApi'
import { messageBlock, restrictionText } from '../../utils/restrictions'

const EMPTY = []
/** Bu süre yeni "yazıyor" bilgisi gelmezse yazı kaybolur; gönderim bundan daha sık yapılır. */
const TYPING_VISIBLE_MS = 5000
const TYPING_SEND_MS = 2500
const NEAR_BOTTOM_PX = 120

function linkify(text) {
  // split, yakalama grubundaki bağlantıları tek sıralara koyar.
  return text.split(/(https?:\/\/[^\s]+)/g).map((part, i) => (i % 2 === 1
    ? <a key={i} href={part} target="_blank" rel="noopener noreferrer" style={{ color: 'inherit', textDecoration: 'underline', wordBreak: 'break-all' }}>{part}</a>
    : part))
}

function Ticks({ read, size = 16 }) {
  return read
    ? <BsCheckAll size={size} title="Okundu" aria-label="Okundu" style={{ color: '#38bdf8', flexShrink: 0 }} />
    : <BsCheck size={size} title="Gönderildi" aria-label="Gönderildi" style={{ flexShrink: 0 }} />
}

function MessageBubble({ msg, onDelete, onReport, onRetry, onDiscard }) {
  const own = msg.isOwn
  return (
    <div className={`msg-row${own ? ' own' : ''}`} tabIndex={-1}>
      <div className="msg-bubble">
        <span>{linkify(msg.content)}</span>
        <span className="msg-meta">
          {formatClock(msg.createdAt)}
          {msg.status === 'sending' && <FiClock size={11} title="Gönderiliyor" aria-label="Gönderiliyor" />}
          {msg.status === 'failed' && <FiAlertCircle size={12} />}
          {own && !msg.status && <Ticks read={msg.isRead} />}
        </span>
      </div>
      {msg.status === 'failed' && (
        <div className="msg-failed">
          {msg.error}{' '}
          <button type="button" onClick={onRetry}>Tekrar dene</button>{' · '}
          <button type="button" onClick={() => onDiscard(msg.id)}>Sil</button>
        </div>
      )}
      {!msg.status && (
        <div className="msg-actions">
          {/* Yalnızca alınan mesaj bildirilebilir (sunucu da alıcıyı kontrol eder). */}
          {!own && <button type="button" title="Mesajı bildir" onClick={() => onReport(msg)}><FiFlag size={13} /></button>}
          <button type="button" title="Benden sil" onClick={() => onDelete(msg)}><FiTrash2 size={13} /></button>
        </div>
      )}
    </div>
  )
}

function ConversationItem({ conv, isActive, typing, draft, onClick }) {
  const unread = conv.unreadCount > 0
  const showDraft = !!draft && !isActive
  let line = conv.lastMessage
  if (conv.blocked) line = <span style={{ color: 'var(--ct-danger)' }}>Engellendi</span>
  else if (typing) line = <span style={{ color: 'var(--ct-success)' }}>yazıyor…</span>
  else if (showDraft) line = <><span style={{ color: 'var(--ct-danger)' }}>Taslak:</span> {draft}</>
  return (
    <button type="button" className={`conv-item${isActive ? ' active' : ''}`} onClick={onClick}>
      <UserAvatar avatarUrl={conv.avatarUrl} displayName={conv.displayName} size={44} />
      <div style={{ flex: 1, minWidth: 0 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', gap: '.5rem', marginBottom: '.15rem' }}>
          <span className="conv-name" style={{ fontWeight: unread ? 700 : 500 }}>
            {conv.displayName}
            {conv.admin && <FiShield size={12} style={{ color: 'var(--ct-warning)', marginLeft: '.3rem' }} />}
          </span>
          <span style={{ fontSize: '.72rem', color: unread ? 'var(--ct-success)' : 'var(--ct-text-dim)', flexShrink: 0 }}>
            {formatListTime(conv.lastMessageAt)}
          </span>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '.3rem', fontSize: '.82rem', color: unread ? 'var(--ct-text)' : 'var(--ct-text-muted)' }}>
          {conv.lastMessageOwn && !typing && !conv.blocked && !showDraft && <Ticks read={conv.lastMessageRead} size={15} />}
          <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{line}</span>
          {unread && <span className="conv-unread">{conv.unreadCount > 99 ? '99+' : conv.unreadCount}</span>}
        </div>
      </div>
    </button>
  )
}

export default function MessagesPage() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { userId: paramUserId } = useParams()
  const partnerId = Number(paramUserId) > 0 ? Number(paramUserId) : null
  const { conversations, conversationsLoaded, threads, outbox, drafts, typing, error } = useSelector(s => s.messages)
  const thread = partnerId ? threads[partnerId] : null
  const messages = thread?.messages || EMPTY
  const input = (partnerId && drafts[partnerId]) || ''

  const [search, setSearch] = useState('')
  const [partner, setPartner] = useState(null)     // sohbet listesinde olmayan kişi için profil bilgisi
  const [showBlockConfirm, setShowBlockConfirm] = useState(false)
  const [restrictions, setRestrictions] = useState([])
  const [deleting, setDeleting] = useState(null)
  const [reporting, setReporting] = useState(null)
  const [reportText, setReportText] = useState('')
  const [reportBusy, setReportBusy] = useState(false)
  const [note, setNote] = useState(null)
  const [newBelow, setNewBelow] = useState(false)  // yukarı kaydırılmışken yeni mesaj geldi
  const [now, setNow] = useState(Date.now())

  const listRef = useRef(null)
  const inputRef = useRef(null)
  const nearBottom = useRef(true)
  const scrollState = useRef({ partnerId: null, firstId: null, lastKey: null, height: 0 })
  const lastTypingSent = useRef(0)

  // Gönderilmeyi bekleyenler sohbetin sonunda görünür.
  const items = useMemo(() => [
    ...messages,
    ...outbox.filter(m => m.userId === partnerId).map(m => ({ ...m, isOwn: true })),
  ], [messages, outbox, partnerId])

  useEffect(() => {
    dispatch(fetchConversations())
    getMyRestrictions().then(r => setRestrictions(r.data || [])).catch(() => setRestrictions([]))
    return () => { dispatch(setActiveUser(null)) }
  }, [dispatch])

  useEffect(() => {
    dispatch(setActiveUser(partnerId))
    dispatch(clearError())
    setPartner(null)
    setNewBelow(false)
    if (!partnerId) return undefined
    let current = true
    dispatch(fetchMessages(partnerId))
    Promise.all([getUserProfile(partnerId), fetchIsBlocked(partnerId)])
      .then(([p, b]) => {
        if (current) setPartner({ displayName: p.data.displayName, avatarUrl: p.data.avatarUrl, blocked: b.data.blocked })
      })
      .catch(e => { if (current && e.response?.status === 404) setPartner({ missing: true }) })
    if (window.matchMedia('(min-width: 641px)').matches) inputRef.current?.focus()
    return () => { current = false }
  }, [partnerId, dispatch])

  // Kaydırma: sohbet açılınca en alta; eski mesaj eklenince görünen yer sabit kalır; yeni mesajda
  // kullanıcı alttaysa (ya da kendisi yazdıysa) alta iner, yukarıdaysa yalnız haber verilir.
  useLayoutEffect(() => {
    const el = listRef.current
    if (!el) return
    const prev = scrollState.current
    const firstId = messages[0]?.id ?? null
    const last = items[items.length - 1]
    const lastKey = last?.id ?? null
    if (prev.partnerId !== partnerId || prev.lastKey === null) {
      el.scrollTop = el.scrollHeight
      nearBottom.current = true
    } else if (firstId !== prev.firstId && lastKey === prev.lastKey) {
      el.scrollTop += el.scrollHeight - prev.height
    } else if (lastKey !== prev.lastKey) {
      if (nearBottom.current || last?.isOwn) el.scrollTop = el.scrollHeight
      else setNewBelow(true)
    } else if (nearBottom.current) {
      el.scrollTop = el.scrollHeight
    }
    scrollState.current = { partnerId, firstId, lastKey, height: el.scrollHeight }
  }, [items, messages, partnerId])

  // "Yazıyor…" kendiliğinden sönsün.
  const typingAt = Object.values(typing).reduce((a, b) => Math.max(a, b), 0)
  useEffect(() => {
    setNow(Date.now())
    if (!typingAt) return undefined
    const t = setTimeout(() => setNow(Date.now()), TYPING_VISIBLE_MS + 50)
    return () => clearTimeout(t)
  }, [typingAt])
  const isTyping = (userId) => !!typing[userId] && Math.max(now, typingAt) - typing[userId] < TYPING_VISIBLE_MS

  // Yazı alanı içeriğe göre büyür.
  useLayoutEffect(() => {
    const el = inputRef.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${Math.min(el.scrollHeight + 2, 120)}px`
  }, [input, partnerId])

  const handleScroll = () => {
    const el = listRef.current
    nearBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < NEAR_BOTTOM_PX
    if (nearBottom.current) setNewBelow(false)
    if (el.scrollTop < 150 && thread?.hasMore) dispatch(fetchOlderMessages(partnerId))
  }

  const scrollToBottom = () => {
    listRef.current?.scrollTo({ top: listRef.current.scrollHeight, behavior: 'smooth' })
    setNewBelow(false)
  }

  const conv = conversations.find(c => c.userId === partnerId)
  const partnerName = conv?.displayName || partner?.displayName || ''
  const blocked = conv ? conv.blocked : !!partner?.blocked
  const muted = messageBlock(restrictions)

  const changeInput = (text) => {
    dispatch(setDraft({ userId: partnerId, text }))
    if (text.trim() && Date.now() - lastTypingSent.current > TYPING_SEND_MS) {
      lastTypingSent.current = Date.now()
      sendTyping(partnerId).catch(() => {})
    }
  }

  const handleSend = (e) => {
    e.preventDefault()
    const text = input.trim()
    if (!text || !partnerId) return
    dispatch(setDraft({ userId: partnerId, text: '' }))
    lastTypingSent.current = 0
    const isNew = !conv
    dispatch(sendMessage(partnerId, text)).then(() => { if (isNew) dispatch(fetchConversations()) })
    inputRef.current?.focus()
  }

  const showNote = (text, isError) => {
    setNote({ text, isError })
    setTimeout(() => setNote(null), 5000)
  }

  const sendReport = async () => {
    setReportBusy(true)
    try {
      await submitReport({ type: 'MESSAGE', targetId: reporting.id, message: reportText.trim() })
      showNote('Mesaj bildirildi. Yöneticiler inceleyecek.', false)
      setReporting(null)
    } catch (e) {
      showNote(e.response?.data?.message || 'Bildirim gönderilemedi', true)
    }
    setReportBusy(false)
  }

  const setBlocked = async (value) => {
    setShowBlockConfirm(false)
    const res = await dispatch((value ? blockUserThunk : unblockUserThunk)(partnerId))
    if (res.meta.requestStatus === 'fulfilled') setPartner(p => (p ? { ...p, blocked: value } : p))
  }

  const needle = search.toLocaleLowerCase('tr')
  const filtered = conversations.filter(c => (c.displayName || '').toLocaleLowerCase('tr').includes(needle))
  const admins = filtered.filter(c => c.admin)
  const groups = [
    { title: 'Site Yöneticileri', list: admins },
    { title: 'Mesajlar', list: filtered.filter(c => !c.admin) },
  ].filter(g => g.list.length)

  return (
    <div className={`messages-page${partnerId ? ' has-thread' : ''}`}>
      <aside className="messages-list">
        <div style={{ padding: '1rem', borderBottom: '1px solid var(--ct-border)' }}>
          <h2 style={{ fontWeight: 800, fontSize: '1.1rem', marginBottom: '.75rem' }}>Mesajlar</h2>
          <input className="ct-input" placeholder="Konuşma ara…" value={search}
            onChange={e => setSearch(e.target.value)} style={{ fontSize: '.88rem', height: 36 }} />
        </div>
        <div style={{ flex: 1, overflowY: 'auto' }}>
          {!conversationsLoaded ? (
            <div style={{ padding: '2rem', textAlign: 'center' }}><AppSpinner /></div>
          ) : filtered.length === 0 ? (
            <div style={{ padding: '2rem', textAlign: 'center', color: 'var(--ct-text-muted)' }}>
              <FiMessageSquare size={32} style={{ marginBottom: '.75rem', opacity: .4 }} />
              <p style={{ fontSize: '.88rem' }}>
                {search ? 'Eşleşen konuşma yok.' : 'Henüz mesaj yok. Bir kullanıcının profilinden mesaj gönderebilirsin.'}
              </p>
            </div>
          ) : groups.map(g => (
            <div key={g.title}>
              {admins.length > 0 && <div className="conv-group">{g.title}</div>}
              {g.list.map(c => (
                <ConversationItem key={c.userId} conv={c} isActive={c.userId === partnerId}
                  typing={isTyping(c.userId)} draft={drafts[c.userId]?.trim()}
                  onClick={() => navigate(`/messages/${c.userId}`)} />
              ))}
            </div>
          ))}
        </div>
      </aside>

      <section className="messages-thread">
        {!partnerId || partner?.missing ? (
          <div className="messages-empty">
            <FiMessageSquare size={48} style={{ opacity: .25 }} />
            <p style={{ fontSize: '.95rem' }}>{partner?.missing ? 'Kullanıcı bulunamadı.' : 'Bir konuşma seçin'}</p>
            {partner?.missing && <button className="btn-outline-ct" onClick={() => navigate('/messages')}>Konuşmalara dön</button>}
          </div>
        ) : (
          <>
            <header className="messages-header">
              <button className="btn-ghost-ct messages-back" onClick={() => navigate('/messages')} aria-label="Konuşmalara dön">
                <FiArrowLeft size={18} />
              </button>
              <Link to={`/users/${partnerId}`} style={{ display: 'flex', alignItems: 'center', gap: '.75rem', flex: 1, minWidth: 0, color: 'inherit', textDecoration: 'none' }}>
                <UserAvatar avatarUrl={conv?.avatarUrl || partner?.avatarUrl} displayName={partnerName} size={38} />
                <div style={{ minWidth: 0 }}>
                  <div style={{ fontWeight: 700, fontSize: '.95rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {partnerName}
                    {conv?.admin && <FiShield size={13} style={{ color: 'var(--ct-warning)', marginLeft: '.35rem' }} />}
                  </div>
                  {isTyping(partnerId) && !blocked && <div style={{ fontSize: '.78rem', color: 'var(--ct-success)' }}>yazıyor…</div>}
                </div>
              </Link>
              <button className={blocked ? 'btn-outline-ct' : 'btn-ghost-ct'}
                onClick={() => (blocked ? setBlocked(false) : setShowBlockConfirm(true))}
                style={{ fontSize: '.82rem', padding: '.35rem .7rem', flexShrink: 0, color: blocked ? 'var(--ct-success)' : 'var(--ct-text-muted)' }}>
                <FiSlash size={14} /> {blocked ? 'Engeli Kaldır' : 'Engelle'}
              </button>
            </header>

            <div style={{ flex: 1, position: 'relative', minHeight: 0 }}>
              <div ref={listRef} className="messages-scroll" onScroll={handleScroll}>
                {thread?.loadingOlder && <div style={{ textAlign: 'center', fontSize: '.8rem', color: 'var(--ct-text-muted)', padding: '.5rem' }}>Eski mesajlar yükleniyor…</div>}
                {!thread?.loaded && items.length === 0 ? (
                  <div className="messages-empty"><AppSpinner /></div>
                ) : thread?.error && items.length === 0 ? (
                  <div className="messages-empty">
                    <p>{thread.error}</p>
                    <button className="btn-outline-ct" onClick={() => dispatch(fetchMessages(partnerId))}>Tekrar dene</button>
                  </div>
                ) : items.length === 0 ? (
                  <div className="messages-empty" style={{ fontSize: '.9rem' }}>Henüz mesaj yok. İlk mesajı siz gönderin!</div>
                ) : items.map((m, i) => {
                  const day = formatDayLabel(m.createdAt)
                  const showDay = i === 0 || formatDayLabel(items[i - 1].createdAt) !== day
                  return (
                    <div key={m.id}>
                      {showDay && <div className="msg-day"><span>{day}</span></div>}
                      <MessageBubble msg={m} onDelete={setDeleting}
                        onReport={msg => { setReporting(msg); setReportText('') }}
                        onRetry={() => dispatch(retryFailed(partnerId))}
                        onDiscard={id => dispatch(discarded(id))} />
                    </div>
                  )
                })}
              </div>
              {newBelow && (
                <button type="button" className="btn-primary-ct messages-new" onClick={scrollToBottom}>
                  <FiArrowDown size={14} /> Yeni mesaj
                </button>
              )}
            </div>

            {(error || note) && (
              <div className={`ct-alert ${error || note.isError ? 'ct-alert-error' : 'ct-alert-success'}`} style={{ margin: '.5rem 1rem' }}>
                {error || note.text}
              </div>
            )}

            <footer className="messages-footer">
              {muted ? (
                <div style={{ textAlign: 'center', color: 'var(--ct-danger)', fontSize: '.88rem', padding: '.5rem' }}>
                  <FiLock size={13} /> {restrictionText(muted, 'mesaj gönderemezsin')}
                </div>
              ) : blocked ? (
                <div style={{ textAlign: 'center', color: 'var(--ct-text-muted)', fontSize: '.88rem', padding: '.5rem' }}>
                  Bu kullanıcıyı engellediniz. Mesaj göndermek için engeli kaldırın.
                </div>
              ) : (
                <form onSubmit={handleSend} style={{ display: 'flex', gap: '.5rem', alignItems: 'flex-end' }}>
                  <textarea ref={inputRef} className="ct-input" placeholder="Mesaj yaz…" aria-label="Mesaj yaz" value={input}
                    onChange={e => changeInput(e.target.value)}
                    onKeyDown={e => { if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) handleSend(e) }}
                    rows={1} maxLength={2000}
                    style={{ fontFamily: 'inherit', resize: 'none', minHeight: 40, maxHeight: 120, flex: 1, padding: '.5rem .85rem', lineHeight: 1.5 }} />
                  <button type="submit" className="btn-primary-ct" aria-label="Gönder" disabled={!input.trim()}
                    style={{ padding: '.55rem .9rem', height: 40, flexShrink: 0 }}>
                    <FiSend size={16} />
                  </button>
                </form>
              )}
            </footer>
          </>
        )}
      </section>

      <ConfirmDialog open={!!deleting} title="Mesajı Sil" danger confirmLabel="Benden Sil"
        message="Bu mesaj yalnızca senin ekranından silinir. Karşı taraf görmeye devam eder."
        onCancel={() => setDeleting(null)}
        onConfirm={() => {
          dispatch(deleteMessageThunk({ userId: partnerId, messageId: deleting.id })).then(() => dispatch(fetchConversations()))
          setDeleting(null)
        }} />

      <AppModal open={!!reporting} onClose={() => setReporting(null)} title="Mesajı Bildir">
        {reporting && (
          <>
            <div style={{ background: 'var(--ct-bg-elevated)', border: '1px solid var(--ct-border)', borderRadius: 10, padding: '.6rem .8rem', fontSize: '.88rem', marginBottom: '1rem', maxHeight: 120, overflow: 'auto', overflowWrap: 'anywhere' }}>
              {reporting.content}
            </div>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', marginBottom: '.5rem' }}>
              Mesaj ve açıklamanız yöneticilere iletilir. Sorunu açıklayın:
            </p>
            <textarea className="ct-input" rows={3} maxLength={1000} value={reportText} autoFocus
              onChange={e => setReportText(e.target.value)} placeholder="En az 10 karakter (örn. hakaret içeriyor)"
              style={{ width: '100%', resize: 'vertical' }} />
            <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1rem' }}>
              <button className="btn-ghost-ct" onClick={() => setReporting(null)}>İptal</button>
              <button className="btn-danger-ct" onClick={sendReport} disabled={reportBusy || reportText.trim().length < 10}>
                <FiFlag size={14} /> {reportBusy ? 'Gönderiliyor…' : 'Bildir'}
              </button>
            </div>
          </>
        )}
      </AppModal>

      <ConfirmDialog open={showBlockConfirm} title="Kullanıcıyı Engelle" danger confirmLabel="Engelle"
        message={`${partnerName} adlı kullanıcıyı engellemek istediğinize emin misiniz? Engel sürerken birbirinize mesaj gönderemezsiniz.`}
        onCancel={() => setShowBlockConfirm(false)} onConfirm={() => setBlocked(true)} />
    </div>
  )
}
