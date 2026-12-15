import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { FiHelpCircle, FiX, FiSend, FiCheckCircle, FiList } from 'react-icons/fi'
import {
  createTicket, getSupportCategories, getMyTicketUnreadCount, apiErrorMessage,
  getGuestSupportCategories, createGuestTicket,
} from '../../api/supportApi'
import { useAuth } from '../../hooks/useAuth'

const EMPTY = { category: '', subject: '', message: '', email: '', password: '' }

/** Oturum açmamış kullanıcıya düğmenin göründüğü sayfalar. */
const GUEST_PATHS = ['/login', '/forgot-password']

/** Başka bir bileşenden düğmeyi açmak için: openSupport('BAN_APPEAL') */
export const openSupport = (category = '') =>
  window.dispatchEvent(new CustomEvent('open-support', { detail: { category } }))

/**
 * Sağ alttaki destek düğmesi. Talep türü seçilerek yeni talep açılır; talep o kategoriye
 * bakan ekip unvanını taşıyanlara yönlendirilir.
 *
 * Giriş sayfasında oturum yoktur: banlı ya da IP'si yasaklı kullanıcı da e-posta + şifresiyle
 * talep (örn. ban itirazı) açabilir; yanıt e-postasına da gider.
 */
export default function SupportWidget() {
  const { isAuthenticated } = useAuth()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const guest = !isAuthenticated
  const [open, setOpen] = useState(false)
  const [categories, setCategories] = useState([])
  const [form, setForm] = useState(EMPTY)
  const [loading, setLoading] = useState(false)
  const [created, setCreated] = useState(null)
  const [error, setError] = useState('')
  const [unread, setUnread] = useState(0)

  useEffect(() => {
    if (!isAuthenticated) return
    const load = () => getMyTicketUnreadCount().then(r => setUnread(r.data.count)).catch(() => {})
    load()
    const t = setInterval(load, 60000)
    return () => clearInterval(t)
  }, [isAuthenticated])

  // Film oynatıcının üstünü kapatmasın; adminler talepleri kendi panelinden yönetir.
  // Mesajlaşmada Gönder düğmesinin üstüne biniyordu.
  const hiddenPage = ['/watch/', '/admin', '/messages'].some(p => pathname.startsWith(p))
  const visible = !hiddenPage && (isAuthenticated || GUEST_PATHS.includes(pathname))

  // Giriş/çıkışta kategoriler başka uçtan gelir; listeyi yeniden yükle.
  useEffect(() => { setCategories([]) }, [guest])

  const handleOpen = (category = '') => {
    setOpen(true); setCreated(null); setError(''); setForm({ ...EMPTY, category })
    if (categories.length === 0) {
      (guest ? getGuestSupportCategories() : getSupportCategories()).then(r => setCategories(r.data)).catch(() => {})
    }
  }

  useEffect(() => {
    if (!visible) return
    const onOpen = (e) => handleOpen(e.detail?.category || '')
    window.addEventListener('open-support', onOpen)
    return () => window.removeEventListener('open-support', onOpen)
  })

  if (!visible) return null

  const set = (k, v) => { setForm(f => ({ ...f, [k]: v })); setError('') }

  const handleClose = () => { if (!loading) setOpen(false) }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (loading) return
    if (!form.category) return setError('Lütfen bir destek türü seçin.')
    if (form.subject.trim().length < 5) return setError('Konu en az 5 karakter olmalıdır.')
    if (form.message.trim().length < 10) return setError('Mesajınız en az 10 karakter olmalıdır.')
    if (guest && (!form.email.trim() || !form.password)) return setError('Hesabınızın e-posta adresini ve şifresini girin.')
    setLoading(true); setError('')
    try {
      if (guest) {
        const { data } = await createGuestTicket({
          email: form.email.trim(), password: form.password, category: form.category,
          subject: form.subject.trim(), message: form.message.trim(),
        })
        setCreated({ id: data.id, guest: true })
      } else {
        const { data } = await createTicket(form.category, form.subject.trim(), form.message.trim())
        setCreated(data.ticket)
      }
      setForm(EMPTY)
    } catch (err) {
      setError(apiErrorMessage(err, 'Talep oluşturulamadı. Lütfen tekrar deneyin.'))
    } finally {
      setLoading(false)
    }
  }

  const goTo = (path) => { setOpen(false); navigate(path) }
  const selected = categories.find(c => c.code === form.category)

  return (
    <>
      <button
        onClick={() => handleOpen()}
        title="Destek"
        style={{
          position: 'fixed', bottom: '1.5rem', right: '1.5rem', zIndex: 1200,
          width: 52, height: 52, borderRadius: '50%',
          background: 'var(--ct-primary)', color: '#fff', border: 'none', cursor: 'pointer',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          boxShadow: '0 4px 16px rgba(0,0,0,.35)', transition: 'transform .15s',
        }}
        onMouseEnter={e => { e.currentTarget.style.transform = 'scale(1.08)' }}
        onMouseLeave={e => { e.currentTarget.style.transform = 'scale(1)' }}
      >
        <FiHelpCircle size={22} />
        {unread > 0 && (
          <span style={{ position: 'absolute', top: -2, right: -2, background: 'var(--ct-danger)', color: '#fff', borderRadius: 10, minWidth: 18, height: 18, fontSize: '.68rem', fontWeight: 800, display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '0 .3rem' }}>
            {unread}
          </span>
        )}
      </button>

      {open && (
        <div
          onClick={handleClose}
          style={{
            position: 'fixed', inset: 0, zIndex: 1300, background: 'rgba(0,0,0,.6)',
            display: 'flex', alignItems: 'flex-end', justifyContent: 'flex-end', padding: '1.5rem',
          }}
        >
          <div
            onClick={e => e.stopPropagation()}
            style={{
              background: 'var(--ct-bg-card)', border: '1px solid var(--ct-border)',
              borderRadius: 'var(--ct-radius)', boxShadow: '0 8px 32px rgba(0,0,0,.4)',
              width: '100%', maxWidth: 420, padding: '1.25rem', maxHeight: 'calc(100vh - 3rem)', overflowY: 'auto',
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '1rem', gap: '.5rem' }}>
              <div>
                <h3 style={{ fontWeight: 700, fontSize: '1rem', margin: 0 }}>Destek Talebi</h3>
                <p style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)', margin: '.2rem 0 0' }}>
                  Talebiniz konusuyla ilgilenen ekibe iletilir.
                </p>
              </div>
              <div style={{ display: 'flex', gap: '.25rem' }}>
                {!guest && (
                  <button className="btn-ghost-ct" style={{ fontSize: '.78rem', padding: '.3rem .5rem' }} onClick={() => goTo('/support')} title="Taleplerim">
                    <FiList size={14} /> Taleplerim{unread > 0 ? ` (${unread})` : ''}
                  </button>
                )}
                <button onClick={handleClose} className="btn-ghost-ct" style={{ padding: '.3rem .5rem' }}>
                  <FiX size={18} />
                </button>
              </div>
            </div>

            {created ? (
              <div style={{ textAlign: 'center', padding: '1.25rem .5rem' }}>
                <FiCheckCircle size={40} style={{ color: 'var(--ct-success)', marginBottom: '.75rem' }} />
                <p style={{ fontWeight: 600, marginBottom: '.4rem' }}>Talebiniz oluşturuldu (#{created.id})</p>
                <p style={{ fontSize: '.85rem', color: 'var(--ct-text-muted)', marginBottom: '1.25rem' }}>
                  {created.guest
                    ? 'Ekibimizin yanıtı hesabınızın e-posta adresine gönderilecek. Hesabınıza girebildiğinizde yazışmayı "Taleplerim" sayfasında da görebilirsiniz.'
                    : 'Ekibimiz yanıt verdiğinde bildirim alacaksınız. Yazışmayı "Taleplerim" sayfasından takip edebilirsiniz.'}
                </p>
                <div style={{ display: 'flex', gap: '.5rem' }}>
                  <button className="btn-ghost-ct" onClick={handleClose} style={{ flex: 1 }}>Kapat</button>
                  {!created.guest && (
                    <button className="btn-primary-ct" onClick={() => goTo(`/support/${created.id}`)} style={{ flex: 1 }}>Talebi Görüntüle</button>
                  )}
                </div>
              </div>
            ) : (
              <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '.75rem' }}>
                {guest && (
                  <>
                    <p style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)', margin: 0 }}>
                      Giriş yapamıyorsanız (örn. hesabınız yasaklandıysa) hesabınızın e-posta ve şifresiyle talep açabilirsiniz.
                      Şifrenizi unuttuysanız "Şifremi unuttum" bağlantısını kullanın.
                    </p>
                    <div>
                      <label className="ct-label">Hesabınızın e-postası</label>
                      <input className="ct-input" type="email" autoComplete="username" value={form.email}
                        onChange={e => set('email', e.target.value)} disabled={loading} />
                    </div>
                    <div>
                      <label className="ct-label">Şifre</label>
                      <input className="ct-input" type="password" autoComplete="current-password" value={form.password}
                        onChange={e => set('password', e.target.value)} disabled={loading} />
                    </div>
                  </>
                )}
                <div>
                  <label className="ct-label">Destek türü</label>
                  <select className="ct-input" value={form.category} onChange={e => set('category', e.target.value)} disabled={loading}>
                    <option value="">Seçin…</option>
                    {categories.map(c => <option key={c.code} value={c.code}>{c.label}</option>)}
                  </select>
                  {selected && <p style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)', marginTop: '.3rem' }}>{selected.description}</p>}
                </div>
                <div>
                  <label className="ct-label">Konu</label>
                  <input className="ct-input" value={form.subject} onChange={e => set('subject', e.target.value)} maxLength={120} placeholder="Kısaca özetleyin" disabled={loading} />
                </div>
                <div>
                  <label className="ct-label">Mesaj</label>
                  <textarea
                    className="ct-input"
                    placeholder="Sorununuzu ayrıntılı yazın…"
                    value={form.message}
                    onChange={e => set('message', e.target.value)}
                    rows={5} maxLength={2000} disabled={loading}
                    style={{ width: '100%', resize: 'vertical', minHeight: 110, maxHeight: 260, boxSizing: 'border-box' }}
                  />
                  <div style={{ fontSize: '.75rem', color: form.message.length > 1800 ? 'var(--ct-danger)' : 'var(--ct-text-dim)', textAlign: 'right' }}>
                    {form.message.length}/2000
                  </div>
                </div>
                {error && <div className="ct-alert ct-alert-error" style={{ fontSize: '.82rem' }}>{error}</div>}
                <button type="submit" className="btn-primary-ct" disabled={loading} style={{ width: '100%' }}>
                  {loading ? 'Gönderiliyor…' : <><FiSend size={14} /> Talep Oluştur</>}
                </button>
              </form>
            )}
          </div>
        </div>
      )}
    </>
  )
}
