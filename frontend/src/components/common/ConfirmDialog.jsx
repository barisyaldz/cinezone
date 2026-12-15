export default function ConfirmDialog({ open, title, message, onConfirm, onCancel, confirmLabel = 'Onayla', danger = false }) {
  if (!open) return null
  return (
    <div className="ct-modal-backdrop" onClick={onCancel}>
      <div className="ct-modal" style={{ maxWidth: 420 }} onClick={e => e.stopPropagation()}>
        <h3 style={{ fontWeight: 800, fontSize: '1.1rem', marginBottom: '.75rem' }}>{title}</h3>
        <p style={{ color: 'var(--ct-text-muted)', lineHeight: 1.65, marginBottom: '1.75rem', fontSize: '.93rem' }}>{message}</p>
        <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
          <button className="btn-ghost-ct" onClick={onCancel}>İptal</button>
          <button className={danger ? 'btn-danger-ct' : 'btn-primary-ct'} onClick={onConfirm}>
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  )
}
