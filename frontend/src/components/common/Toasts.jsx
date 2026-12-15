import { useEffect, useState } from 'react'
import { FiAlertCircle, FiCheckCircle, FiX } from 'react-icons/fi'
import { onToast } from '../../utils/toast'

const MAX_VISIBLE = 3

export default function Toasts() {
  const [items, setItems] = useState([])
  const remove = (id) => setItems(list => list.filter(t => t.id !== id))

  useEffect(() => onToast((item) => {
    setItems(list => [...list.filter(t => t.text !== item.text), item].slice(-MAX_VISIBLE))
    setTimeout(() => remove(item.id), item.type === 'error' ? 6000 : 3000)
  }), [])

  return (
    <div className="ct-toasts" role="status" aria-live="polite">
      {items.map(t => (
        <div key={t.id} className={`ct-toast ct-toast-${t.type}`}>
          {t.type === 'error' ? <FiAlertCircle size={17} /> : <FiCheckCircle size={17} />}
          <span>{t.text}</span>
          <button onClick={() => remove(t.id)} aria-label="Kapat"><FiX size={15} /></button>
        </div>
      ))}
    </div>
  )
}
