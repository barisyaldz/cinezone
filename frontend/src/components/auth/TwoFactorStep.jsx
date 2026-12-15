import { useEffect, useRef, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { FiRefreshCw, FiShield } from 'react-icons/fi'
import { cancelTwoFactor, resendLoginCodeThunk, verifyLoginThunk } from '../../features/auth/authSlice'
import { formatCountdown } from '../../hooks/useCodeCountdown'

/** Yönetici girişinin ikinci adımı: e-postaya giden 6 haneli kod. Doğruysa oturum açılır. */
export default function TwoFactorStep() {
  const dispatch = useDispatch()
  const { twoFactor, loading, error } = useSelector(s => s.auth)
  const [code, setCode] = useState('')
  const [now, setNow] = useState(Date.now())
  const inputRef = useRef(null)

  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(t)
  }, [])

  const left = (until) => Math.max(0, Math.ceil((until - now) / 1000))
  const expiresIn = left(twoFactor.expiresAt)
  const resendIn = left(twoFactor.resendAt)

  const submit = async (value) => {
    if (loading || value.length !== 6) return
    const result = await dispatch(verifyLoginThunk({ challengeToken: twoFactor.challengeToken, code: value }))
    if (verifyLoginThunk.rejected.match(result)) {
      setCode('')
      inputRef.current?.focus()
    }
  }

  const handleChange = (e) => {
    const value = e.target.value.replace(/\D/g, '').slice(0, 6)
    setCode(value)
    submit(value)
  }

  const resend = () => {
    setCode('')
    dispatch(resendLoginCodeThunk(twoFactor.challengeToken))
    inputRef.current?.focus()
  }

  return (
    <div style={{ width: '100%', maxWidth: 420 }}>
      <div className="ct-card" style={{ padding: '2.5rem' }}>
        <div style={{ textAlign: 'center', marginBottom: '1.5rem' }}>
          <FiShield style={{ fontSize: '2.5rem', color: 'var(--ct-secondary)', marginBottom: '.75rem' }} />
          <h2 style={{ fontSize: '1.4rem', fontWeight: 800, marginBottom: '.5rem' }}>Giriş Kodunu Girin</h2>
          <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem', lineHeight: 1.6 }}>
            Yönetici hesapları iki adımla korunur. <strong style={{ color: 'var(--ct-text)' }}>{twoFactor.email}</strong> adresine
            6 haneli bir kod gönderdik.
          </p>
        </div>

        {error && <div className="ct-alert ct-alert-error" role="alert" style={{ marginBottom: '1.25rem' }}>{error}</div>}

        <form onSubmit={e => { e.preventDefault(); submit(code) }}>
          <label className="ct-label" htmlFor="login-code">Giriş kodu</label>
          <input
            id="login-code" ref={inputRef} className="ct-input" autoFocus
            type="text" inputMode="numeric" autoComplete="one-time-code" placeholder="000000"
            value={code} onChange={handleChange} disabled={loading}
            style={{ textAlign: 'center', fontSize: '1.6rem', fontWeight: 800, letterSpacing: '.4em', marginBottom: '1.25rem' }}
          />
          <button type="submit" className="btn-primary-ct" disabled={loading || code.length !== 6}
            style={{ width: '100%', justifyContent: 'center', padding: '.75rem', fontSize: '1rem' }}>
            {loading ? 'Doğrulanıyor…' : 'Girişi Tamamla'}
          </button>
        </form>

        <p style={{ textAlign: 'center', marginTop: '1rem', fontSize: '.875rem', color: 'var(--ct-text-muted)' }}>
          {expiresIn > 0
            ? <>Kodun geçerlilik süresi: <strong style={{ color: 'var(--ct-text)' }}>{formatCountdown(expiresIn)}</strong></>
            : 'Kodun süresi doldu. Yeni kod isteyin.'}
        </p>
        <button type="button" className="btn-outline-ct" onClick={resend} disabled={loading || resendIn > 0}
          style={{ width: '100%', justifyContent: 'center', marginTop: '.5rem' }}>
          <FiRefreshCw /> {resendIn > 0 ? `Yeniden gönder (${formatCountdown(resendIn)})` : 'Yeni Kod Gönder'}
        </button>
        <p style={{ textAlign: 'center', marginTop: '1.25rem' }}>
          <button type="button" onClick={() => dispatch(cancelTwoFactor())}
            style={{ background: 'none', border: 'none', color: 'var(--ct-secondary)', fontWeight: 700, cursor: 'pointer', fontSize: '.875rem' }}>
            Başka hesapla giriş yap
          </button>
        </p>
      </div>
    </div>
  )
}
