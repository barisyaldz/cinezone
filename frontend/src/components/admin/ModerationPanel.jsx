import { useEffect, useState } from 'react'
import { FiShield, FiAlertTriangle, FiClock, FiMessageSquare, FiMail, FiSlash, FiX, FiGlobe } from 'react-icons/fi'
import * as adminApi from '../../api/adminApi'
import AppModal from '../common/AppModal'
import AppBadge from '../common/AppBadge'
import { formatDateTime } from '../../utils/restrictions'
import RevokeSanctionModal from './RevokeSanctionModal'

/**
 * Yalnızca adminlere görünen yönetim kartı: uyarı, timeout, yorum/mesaj yasağı, ban, IP banı ve geçmiş.
 * Uç adminlere kapalı olduğu için normal kullanıcıda veri gelmez ve kart hiç çizilmez;
 * kim neye yaptırım uygulayabilir kuralı da sunucuda (canModerate).
 */
const ACTIONS = [
  { type: 'WARNING', label: 'Uyarı Gönder', icon: FiAlertTriangle, cls: 'btn-outline-ct', hint: 'Kullanıcıya bildirim olarak gider; kısıtlama getirmez.' },
  { type: 'TIMEOUT', label: 'Timeout', icon: FiClock, cls: 'btn-outline-ct', hint: 'Yorum yazamaz ve mesaj gönderemez; siteyi kullanmaya devam eder.' },
  { type: 'COMMENT_BAN', label: 'Yorum Yasağı', icon: FiMessageSquare, cls: 'btn-outline-ct', hint: 'Yorum ve yanıt yazamaz, yorumunu düzenleyemez.' },
  { type: 'MESSAGE_BAN', label: 'Mesaj Yasağı', icon: FiMail, cls: 'btn-outline-ct', hint: 'Özel mesaj gönderemez.' },
  { type: 'BAN', label: 'Hesabı Banla', icon: FiSlash, cls: 'btn-danger-ct', hint: 'Hesaba giriş yapamaz; açık oturumu da hemen kapanır. Kayıt silinmez.' },
  { type: 'IP_BAN', label: 'IP Banla', icon: FiGlobe, cls: 'btn-danger-ct', hint: 'Hesap süresiz yasaklanır ve giriş yaptığı tüm IP adresleri de yasaklanır: bu adreslerden yeni hesap açılamaz, admin olmayan hiçbir hesapla giriş yapılamaz.' },
]
const BAN_TYPES = ['BAN', 'IP_BAN']

const DURATIONS = [
  { value: '15', label: '15 dakika' },
  { value: '60', label: '1 saat' },
  { value: '360', label: '6 saat' },
  { value: '1440', label: '1 gün' },
  { value: '4320', label: '3 gün' },
  { value: '10080', label: '7 gün' },
  { value: '43200', label: '30 gün' },
  { value: 'custom', label: 'Özel süre…' },
  { value: 'permanent', label: 'Süresiz' },
]
/** Sunucudaki sınır (ModerationService.MAX_DURATION_DAYS): 1.000.000 gün. Daha uzunu "Süresiz". */
const MAX_DAYS = 1000000
const MAX_MINUTES = MAX_DAYS * 24 * 60

export default function ModerationPanel({ userId, onChange }) {
  const [data, setData] = useState(null)
  const [dialog, setDialog] = useState(null)        // seçilen ACTIONS öğesi
  const [reason, setReason] = useState('')
  const [userMessage, setUserMessage] = useState('')
  const [duration, setDuration] = useState('60')
  const [custom, setCustom] = useState({ days: '0', hours: '2', minutes: '0' })
  const [revoking, setRevoking] = useState(null)    // kaldırılacak SanctionDto
  const [busy, setBusy] = useState(false)
  const [msg, setMsg] = useState(null)

  const load = () => adminApi.getUserSanctions(userId).then(r => setData(r.data)).catch(() => setData(null))
  useEffect(() => { setData(null); load() }, [userId])

  if (!data) return null

  const flash = (text, error = false) => {
    setMsg({ text, error })
    setTimeout(() => setMsg(null), 5000)
  }

  const open = (action) => {
    setDialog(action)
    setReason('')
    setUserMessage('')
    setDuration(action.type === 'BAN' ? 'permanent' : '60')
  }

  const minutes = () => {
    if (duration === 'permanent') return null
    if (duration === 'custom') return customMinutes
    return Number(duration)
  }

  const isWarning = dialog?.type === 'WARNING'
  const isIpBan = dialog?.type === 'IP_BAN'
  const isBan = BAN_TYPES.includes(dialog?.type)
  const part = (v) => Math.max(0, Math.floor(Number(v) || 0))
  const customMinutes = part(custom.days) * 1440 + part(custom.hours) * 60 + part(custom.minutes)
  const customError = duration !== 'custom' ? null
    : customMinutes < 1 ? 'Süre en az 1 dakika olmalı.'
    : customMinutes > MAX_MINUTES ? 'Süre en fazla 1.000.000 gün olabilir; daha uzunu için "Süresiz" seçin.'
    : null
  const customInvalid = !!customError
  const canSubmit = !busy && (isWarning ? reason.trim().length >= 5 : !customInvalid)

  const submit = async () => {
    setBusy(true)
    try {
      await adminApi.applySanction(userId, dialog.type, reason.trim() || null, isWarning || isIpBan ? null : minutes(),
        isBan ? userMessage.trim() || null : null)
      flash(isBan
        ? `${dialog.label} uygulandı, kullanıcıya e-posta gönderildi.`
        : `${dialog.label} uygulandı, kullanıcıya bildirim gönderildi.`)
      setDialog(null)
      load()
      onChange?.()
    } catch (e) {
      flash(e.response?.data?.message || 'İşlem başarısız', true)
    }
    setBusy(false)
  }

  const revoked = (text) => {
    flash(text)
    load()
    onChange?.()
  }

  const active = data.sanctions.filter(s => s.active)

  return (
    <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem', border: '1px solid rgba(245,158,11,.35)' }}>
      <h3 className="ct-section-title" style={{ marginBottom: '.35rem', display: 'flex', alignItems: 'center', gap: '.5rem' }}>
        <FiShield style={{ color: 'var(--ct-warning)' }} /> Yönetim
      </h3>
      <p style={{ color: 'var(--ct-text-dim)', fontSize: '.8rem', marginBottom: '1rem' }}>Bu bölümü yalnızca adminler görür.</p>

      {msg && <div className={`ct-alert ${msg.error ? 'ct-alert-error' : 'ct-alert-success'}`} style={{ marginBottom: '1rem' }}>{msg.text}</div>}

      {active.length > 0 && (
        <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
          {active.map(s => (
            <AppBadge key={s.id} variant={BAN_TYPES.includes(s.type) ? 'red' : 'yellow'}>
              {s.typeLabel} · {s.expiresAt ? `${formatDateTime(s.expiresAt)}'e kadar` : 'süresiz'}
            </AppBadge>
          ))}
        </div>
      )}

      {data.canModerate ? (
        <div style={{ display: 'flex', gap: '.5rem', flexWrap: 'wrap' }}>
          {ACTIONS.map(a => (
            <button key={a.type} className={a.cls} onClick={() => open(a)} title={a.hint}
              style={{ fontSize: '.85rem', padding: '.45rem .85rem', display: 'inline-flex', alignItems: 'center', gap: '.35rem' }}>
              <a.icon size={14} /> {a.label}
            </button>
          ))}
        </div>
      ) : (
        <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>
          {data.role === 'SUPERADMIN' ? 'Site yöneticisine yaptırım uygulanamaz.'
            : data.role === 'ADMIN' ? 'Bir admine yalnızca site yöneticisi yaptırım uygulayabilir.'
            : 'Bu kullanıcıya yaptırım uygulayamazsınız.'}
        </p>
      )}

      {data.sanctions.length > 0 && (
        <div style={{ marginTop: '1.25rem' }}>
          <div style={{ fontSize: '.8rem', fontWeight: 700, color: 'var(--ct-text-dim)', textTransform: 'uppercase', letterSpacing: '.05em', marginBottom: '.5rem' }}>
            Geçmiş
          </div>
          {data.sanctions.map(s => (
            <div key={s.id} style={{ display: 'flex', justifyContent: 'space-between', gap: '1rem', padding: '.6rem 0', borderTop: '1px solid var(--ct-border)', fontSize: '.85rem' }}>
              <div style={{ minWidth: 0 }}>
                <div style={{ fontWeight: 700, display: 'flex', alignItems: 'center', gap: '.4rem', flexWrap: 'wrap' }}>
                  {s.typeLabel}
                  {s.active && <AppBadge variant={BAN_TYPES.includes(s.type) ? 'red' : 'yellow'}>Aktif</AppBadge>}
                  {s.revokedAt && <AppBadge variant="gray">Kaldırıldı</AppBadge>}
                </div>
                {s.reason && <div style={{ color: 'var(--ct-text-muted)', marginTop: '.15rem', overflowWrap: 'anywhere' }}>{s.reason}</div>}
                {s.userMessage && (
                  <div style={{ color: 'var(--ct-text-muted)', marginTop: '.15rem', fontSize: '.8rem', overflowWrap: 'anywhere', fontStyle: 'italic' }}>
                    Kullanıcıya mesaj: {s.userMessage}
                  </div>
                )}
                {s.ips?.length > 0 && (
                  <div style={{ color: 'var(--ct-text-muted)', marginTop: '.15rem', fontSize: '.8rem', overflowWrap: 'anywhere' }}>
                    Yasaklanan IP: {s.ips.join(', ')}
                  </div>
                )}
                <div style={{ color: 'var(--ct-text-dim)', fontSize: '.78rem', marginTop: '.15rem' }}>
                  {formatDateTime(s.createdAt)} · {s.createdByName || 'Yönetici'}
                  {s.type !== 'WARNING' && (s.expiresAt ? ` · bitiş ${formatDateTime(s.expiresAt)}` : ' · süresiz')}
                  {s.revokedAt && ` · ${formatDateTime(s.revokedAt)} tarihinde ${s.revokedByName || 'bir yönetici'} kaldırdı`}
                </div>
                {s.revokeMessage && (
                  <div style={{ color: 'var(--ct-text-muted)', marginTop: '.15rem', fontSize: '.8rem', overflowWrap: 'anywhere', fontStyle: 'italic' }}>
                    Kaldırırken mesaj: {s.revokeMessage}
                  </div>
                )}
              </div>
              {s.active && data.canModerate && (
                <button className="btn-ghost-ct" onClick={() => setRevoking(s)} style={{ fontSize: '.8rem', padding: '.25rem .6rem', flexShrink: 0, alignSelf: 'flex-start' }}>
                  <FiX size={13} /> Kaldır
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      <RevokeSanctionModal sanction={revoking} displayName={data.displayName} onClose={() => setRevoking(null)} onDone={revoked} />

      <AppModal open={!!dialog} onClose={() => setDialog(null)} title={`${dialog?.label || ''}: ${data.displayName || 'Kullanıcı'}`}>
        {dialog && (
          <>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', marginBottom: '1rem' }}>{dialog.hint}</p>
            {!isWarning && !isIpBan && (
              <div style={{ marginBottom: '1rem' }}>
                <label style={{ fontSize: '.85rem', fontWeight: 600, display: 'block', marginBottom: '.35rem' }}>Süre</label>
                <select className="ct-input" value={duration} onChange={e => setDuration(e.target.value)} style={{ width: '100%' }}>
                  {DURATIONS.map(d => <option key={d.value} value={d.value}>{d.label}</option>)}
                </select>
                {duration === 'custom' && (
                  <>
                    <div style={{ display: 'flex', gap: '.5rem', marginTop: '.5rem' }}>
                      {[['days', 'gün', MAX_DAYS], ['hours', 'saat', 23], ['minutes', 'dakika', 59]].map(([k, label, max]) => (
                        <div key={k} style={{ flex: 1 }}>
                          <input className="ct-input" type="number" min="0" max={max} value={custom[k]}
                            onChange={e => setCustom(c => ({ ...c, [k]: e.target.value }))} style={{ width: '100%' }} />
                          <div style={{ fontSize: '.74rem', color: 'var(--ct-text-dim)', marginTop: '.2rem', textAlign: 'center' }}>{label}</div>
                        </div>
                      ))}
                    </div>
                    {customError && <div style={{ fontSize: '.8rem', color: 'var(--ct-danger)', marginTop: '.35rem' }}>{customError}</div>}
                  </>
                )}
              </div>
            )}
            <label style={{ fontSize: '.85rem', fontWeight: 600, display: 'block', marginBottom: '.35rem' }}>
              {isWarning ? 'Uyarı mesajı' : 'Sebep (kullanıcıya gösterilir, isteğe bağlı)'}
            </label>
            <textarea className="ct-input" rows={3} maxLength={500} value={reason} onChange={e => setReason(e.target.value)}
              placeholder={isWarning ? 'Örn. Mesajlarında hakaret içeren ifadeler kullanma.' : 'Örn. Hakaret içeren mesaj'}
              style={{ width: '100%', resize: 'vertical' }} autoFocus />
            {isBan && (
              <>
                <label style={{ fontSize: '.85rem', fontWeight: 600, display: 'block', margin: '.75rem 0 .35rem' }}>
                  Kullanıcıya mesaj (isteğe bağlı, e-postada ayrı bölüm olarak gider)
                </label>
                <textarea className="ct-input" rows={3} maxLength={1000} value={userMessage} onChange={e => setUserMessage(e.target.value)}
                  placeholder="Örn. Uyarılarımıza rağmen hakaret içeren mesajlar göndermeye devam ettiğin için hesabın kapatıldı."
                  style={{ width: '100%', resize: 'vertical' }} />
                <p style={{ fontSize: '.76rem', color: 'var(--ct-text-dim)', marginTop: '.3rem' }}>
                  Kullanıcıya süre, sebep, bu mesaj ve itiraz yolunu içeren bir e-posta gönderilir.
                </p>
              </>
            )}
            {dialog.type === 'BAN' && (
              <div className="ct-alert ct-alert-error" style={{ marginTop: '.75rem', fontSize: '.85rem' }}>
                Kullanıcı süre bitene kadar hesabına giriş yapamaz.
              </div>
            )}
            {isIpBan && (
              <div className="ct-alert ct-alert-error" style={{ marginTop: '.75rem', fontSize: '.85rem' }}>
                IP banı her zaman süresizdir; "Kaldır" ile geri alınana kadar sürer. Adminler etkilenmez.
                Yerelde çalışırken herkes 127.0.0.1'den bağlandığı için bu, admin olmayan tüm test hesaplarını
                ve yeni kayıtları da kapatır.
              </div>
            )}
            <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1rem' }}>
              <button className="btn-ghost-ct" onClick={() => setDialog(null)}>İptal</button>
              <button className={BAN_TYPES.includes(dialog.type) ? 'btn-danger-ct' : 'btn-primary-ct'} onClick={submit} disabled={!canSubmit}>
                {busy ? 'Uygulanıyor…' : dialog.label}
              </button>
            </div>
          </>
        )}
      </AppModal>
    </div>
  )
}
