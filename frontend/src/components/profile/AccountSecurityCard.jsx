import { useEffect, useState } from 'react'
import { useDispatch } from 'react-redux'
import { useNavigate } from 'react-router-dom'
import { FiLogOut, FiMonitor, FiTrash2 } from 'react-icons/fi'
import { deleteMyAccount, getLoginHistory, revokeSessions } from '../../api/meApi'
import { logout, tokenRefreshed } from '../../features/auth/authSlice'
import { formatDateTime } from '../../utils/restrictions'
import { toast, toastError } from '../../utils/toast'
import AppModal from '../common/AppModal'
import ConfirmDialog from '../common/ConfirmDialog'

/** Son girişler, diğer cihazlardaki oturumları kapatma ve hesabı kalıcı olarak silme. */
export default function AccountSecurityCard({ canDelete }) {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const [logins, setLogins] = useState(null)
  const [open, setOpen] = useState(false)
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [deleting, setDeleting] = useState(false)
  const [revoking, setRevoking] = useState(null) // 'others' | 'all' | null: onay penceresi

  useEffect(() => { getLoginHistory().then(r => setLogins(r.data)).catch(() => setLogins([])) }, [])

  const handleRevoke = async () => {
    const keepCurrent = revoking === 'others'
    setRevoking(null)
    try {
      const { data } = await revokeSessions(keepCurrent)
      if (keepCurrent) {
        dispatch(tokenRefreshed(data.token))
        toast('Diğer cihazlardaki oturumların kapatıldı.')
      } else {
        dispatch(logout())
        navigate('/login', { replace: true })
      }
    } catch (err) { toastError(err, 'Oturumlar kapatılamadı.') }
  }

  const close = () => { setOpen(false); setPassword(''); setError('') }

  const handleDelete = async (e) => {
    e.preventDefault()
    setDeleting(true)
    setError('')
    try {
      await deleteMyAccount(password)
      dispatch(logout())
      navigate('/', { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || 'Hesap silinemedi.')
      setDeleting(false)
    }
  }

  return (
    <>
      {logins && (
        <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '.5rem' }}>Son Girişler</h3>
          <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginBottom: '1rem' }}>
            Tanımadığın bir giriş görürsen diğer cihazlardan çık ve şifreni hemen değiştir.
          </p>
          <div style={{ display: 'flex', gap: '.6rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
            <button className="btn-outline-ct" onClick={() => setRevoking('others')}><FiLogOut size={14} /> Diğer Cihazlardan Çık</button>
            <button className="btn-ghost-ct" onClick={() => setRevoking('all')}>Tüm Cihazlardan Çık</button>
          </div>
          {logins.map(l => (
            <div key={l.id} style={{ display: 'flex', gap: '.75rem', alignItems: 'center', padding: '.6rem 0', borderTop: '1px solid var(--ct-border)', fontSize: '.88rem' }}>
              <FiMonitor size={16} style={{ color: 'var(--ct-text-muted)', flexShrink: 0 }} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 600 }}>{l.device}</div>
                <div style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>{[l.location, l.ipAddress].filter(Boolean).join(' · ')}</div>
              </div>
              <span style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem', flexShrink: 0 }}>{formatDateTime(l.createdAt)}</span>
            </div>
          ))}
        </div>
      )}

      {canDelete && (
        <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem', display: 'flex', gap: '1rem', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap' }}>
          <div>
            <h3 className="ct-section-title" style={{ marginBottom: '.25rem' }}>Hesabımı Sil</h3>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem' }}>Hesabın ve tüm verilerin kalıcı olarak silinir.</p>
          </div>
          <button className="btn-danger-ct" onClick={() => setOpen(true)}><FiTrash2 size={14} /> Hesabımı Sil</button>
        </div>
      )}

      <ConfirmDialog
        open={!!revoking} onCancel={() => setRevoking(null)} onConfirm={handleRevoke} danger confirmLabel="Oturumları Kapat"
        title={revoking === 'all' ? 'Tüm Cihazlardan Çık' : 'Diğer Cihazlardan Çık'}
        message={revoking === 'all'
          ? 'Bu cihaz dahil her yerde oturumun kapanacak. Yeniden giriş yapman gerekecek.'
          : 'Bu cihaz dışında açık olan bütün oturumların hemen kapanacak.'}
      />

      <AppModal open={open} onClose={close} title="Hesabımı Sil">
        <form onSubmit={handleDelete}>
          <p style={{ color: 'var(--ct-text-muted)', lineHeight: 1.6, marginBottom: '1rem', fontSize: '.92rem' }}>
            Yorumların, mesajların, puanların, izleme geçmişin, unvanların ve destek taleplerin silinir.
            Bu işlem <strong style={{ color: 'var(--ct-text)' }}>geri alınamaz</strong>.
          </p>
          <label className="ct-label" htmlFor="delete-password">Onaylamak için şifreni yaz</label>
          <input id="delete-password" type="password" className="ct-input" autoComplete="current-password" autoFocus
            value={password} onChange={e => setPassword(e.target.value)} />
          {error && <div className="ct-alert ct-alert-error" style={{ marginTop: '.75rem', fontSize: '.88rem' }}>{error}</div>}
          <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1.25rem' }}>
            <button type="button" className="btn-ghost-ct" onClick={close}>Vazgeç</button>
            <button type="submit" className="btn-danger-ct" disabled={!password || deleting}>
              {deleting ? 'Siliniyor…' : 'Kalıcı Olarak Sil'}
            </button>
          </div>
        </form>
      </AppModal>
    </>
  )
}
