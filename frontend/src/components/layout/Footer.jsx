import { NavLink } from 'react-router-dom'
import { useAuth } from '../../hooks/useAuth'

const EXPLORE_LINKS = [['/', 'Ana Sayfa'], ['/trending', 'Trend Olanlar'], ['/top-rated', 'En Çok Puan Alan'], ['/new-releases', 'Yeni Çıkanlar'], ['/browse', 'Tüm İçerikler']]
const ACCOUNT_LINKS = [['/profile', 'Profilim'], ['/library', 'Kütüphanem'], ['/quests', 'Görevler ve Unvanlar'], ['/messages', 'Mesajlar'], ['/support', 'Destek Taleplerim']]
const GUEST_LINKS = [['/login', 'Giriş Yap'], ['/register', 'Kayıt Ol']]

function LinkColumn({ title, links }) {
  return (
    <div>
      <h4 style={{ fontSize: '.85rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '.05em', color: 'var(--ct-text-muted)', marginBottom: '.75rem' }}>{title}</h4>
      <div style={{ display: 'flex', flexDirection: 'column', gap: '.4rem' }}>
        {links.map(([to, label]) => (
          <NavLink key={to} to={to} style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>{label}</NavLink>
        ))}
      </div>
    </div>
  )
}

export default function Footer() {
  const { isAuthenticated } = useAuth()

  return (
    <footer className="ct-footer">
      <div style={{ maxWidth: 1200, margin: '0 auto' }}>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '2rem', marginBottom: '2rem' }}>
          <div>
            <div style={{ fontSize: '1.3rem', fontWeight: 800, marginBottom: '.75rem' }}>
              Cine<span style={{ color: 'var(--ct-primary)' }}>Zone</span>
            </div>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', lineHeight: 1.7 }}>
              En iyi film ve dizileri keşfedin. Puanlayın, listeleyin, izleyin.
            </p>
          </div>
          <LinkColumn title="Keşfet" links={EXPLORE_LINKS} />
          {isAuthenticated
            ? <LinkColumn title="Hesabım" links={ACCOUNT_LINKS} />
            : <LinkColumn title="Hesap" links={GUEST_LINKS} />}
        </div>
        <div style={{ borderTop: '1px solid var(--ct-border)', paddingTop: '1.5rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <span style={{ color: 'var(--ct-text-muted)', fontSize: '.82rem' }}>© 2026 CineZone. Tüm hakları saklıdır.</span>
          <span style={{ color: 'var(--ct-text-dim)', fontSize: '.82rem' }}>Spring Boot 3 + React + Redux</span>
        </div>
      </div>
    </footer>
  )
}
