import { FiX } from 'react-icons/fi'

export default function AppModal({ open, onClose, title, children, maxWidth = 480 }) {
  if (!open) return null
  return (
    <div className="ct-modal-backdrop" onClick={onClose}>
      <div className="ct-modal" style={{ maxWidth }} onClick={e => e.stopPropagation()}>
        <div className="ct-modal-header">
          <h3 className="ct-modal-title">{title}</h3>
          <button className="btn-ghost-ct" onClick={onClose} style={{ padding: '.3rem .5rem' }}>
            <FiX size={18} />
          </button>
        </div>
        {children}
      </div>
    </div>
  )
}
