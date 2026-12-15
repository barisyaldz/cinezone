import { useState } from 'react'
import { Link } from 'react-router-dom'
import { FiAward, FiCheck } from 'react-icons/fi'
import TagBadge from '../common/TagBadge'
import { equipTag, unequipTag } from '../../api/tagsApi'
import { apiErrorMessage } from '../../api/supportApi'

/**
 * Profilde "Unvanlarım": kazanılan tüm unvanlar; kullanıcı birini adının yanında
 * kullanır (en fazla bir tane). Değişince güncel listeyi onChange ile yukarı verir.
 */
export default function MyTagsCard({ tags, onChange }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const run = async (fn) => {
    setBusy(true); setError('')
    try { onChange((await fn()).data) } catch (err) { setError(apiErrorMessage(err)) } finally { setBusy(false) }
  }

  return (
    <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', gap: '.5rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
        <h3 className="ct-section-title" style={{ display: 'flex', alignItems: 'center', gap: '.4rem' }}><FiAward /> Unvanlarım</h3>
        <span style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>Adının yanında bir unvan kullanabilirsin.</span>
      </div>
      {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '.8rem', fontSize: '.86rem' }}>{error}</div>}

      {tags.length === 0 ? (
        <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>
          Henüz unvanın yok. <Link to="/quests" style={{ color: 'var(--ct-secondary)' }}>Görevleri</Link> tamamlayarak unvan kazanabilirsin.
        </p>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '.5rem' }}>
          {tags.map(t => (
            <div key={t.id} style={{
              display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '.75rem',
              padding: '.55rem .75rem', borderRadius: 10,
              background: t.equipped ? 'var(--ct-primary-light)' : 'var(--ct-bg-elevated)',
              border: `1px solid ${t.equipped ? 'var(--ct-primary)' : 'transparent'}`,
            }}>
              <div style={{ minWidth: 0 }}>
                <TagBadge tag={t} />
                {t.description && <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.25rem' }}>{t.description}</div>}
              </div>
              {t.equipped ? (
                <button className="btn-ghost-ct" disabled={busy} style={{ fontSize: '.8rem', flexShrink: 0 }} onClick={() => run(unequipTag)}>
                  <FiCheck size={13} /> Kullanılıyor · Bırak
                </button>
              ) : (
                <button className="btn-outline-ct" disabled={busy} style={{ fontSize: '.8rem', padding: '.3rem .7rem', flexShrink: 0 }} onClick={() => run(() => equipTag(t.id))}>
                  Kullan
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
