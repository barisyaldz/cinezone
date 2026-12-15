import { useEffect, useState } from 'react'
import { FiAward, FiPlus } from 'react-icons/fi'
import TagBadge from '../common/TagBadge'
import { getTags, getUserTags, assignTag, unassignTag } from '../../api/tagsApi'
import { apiErrorMessage } from '../../api/supportApi'

/** Admin kullanıcı detayında unvan verme / kaldırma. */
export default function UserTagsCard({ userId }) {
  const [allTags, setAllTags] = useState([])
  const [userTags, setUserTags] = useState(null)
  const [selected, setSelected] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    getTags().then(r => setAllTags(r.data)).catch(() => {})
    getUserTags(userId).then(r => setUserTags(r.data)).catch(() => setUserTags([]))
  }, [userId])

  const run = async (fn) => {
    setBusy(true); setError('')
    try { setUserTags((await fn()).data) } catch (err) { setError(apiErrorMessage(err)) } finally { setBusy(false) }
  }

  const assign = () => {
    if (!selected) return
    run(() => assignTag(userId, selected)).then(() => setSelected(''))
  }

  if (userTags === null) return null
  const assignable = allTags.filter(t => !userTags.some(u => u.id === t.id))

  return (
    <div className="ct-card" style={{ padding: '1.25rem 1.5rem', marginBottom: '1rem' }}>
      <h3 style={{ fontWeight: 700, fontSize: '1rem', display: 'flex', alignItems: 'center', gap: '.4rem', marginBottom: '.75rem' }}>
        <FiAward /> Unvanlar
      </h3>
      {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '.75rem', fontSize: '.85rem' }}>{error}</div>}
      <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap', marginBottom: '.9rem' }}>
        {userTags.length === 0
          ? <span style={{ color: 'var(--ct-text-muted)', fontSize: '.86rem' }}>Bu kullanıcının henüz unvanı yok.</span>
          : userTags.map(t => <TagBadge key={t.id} tag={t} onRemove={busy ? undefined : () => run(() => unassignTag(userId, t.id))} />)}
      </div>
      {allTags.length === 0 ? (
        <p style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>Önce Unvanlar sayfasından bir unvan oluşturun.</p>
      ) : (
        <div style={{ display: 'flex', gap: '.5rem', flexWrap: 'wrap' }}>
          <select className="ct-input" style={{ flex: '1 1 200px', minWidth: 0 }} value={selected} onChange={e => setSelected(e.target.value)} disabled={busy || assignable.length === 0}>
            <option value="">{assignable.length === 0 ? 'Tüm unvanlar verilmiş' : 'Unvan seçin…'}</option>
            {assignable.map(t => <option key={t.id} value={t.id}>{t.icon ? `${t.icon} ` : ''}{t.name}</option>)}
          </select>
          <button className="btn-primary-ct" onClick={assign} disabled={busy || !selected} style={{ flexShrink: 0 }}>
            <FiPlus /> Unvan Ver
          </button>
        </div>
      )}
    </div>
  )
}
