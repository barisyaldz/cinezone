import { useState } from 'react'

/** Temalara ayrılmış hazır emojiler; listede olmayan emoji kutuya elle yazılabilir. */
export const EMOJI_GROUPS = [
  { name: 'Korku', emojis: ['🩸', '👻', '💀', '☠️', '🧟', '🧛', '🕷️', '🕸️', '🔪', '🎃', '😱', '👹', '🦇', '⚰️'] },
  { name: 'Duygu', emojis: ['💔', '❤️', '😂', '😭', '🥹', '😍', '🤯', '😎', '🥶', '🔥', '💖', '😈', '🤡', '🫶'] },
  { name: 'Film', emojis: ['🎬', '🎥', '🍿', '🎞️', '📽️', '🎭', '🎟️', '📺', '🎤', '🎧', '📼', '🕵️', '🤠', '🦸'] },
  { name: 'Uzay & Macera', emojis: ['🚀', '🛸', '👽', '🌌', '🪐', '⭐', '🌙', '☄️', '🗺️', '⚔️', '🛡️', '🏹', '🐉', '🦖'] },
  { name: 'Ödül', emojis: ['🏆', '🥇', '🥈', '🥉', '🎖️', '🏅', '👑', '💎', '✨', '⚡', '💯', '🎯', '🌟', '🔱'] },
  { name: 'Sosyal', emojis: ['💬', '✉️', '🤝', '👥', '📝', '✍️', '📌', '👍', '🗣️', '🧠', '📚', '☕', '🌈', '🦄'] },
]

/** Emoji seçici: üstte serbest giriş kutusu, altında sekmeli emoji ızgarası. */
export default function EmojiPicker({ value, onChange }) {
  const [group, setGroup] = useState(0)

  return (
    <div>
      <div style={{ display: 'flex', gap: '.5rem', alignItems: 'center', marginBottom: '.5rem' }}>
        <input
          className="ct-input"
          value={value}
          onChange={e => onChange(e.target.value)}
          maxLength={16}
          placeholder="Seç ya da yaz"
          style={{ width: 130, fontSize: '1.1rem', textAlign: 'center' }}
        />
        {value && (
          <button type="button" className="btn-ghost-ct" style={{ fontSize: '.8rem' }} onClick={() => onChange('')}>Temizle</button>
        )}
      </div>
      <div style={{ display: 'flex', gap: '.3rem', flexWrap: 'wrap', marginBottom: '.4rem' }}>
        {EMOJI_GROUPS.map((g, i) => (
          <button
            key={g.name}
            type="button"
            onClick={() => setGroup(i)}
            style={{
              fontSize: '.72rem', padding: '.2rem .55rem', borderRadius: 999, cursor: 'pointer',
              border: '1px solid var(--ct-border)',
              background: group === i ? 'var(--ct-primary)' : 'transparent',
              color: group === i ? '#fff' : 'var(--ct-text-muted)',
            }}
          >
            {g.emojis[0]} {g.name}
          </button>
        ))}
      </div>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(34px, 1fr))', gap: '.25rem', padding: '.4rem', background: 'var(--ct-bg-elevated)', borderRadius: 10 }}>
        {EMOJI_GROUPS[group].emojis.map(e => (
          <button
            key={e}
            type="button"
            onClick={() => onChange(e)}
            title={e}
            style={{
              fontSize: '1.25rem', height: 34, cursor: 'pointer', borderRadius: 8,
              border: value === e ? '2px solid var(--ct-primary)' : '2px solid transparent',
              background: value === e ? 'rgba(121,40,202,.15)' : 'transparent',
            }}
          >
            {e}
          </button>
        ))}
      </div>
    </div>
  )
}
