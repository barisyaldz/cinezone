import { useState, useEffect } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import { loginThunk, clearError } from '../../features/auth/authSlice'
import { FiMail, FiLock, FiLogIn, FiEye, FiEyeOff } from 'react-icons/fi'
import TwoFactorStep from '../../components/auth/TwoFactorStep'
import { openSupport } from '../../components/common/SupportWidget'

export default function LoginPage() {
  const dispatch = useDispatch()
  const { loading, error, twoFactor } = useSelector(s => s.auth)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPw, setShowPw] = useState(false)
  const [searchParams] = useSearchParams()
  const sessionExpired = searchParams.get('expired') === '1'

  // Giriş sonrası yönlendirme GuestRoute'ta (guards.jsx).
  useEffect(() => () => dispatch(clearError()), [dispatch])

  const handleSubmit = (e) => {
    e.preventDefault()
    dispatch(loginThunk({ email, password }))
  }

  if (twoFactor) return <TwoFactorStep />

  return (
    <div style={{ width: '100%', maxWidth: 420 }}>
      <div className="ct-card" style={{ padding: '2.5rem' }}>
        <h2 style={{ fontSize: '1.5rem', fontWeight: 800, textAlign: 'center', marginBottom: '.4rem' }}>Hoş Geldiniz</h2>
        <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', marginBottom: '2rem', fontSize: '.9rem' }}>Hesabınıza giriş yapın</p>

        {sessionExpired && <div className="ct-alert ct-alert-info" style={{ marginBottom: '1.25rem' }}>Oturumunuz sona erdi. Lütfen tekrar giriş yapın.</div>}
        {error && (
          <div className="ct-alert ct-alert-error" style={{ marginBottom: '1.25rem' }}>
            {error}
            {/yasaklandı/i.test(error) && (
              <div style={{ marginTop: '.6rem' }}>
                <button type="button" className="btn-outline-ct" style={{ fontSize: '.82rem', padding: '.35rem .75rem' }}
                  onClick={() => openSupport('BAN_APPEAL')}>
                  Bu karara itiraz et
                </button>
              </div>
            )}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div style={{ marginBottom: '1.25rem' }}>
            <label className="ct-label">E-posta</label>
            <div style={{ position: 'relative' }}>
              <FiMail style={{ position: 'absolute', left: '.875rem', top: '50%', transform: 'translateY(-50%)', color: 'var(--ct-text-dim)' }} />
              <input
                type="email" className="ct-input"
                style={{ paddingLeft: '2.75rem' }}
                placeholder="ornek@email.com"
                value={email}
                onChange={e => setEmail(e.target.value)}
                required
                autoFocus
              />
            </div>
          </div>

          <div style={{ marginBottom: '1.75rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <label className="ct-label" style={{ marginBottom: 0 }}>Şifre</label>
              <Link to="/forgot-password" style={{ fontSize: '.82rem', color: 'var(--ct-secondary)', fontWeight: 600 }}>Şifremi Unuttum</Link>
            </div>
            <div style={{ position: 'relative' }}>
              <FiLock style={{ position: 'absolute', left: '.875rem', top: '50%', transform: 'translateY(-50%)', color: 'var(--ct-text-dim)' }} />
              <input
                type={showPw ? 'text' : 'password'} className="ct-input"
                style={{ paddingLeft: '2.75rem', paddingRight: '2.75rem' }}
                placeholder="Şifreniz"
                value={password}
                onChange={e => setPassword(e.target.value)}
                required
              />
              <button type="button" onClick={() => setShowPw(p => !p)} style={{ position: 'absolute', right: '.875rem', top: '50%', transform: 'translateY(-50%)', background: 'none', border: 'none', color: 'var(--ct-text-muted)', cursor: 'pointer' }}>
                {showPw ? <FiEyeOff /> : <FiEye />}
              </button>
            </div>
          </div>

          <button type="submit" className="btn-primary-ct" style={{ width: '100%', justifyContent: 'center', padding: '.75rem', fontSize: '1rem' }} disabled={loading}>
            <FiLogIn /> {loading ? 'Giriş yapılıyor…' : 'Giriş Yap'}
          </button>
        </form>

        <p style={{ textAlign: 'center', marginTop: '1.5rem', color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>
          Hesabınız yok mu?{' '}
          <Link to="/register" style={{ color: 'var(--ct-secondary)', fontWeight: 700 }}>Kayıt Ol</Link>
        </p>

        <div style={{ marginTop: '1rem', textAlign: 'center' }}>
          <Link
            to="/"
            style={{
              color: 'var(--ct-secondary)', fontSize: '.85rem',
              textDecoration: 'none', display: 'inline-flex', alignItems: 'center', gap: '.35rem',
              fontWeight: 600,
            }}
          >
            <span style={{ fontSize: '.75rem' }}>›</span> Giriş yapmadan devam et
          </Link>
        </div>
      </div>
    </div>
  )
}
