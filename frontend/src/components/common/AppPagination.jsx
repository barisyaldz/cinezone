import { useState } from 'react'
import { FiChevronLeft, FiChevronRight } from 'react-icons/fi'

export default function AppPagination({ page, totalPages, onChange }) {
  const [inputVal, setInputVal] = useState('')

  if (!totalPages || totalPages <= 1) return null

  const pages = []
  const start = Math.max(0, page - 2)
  const end = Math.min(totalPages - 1, page + 2)
  for (let i = start; i <= end; i++) pages.push(i)

  const handleGoTo = (e) => {
    e.preventDefault()
    const n = parseInt(inputVal, 10)
    if (!isNaN(n) && n >= 1 && n <= totalPages) {
      onChange(n - 1)
      setInputVal('')
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '.75rem', marginTop: '2rem' }}>
      <div className="ct-pagination" style={{ justifyContent: 'center' }}>
        <button className="ct-page-btn" onClick={() => onChange(page - 1)} disabled={page === 0}>
          <FiChevronLeft />
        </button>
        {start > 0 && (
          <>
            <button className="ct-page-btn" onClick={() => onChange(0)}>1</button>
            <span style={{ color: 'var(--ct-text-muted)' }}>…</span>
          </>
        )}
        {pages.map(p => (
          <button key={p} className={`ct-page-btn ${p === page ? 'active' : ''}`} onClick={() => onChange(p)}>
            {p + 1}
          </button>
        ))}
        {end < totalPages - 1 && (
          <>
            <span style={{ color: 'var(--ct-text-muted)' }}>…</span>
            <button className="ct-page-btn" onClick={() => onChange(totalPages - 1)}>{totalPages}</button>
          </>
        )}
        <button className="ct-page-btn" onClick={() => onChange(page + 1)} disabled={page === totalPages - 1}>
          <FiChevronRight />
        </button>
      </div>

      <form onSubmit={handleGoTo} style={{ display: 'flex', alignItems: 'center', gap: '.5rem', fontSize: '.84rem', color: 'var(--ct-text-muted)' }}>
        <span>Sayfaya git:</span>
        <input
          type="number"
          min={1}
          max={totalPages}
          value={inputVal}
          onChange={e => setInputVal(e.target.value)}
          placeholder={`1-${totalPages}`}
          style={{
            width: 70, textAlign: 'center',
            background: 'var(--ct-bg-card)', border: '1px solid var(--ct-border)',
            borderRadius: 6, padding: '.25rem .4rem', color: 'var(--ct-text)', fontSize: '.84rem',
          }}
        />
        <button type="submit" className="btn-ghost-ct" style={{ padding: '.25rem .6rem', fontSize: '.82rem' }}>Git</button>
        <span style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>/ {totalPages} sayfa</span>
      </form>
    </div>
  )
}
