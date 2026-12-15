import { useState } from 'react'
import { editMyComment } from '../../api/meApi'

/** Kullanıcının kendi yorumunu ya da yanıtını yerinde düzenlediği kutu. */
export default function CommentEditor({ commentId, initialText, onSaved, onCancel }) {
  const [text, setText] = useState(initialText || '')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const trimmed = text.trim()

  const save = async () => {
    setSaving(true)
    setError('')
    try {
      onSaved((await editMyComment(commentId, trimmed)).data)
    } catch (e) {
      setError(e.response?.data?.message || 'Yorum güncellenemedi.')
      setSaving(false)
    }
  }

  return (
    <div style={{ margin: '.5rem 0' }}>
      <textarea className="ct-input" rows={3} maxLength={1000} value={text} autoFocus aria-label="Yorumu düzenle"
        onChange={e => setText(e.target.value)} style={{ width: '100%', resize: 'vertical', fontFamily: 'inherit' }} />
      {error && <div className="ct-alert ct-alert-error" style={{ margin: '.5rem 0', fontSize: '.85rem' }}>{error}</div>}
      <div style={{ display: 'flex', gap: '.5rem', justifyContent: 'flex-end', marginTop: '.5rem' }}>
        <button type="button" className="btn-ghost-ct" onClick={onCancel} disabled={saving}>İptal</button>
        <button type="button" className="btn-primary-ct" onClick={save}
          disabled={saving || trimmed.length < 2 || trimmed === (initialText || '').trim()}>
          {saving ? 'Kaydediliyor…' : 'Kaydet'}
        </button>
      </div>
    </div>
  )
}
