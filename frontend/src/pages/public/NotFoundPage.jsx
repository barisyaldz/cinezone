import { Link } from 'react-router-dom'
import { FiHome, FiSearch } from 'react-icons/fi'
import { usePageTitle } from '../../hooks/usePageTitle'

export default function NotFoundPage() {
  usePageTitle('Sayfa Bulunamadı')
  return (
    <div className="empty-state" style={{ padding: '6rem 2rem' }}>
      <div style={{ fontSize: '4.5rem', fontWeight: 900, color: 'var(--ct-secondary)', lineHeight: 1 }}>404</div>
      <h3 style={{ marginTop: '1rem' }}>Bu sayfa bulunamadı</h3>
      <p>Adres yanlış yazılmış ya da sayfa kaldırılmış olabilir.</p>
      <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'center', marginTop: '1.5rem', flexWrap: 'wrap' }}>
        <Link to="/" className="btn-primary-ct" style={{ textDecoration: 'none' }}><FiHome /> Ana Sayfa</Link>
        <Link to="/browse" className="btn-outline-ct" style={{ textDecoration: 'none' }}><FiSearch /> Filmlere Göz At</Link>
      </div>
    </div>
  )
}
