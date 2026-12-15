import { FiUser } from 'react-icons/fi'

/** Film sayfasındaki oyuncular. Bilgi TMDB'den gelir; henüz yoksa bölüm hiç görünmez. */
export default function MovieCast({ cast }) {
  if (!cast?.length) return null
  return (
    <section style={{ marginTop: '2.5rem' }}>
      <h2 className="ct-section-title" style={{ marginBottom: '1rem' }}>Oyuncular</h2>
      <div className="carousel-scroll">
        {cast.map((p, i) => (
          <div key={`${p.name}-${i}`} style={{ flex: '0 0 110px', fontSize: '.82rem' }}>
            {p.photoUrl
              ? <img src={p.photoUrl} alt="" loading="lazy" style={{ width: 110, height: 150, objectFit: 'cover', borderRadius: 10, display: 'block', background: 'var(--ct-bg-elevated)' }} />
              : <div style={{ width: 110, height: 150, borderRadius: 10, background: 'var(--ct-bg-elevated)', display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'var(--ct-text-dim)' }}><FiUser size={32} /></div>}
            <div style={{ fontWeight: 700, marginTop: '.45rem', lineHeight: 1.3 }}>{p.name}</div>
            {p.character && <div style={{ color: 'var(--ct-text-muted)', lineHeight: 1.3 }}>{p.character}</div>}
          </div>
        ))}
      </div>
    </section>
  )
}
