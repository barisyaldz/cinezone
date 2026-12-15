import { useState } from 'react'
import { FiStar } from 'react-icons/fi'
import { FaStar } from 'react-icons/fa'

export default function StarRating({ value = 0, max = 10, onChange, readOnly = false }) {
  const [hovered, setHovered] = useState(0)
  const display = hovered || value

  return (
    <div className="star-rating">
      {Array.from({ length: max }, (_, i) => i + 1).map(n => (
        <span
          key={n}
          className="star"
          style={{ color: n <= display ? 'var(--ct-warning)' : 'var(--ct-border-light)', cursor: readOnly ? 'default' : 'pointer' }}
          onMouseEnter={() => !readOnly && setHovered(n)}
          onMouseLeave={() => !readOnly && setHovered(0)}
          onClick={() => !readOnly && onChange && onChange(n)}
        >
          {n <= display ? <FaStar size={16} /> : <FiStar size={16} />}
        </span>
      ))}
    </div>
  )
}
