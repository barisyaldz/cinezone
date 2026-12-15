const COLORS = [
  '#7928ca', '#e94560', '#3b82f6', '#10b981', '#f59e0b',
  '#a78bfa', '#06b6d4', '#f97316', '#84cc16', '#ec4899',
]

function colorForName(name) {
  if (!name) return COLORS[0]
  let hash = 0
  for (let i = 0; i < name.length; i++) hash = name.charCodeAt(i) + ((hash << 5) - hash)
  return COLORS[Math.abs(hash) % COLORS.length]
}

export default function UserAvatar({ avatarUrl, displayName, size = 40, fontSize }) {
  const initials = (displayName || 'U')[0].toUpperCase()
  const bg = colorForName(displayName)
  const fs = fontSize || Math.round(size * 0.4)

  if (avatarUrl) {
    return (
      <img
        src={avatarUrl}
        alt={displayName}
        style={{
          width: size, height: size,
          borderRadius: '50%',
          objectFit: 'cover',
          flexShrink: 0,
          display: 'block',
        }}
        onError={e => { e.target.style.display = 'none'; e.target.nextSibling && (e.target.nextSibling.style.display = 'flex') }}
      />
    )
  }

  return (
    <div style={{
      width: size, height: size,
      borderRadius: '50%',
      background: bg,
      display: 'flex', alignItems: 'center', justifyContent: 'center',
      fontSize: fs, fontWeight: 800, color: '#fff',
      flexShrink: 0, userSelect: 'none',
    }}>
      {initials}
    </div>
  )
}
