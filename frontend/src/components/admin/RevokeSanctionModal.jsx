import { useEffect, useState } from 'react'
import * as adminApi from '../../api/adminApi'
import AppModal from '../common/AppModal'

const BAN_TYPES = ['BAN', 'IP_BAN']

/**
 * Yaptırımı kaldır + isteğe bağlı kullanıcıya mesaj. Mesaj bildirime eklenir; ban kaldırılıyorsa
 * "Hesabınız aktif edildi" e-postasında ayrı bölüm olarak da gider.
 * sanction: SanctionDto (null ise pencere kapalı).
 */
export default function RevokeSanctionModal({ sanction, displayName, onClose, onDone }) {
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => { setMessage(''); setError('') }, [sanction?.id])

  if (!sanction) return null
  const isBan = BAN_TYPES.includes(sanction.type)

  const submit = async () => {
    setBusy(true); setError('')
    try {
      await adminApi.revokeSanction(sanction.id, message.trim() || null)
      onDone?.(isBan
        ? `${sanction.typeLabel} kaldırıldı, kullanıcıya "Hesabınız aktif edildi" e-postası gönderildi.`
        : `${sanction.typeLabel} kaldırıldı.`)
      onClose()
    } catch (e) {
      setError(e.response?.data?.message || 'Kaldırılamadı')
    }
    setBusy(false)
  }

  return (
    <AppModal open onClose={() => !busy && onClose()} title={`${sanction.typeLabel} kaldırılsın mı?`}>
      <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', marginBottom: '1rem' }}>
        {sanction.type === 'IP_BAN'
          ? `${displayName || 'Kullanıcı'} hesabının yasağı ve ${(sanction.ips || []).join(', ')} adreslerindeki IP yasağı kalkacak.`
          : `${displayName || 'Kullanıcı'} hesabındaki ${sanction.typeLabel.toLowerCase()} kalkacak.`}
        {' '}Kayıt geçmişte kalır.
      </p>
      <label style={{ fontSize: '.85rem', fontWeight: 600, display: 'block', marginBottom: '.35rem' }}>
        Kullanıcıya mesaj (isteğe bağlı{isBan ? ', e-postada da gider' : ''})
      </label>
      <textarea className="ct-input" rows={3} maxLength={1000} value={message} onChange={e => setMessage(e.target.value)}
        placeholder="Örn. İtirazın incelendi ve kabul edildi. Lütfen topluluk kurallarına dikkat et."
        style={{ width: '100%', resize: 'vertical' }} autoFocus />
      {error && <div className="ct-alert ct-alert-error" style={{ marginTop: '.75rem', fontSize: '.85rem' }}>{error}</div>}
      <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1rem' }}>
        <button className="btn-ghost-ct" onClick={onClose} disabled={busy}>İptal</button>
        <button className="btn-primary-ct" onClick={submit} disabled={busy}>
          {busy ? 'Kaldırılıyor…' : isBan ? 'Banı Kaldır ve Hesabı Aktif Et' : 'Kaldır'}
        </button>
      </div>
    </AppModal>
  )
}
