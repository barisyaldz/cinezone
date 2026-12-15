import { useRef, useState } from 'react'
import { FiUpload } from 'react-icons/fi'
import TagBadge from '../common/TagBadge'
import EmojiPicker from '../common/EmojiPicker'
import { uploadTagImage } from '../../api/tagsApi'
import { apiErrorMessage } from '../../api/supportApi'

export const EMPTY_TAG = { name: '', description: '', icon: '', imageUrl: '', color: '#7928ca' }
export const PRESET_COLORS = ['#7928ca', '#a78bfa', '#3b82f6', '#06b6d4', '#10b981', '#84cc16', '#f59e0b', '#f97316', '#ef4444', '#b91c1c', '#ec4899', '#94a3b8']

/**
 * Unvan alanları (önizleme, ad, açıklama, emoji, görsel, renk). Hem Unvanlar sayfasında
 * hem de görev oluştururken "yeni ödül unvanı" için kullanılır.
 */
export default function TagFormFields({ form, onChange, onError, autoFocus }) {
  const [uploading, setUploading] = useState(false)
  const fileRef = useRef()
  const set = (k, v) => onChange({ ...form, [k]: v })

  const handleImage = async (e) => {
    const file = e.target.files?.[0]
    if (!file) return
    setUploading(true); onError?.('')
    try {
      onChange({ ...form, imageUrl: (await uploadTagImage(file)).data.imageUrl })
    } catch (err) {
      onError?.(apiErrorMessage(err, 'Görsel yüklenemedi.'))
    } finally {
      setUploading(false); e.target.value = ''
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
      <div style={{ padding: '.75rem', background: 'var(--ct-bg-elevated)', borderRadius: 10, textAlign: 'center' }}>
        <span style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)', display: 'block', marginBottom: '.4rem' }}>Önizleme</span>
        <TagBadge tag={{ ...form, name: form.name || 'Unvan adı' }} />
      </div>
      <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap' }}>
        <div style={{ flex: '1 1 180px' }}>
          <label className="ct-label">Unvan adı</label>
          <input className="ct-input" value={form.name} onChange={e => set('name', e.target.value)} maxLength={40} placeholder="örn. Korkusuz" autoFocus={autoFocus} />
        </div>
        <div style={{ flex: '2 1 220px' }}>
          <label className="ct-label">Açıklama (isteğe bağlı)</label>
          <input className="ct-input" value={form.description} onChange={e => set('description', e.target.value)} maxLength={200} placeholder="Bu unvan neden verilir?" />
        </div>
      </div>
      <div>
        <label className="ct-label">Emoji</label>
        <EmojiPicker value={form.icon} onChange={v => set('icon', v)} />
      </div>
      <div>
        <label className="ct-label">veya Logo görseli</label>
        <div style={{ display: 'flex', gap: '.5rem', alignItems: 'center' }}>
          <button type="button" className="btn-outline-ct" onClick={() => fileRef.current?.click()} disabled={uploading}>
            <FiUpload size={13} /> {uploading ? 'Yükleniyor…' : 'Görsel Yükle'}
          </button>
          {form.imageUrl && <button type="button" className="btn-ghost-ct" style={{ fontSize: '.8rem' }} onClick={() => set('imageUrl', '')}>Kaldır</button>}
        </div>
        <input ref={fileRef} type="file" accept="image/png,image/jpeg,image/gif,image/webp" hidden onChange={handleImage} />
        <p style={{ fontSize: '.72rem', color: 'var(--ct-text-dim)', marginTop: '.3rem' }}>PNG/JPEG/GIF/WebP, en fazla 1 MB. Görsel varsa emojinin yerine gösterilir.</p>
      </div>
      <div>
        <label className="ct-label">Renk</label>
        <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap', alignItems: 'center' }}>
          {PRESET_COLORS.map(c => (
            <button key={c} type="button" onClick={() => set('color', c)} title={c}
              style={{ width: 26, height: 26, borderRadius: '50%', background: c, cursor: 'pointer', border: form.color === c ? '3px solid var(--ct-text)' : '2px solid transparent' }} />
          ))}
          <input type="color" value={form.color} onChange={e => set('color', e.target.value)} style={{ width: 36, height: 28, border: 'none', background: 'none', cursor: 'pointer' }} title="Özel renk" />
        </div>
      </div>
    </div>
  )
}
