/** Unvan rozeti: simge (görsel ya da emoji) + ad, unvanın renginde. */
export default function TagBadge({ tag, size = 'md', onRemove }) {
  const color = tag.color || '#7928ca'
  const small = size === 'sm'
  return (
    <span
      title={tag.description || tag.name}
      style={{
        display: 'inline-flex', alignItems: 'center', gap: '.3rem',
        padding: small ? '.1rem .45rem' : '.2rem .6rem',
        borderRadius: 999,
        fontSize: small ? '.7rem' : '.78rem', fontWeight: 700,
        color,
        background: `${color}1f`,
        border: `1px solid ${color}55`,
        whiteSpace: 'nowrap', lineHeight: 1.4,
      }}
    >
      {tag.imageUrl
        ? <img src={tag.imageUrl} alt="" style={{ width: small ? 12 : 14, height: small ? 12 : 14, objectFit: 'contain', borderRadius: 3 }} />
        : tag.icon && <span aria-hidden>{tag.icon}</span>}
      {tag.name}
      {onRemove && (
        <button
          type="button"
          onClick={onRemove}
          title="Unvanı kaldır"
          style={{ background: 'none', border: 'none', color, cursor: 'pointer', padding: 0, marginLeft: '.1rem', fontWeight: 800, lineHeight: 1 }}
        >
          ×
        </button>
      )}
    </span>
  )
}
