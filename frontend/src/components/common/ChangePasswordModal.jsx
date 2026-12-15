import { useState } from 'react'
import { useDispatch } from 'react-redux'
import { FiLock, FiEye, FiEyeOff } from 'react-icons/fi'
import AppModal from './AppModal'
import { changePassword } from '../../api/meApi'
import { tokenRefreshed } from '../../features/auth/authSlice'

const EMPTY = { oldPassword: '', newPassword: '', confirm: '' }

/** Giriş yapmış kullanıcının şifre değiştirme penceresi. */
export default function ChangePasswordModal({ open, onClose, onChanged }) {
  const dispatch = useDispatch()
  const [form, setForm] = useState(EMPTY)
  const [showPw, setShowPw] = useState(false)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }))

  const close = () => {
    setForm(EMPTY); setError(''); setShowPw(false)
    onClose()
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (form.newPassword.length < 6 || form.newPassword.length > 64) {
      setError('Yeni şifre 6-64 karakter arasında olmalıdır.')
      return
    }
    if (form.newPassword !== form.confirm) {
      setError('Yeni şifreler birbiriyle eşleşmiyor.')
      return
    }
    setSubmitting(true)
    try {
      const res = await changePassword(form.oldPassword, form.newPassword)
      dispatch(tokenRefreshed(res.data.token))
      setForm(EMPTY)
      onChanged?.()
      onClose()
    } catch (err) {
      const d = err.response?.data
      const fieldMsg = d?.details && Object.values(d.details).find(v => typeof v === 'string')
      setError(fieldMsg || d?.message || 'Şifre değiştirilemedi. Lütfen tekrar deneyin.')
    } finally {
      setSubmitting(false)
    }
  }

  const type = showPw ? 'text' : 'password'

  return (
    <AppModal open={open} onClose={close} title="Şifre Değiştir" maxWidth={440}>
      <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
        {error && <div className="ct-alert ct-alert-error" style={{ fontSize: '.88rem' }}>{error}</div>}
        <div>
          <label className="ct-label"><FiLock size={13} /> Mevcut Şifre</label>
          <input className="ct-input" type={type} value={form.oldPassword} onChange={e => set('oldPassword', e.target.value)} required autoFocus autoComplete="current-password" />
        </div>
        <div>
          <label className="ct-label"><FiLock size={13} /> Yeni Şifre</label>
          <input className="ct-input" type={type} value={form.newPassword} onChange={e => set('newPassword', e.target.value)} required minLength={6} maxLength={64} autoComplete="new-password" />
          <p style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.35rem' }}>
            Daha önce kullandığınız bir şifreyi tekrar kullanamazsınız. Diğer cihazlardaki oturumlarınız kapatılır.
          </p>
        </div>
        <div>
          <label className="ct-label"><FiLock size={13} /> Yeni Şifre (Tekrar)</label>
          <input className="ct-input" type={type} value={form.confirm} onChange={e => set('confirm', e.target.value)} required autoComplete="new-password" />
        </div>
        <button type="button" className="btn-ghost-ct" onClick={() => setShowPw(v => !v)} style={{ alignSelf: 'flex-start', fontSize: '.82rem' }}>
          {showPw ? <><FiEyeOff /> Şifreleri gizle</> : <><FiEye /> Şifreleri göster</>}
        </button>
        <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
          <button type="button" className="btn-ghost-ct" onClick={close}>İptal</button>
          <button type="submit" className="btn-primary-ct" disabled={submitting}>
            {submitting ? 'Kaydediliyor…' : 'Şifreyi Değiştir'}
          </button>
        </div>
      </form>
    </AppModal>
  )
}
