import { useState, useEffect, useRef } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import { registerThunk, clearError, verifyEmailThunk, loginThunk, resendVerificationThunk } from '../../features/auth/authSlice'
import { FiMail, FiLock, FiUser, FiUserPlus, FiEye, FiEyeOff, FiCheckCircle, FiRefreshCw } from 'react-icons/fi'
import { useCodeCountdown, formatCountdown, CODE_TTL_SECONDS } from '../../hooks/useCodeCountdown'

export default function RegisterPage() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { loading, error, token, registerSuccess, verifySuccess } = useSelector(s => s.auth)

  const [form, setForm] = useState({ email: '', displayName: '', password: '', confirm: '' })
  const [showPw, setShowPw] = useState(false)
  const [validationError, setValidationError] = useState('')
  const [code, setCode] = useState(['', '', '', '', '', ''])
  const [codeSentAt, setCodeSentAt] = useState(null)
  const codeRefs = [useRef(), useRef(), useRef(), useRef(), useRef(), useRef()]

  // Kodun kalan ömrü. Sıfırlanınca eldeki kod geçersiz: kutular kilitlenir,
  // tek seçenek yeniden kod istemek olur.
  const secondsLeft = useCodeCountdown(codeSentAt)
  const codeExpired = secondsLeft === 0

  useEffect(() => { if (token) navigate('/', { replace: true }) }, [token])
  useEffect(() => () => dispatch(clearError()), [dispatch])
  useEffect(() => {
    if (codeSentAt && codeExpired) setCode(['', '', '', '', '', ''])
  }, [codeExpired, codeSentAt])

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setValidationError('')
    if (form.password !== form.confirm) { setValidationError('Şifreler eşleşmiyor'); return }
    if (form.password.length < 6) { setValidationError('Şifre en az 6 karakter olmalı'); return }
    const result = await dispatch(registerThunk({
      email: form.email, displayName: form.displayName, password: form.password,
    }))
    if (registerThunk.fulfilled.match(result)) setCodeSentAt(Date.now())
  }

  const handleResend = async () => {
    const result = await dispatch(resendVerificationThunk({ email: form.email }))
    if (!resendVerificationThunk.fulfilled.match(result)) {
      // Sunucu "kod zaten gönderildi" dediyse kalan süreyi ONDAN alıp sayacı
      // kuruyoruz: bekleme süresi sekmeye değil e-posta adresine bağlı.
      const { code, retryAfterSeconds } = result.payload || {}
      if (code === 'CODE_ALREADY_SENT' && retryAfterSeconds > 0) {
        setCodeSentAt(Date.now() - (CODE_TTL_SECONDS - retryAfterSeconds) * 1000)
      }
      return
    }
    setCode(['', '', '', '', '', ''])
    setCodeSentAt(Date.now())
    codeRefs[0].current?.focus()
  }

  // Kod 6 haneye tamamlanınca butona basmaya gerek kalmasın
  const submitCode = async (fullCode) => {
    if (loading || codeExpired || fullCode.length !== 6) return
    const result = await dispatch(verifyEmailThunk({ email: form.email, code: fullCode }))
    // Yanlış kodda haneler temizlenir; kullanıcı silmeden yeniden yazabilir.
    if (verifyEmailThunk.rejected.match(result)) {
      setCode(['', '', '', '', '', ''])
      setTimeout(() => codeRefs[0].current?.focus(), 0)
    }
  }

  const handleCodeChange = (i, val) => {
    if (!/^\d*$/.test(val)) return
    const next = [...code]
    next[i] = val.slice(-1)
    setCode(next)
    if (val && i < 5) codeRefs[i + 1].current?.focus()
    if (val && next.join('').length === 6) {
      codeRefs[i].current?.blur()
      submitCode(next.join(''))
    }
  }

  const handleCodeKeyDown = (i, e) => {
    if (e.key === 'Backspace' && !code[i] && i > 0) codeRefs[i - 1].current?.focus()
  }

  const handleCodePaste = (e) => {
    e.preventDefault()
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6)
    const next = [...code]
    for (let i = 0; i < 6; i++) next[i] = pasted[i] || ''
    setCode(next)
    codeRefs[Math.min(pasted.length, 5)].current?.focus()
    if (next.join('').length === 6) submitCode(next.join(''))
  }

  const handleVerify = (e) => {
    e.preventDefault()
    submitCode(code.join(''))
  }

  // Kullanıcı kayıt formunda yazdığı şifreyi bir daha yazmak zorunda kalmasın:
  // doğrulama bittikten sonra aynı şifreyle doğrudan giriş yapıyoruz.
  const handleLoginAfterVerify = () => {
    dispatch(loginThunk({ email: form.email, password: form.password }))
  }

  const err = validationError || error

  // Adım 3: Doğrulama başarılı
  if (verifySuccess) {
    return (
      <div style={{ width: '100%', maxWidth: 440 }}>
        <div className="ct-card" style={{ padding: '2.5rem', textAlign: 'center' }}>
          <FiCheckCircle style={{ fontSize: '3.5rem', color: '#22c55e', marginBottom: '1rem' }} />
          <h2 style={{ fontSize: '1.5rem', fontWeight: 800, marginBottom: '.75rem' }}>Hesabınız Doğrulandı!</h2>
          <p style={{ color: 'var(--ct-text-muted)', marginBottom: '2rem', lineHeight: 1.6 }}>
            Artık giriş yapabilirsiniz.
          </p>

          {err && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1.25rem' }}>{err}</div>}

          <button
            className="btn-primary-ct"
            style={{ width: '100%', justifyContent: 'center', padding: '.75rem', fontSize: '1rem' }}
            onClick={handleLoginAfterVerify}
            disabled={loading}
          >
            {loading ? 'Giriş yapılıyor…' : 'Giriş Yap'}
          </button>

          {err && (
            <p style={{ marginTop: '1rem', fontSize: '.875rem' }}>
              <Link to="/login" style={{ color: 'var(--ct-secondary)', fontWeight: 700 }}>Giriş sayfasına git</Link>
            </p>
          )}
        </div>
      </div>
    )
  }


  if (registerSuccess) {
    return (
      <div style={{ width: '100%', maxWidth: 440 }}>
        <div className="ct-card" style={{ padding: '2.5rem' }}>
          <div style={{ textAlign: 'center', marginBottom: '1.5rem' }}>
            <FiMail style={{ fontSize: '2.5rem', color: 'var(--ct-secondary)', marginBottom: '.75rem' }} />
            <h2 style={{ fontSize: '1.4rem', fontWeight: 800, marginBottom: '.5rem' }}>E-postanızı Kontrol Edin</h2>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem', lineHeight: 1.6 }}>
              <strong style={{ color: 'var(--ct-text)' }}>{form.email}</strong> adresine<br />
              6 haneli doğrulama kodu gönderdik.
            </p>
          </div>

          {err && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1.25rem' }}>{err}</div>}

          <form onSubmit={handleVerify}>
            <label className="ct-label" style={{ display: 'block', textAlign: 'center', marginBottom: '.75rem' }}>
              Doğrulama Kodunu Girin
            </label>
            <div style={{ display: 'flex', gap: '.5rem', justifyContent: 'center', marginBottom: '1.5rem' }}>
              {code.map((digit, i) => (
                <input
                  key={i}
                  ref={codeRefs[i]}
                  type="text"
                  inputMode="numeric"
                  maxLength={1}
                  value={digit}
                  onChange={e => handleCodeChange(i, e.target.value)}
                  onKeyDown={e => handleCodeKeyDown(i, e)}
                  onPaste={i === 0 ? handleCodePaste : undefined}
                  autoFocus={i === 0}
                  disabled={codeExpired}
                  style={{
                    width: '48px', height: '56px', textAlign: 'center',
                    fontSize: '1.5rem', fontWeight: 800, borderRadius: '8px',
                    border: '2px solid var(--ct-border)',
                    background: 'var(--ct-bg-input)', color: 'var(--ct-text)',
                    outline: 'none', caretColor: 'var(--ct-secondary)',
                    opacity: codeExpired ? .45 : 1,
                    cursor: codeExpired ? 'not-allowed' : 'text',
                  }}
                />
              ))}
            </div>

            <button
              type="submit"
              className="btn-primary-ct"
              style={{ width: '100%', justifyContent: 'center', padding: '.75rem', fontSize: '1rem' }}
              disabled={loading || codeExpired || code.join('').length !== 6}
            >
              {loading ? 'Doğrulanıyor…' : 'Hesabımı Doğrula'}
            </button>
          </form>

          <p style={{ textAlign: 'center', marginTop: '1rem', fontSize: '.875rem', color: codeExpired ? 'var(--ct-primary)' : 'var(--ct-text-muted)' }}>
            {codeExpired
              ? 'Kodun süresi doldu. Yeni bir kod isteyin.'
              : <>Kodun geçerlilik süresi: <strong style={{ color: 'var(--ct-text)' }}>{formatCountdown(secondsLeft)}</strong></>}
          </p>

          <button
            type="button"
            className="btn-outline-ct"
            style={{ width: '100%', justifyContent: 'center', marginTop: '.75rem' }}
            onClick={handleResend}
            disabled={loading || !codeExpired}
          >
            <FiRefreshCw />
            {codeExpired ? 'Yeniden Kod Gönder' : `Yeniden gönder (${formatCountdown(secondsLeft)})`}
          </button>

          <p style={{ textAlign: 'center', marginTop: '1.25rem', color: 'var(--ct-text-muted)', fontSize: '.875rem' }}>
            <button
              onClick={() => dispatch(clearError())}
              style={{ background: 'none', border: 'none', color: 'var(--ct-secondary)', fontWeight: 700, cursor: 'pointer', fontSize: '.875rem' }}
            >
              Geri Dön
            </button>
          </p>
        </div>
      </div>
    )
  }

 
  return (
    <div style={{ width: '100%', maxWidth: 440 }}>
      <div className="ct-card" style={{ padding: '2.5rem' }}>
        <h2 style={{ fontSize: '1.5rem', fontWeight: 800, textAlign: 'center', marginBottom: '.4rem' }}>Hesap Oluştur</h2>
        <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', marginBottom: '2rem', fontSize: '.9rem' }}>CineZone'a katılın</p>

        {err && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1.25rem' }}>{err}</div>}

        <form onSubmit={handleSubmit}>
          <div style={{ marginBottom: '1rem' }}>
            <label className="ct-label">E-posta</label>
            <div style={{ position: 'relative' }}>
              <FiMail style={{ position: 'absolute', left: '.875rem', top: '50%', transform: 'translateY(-50%)', color: 'var(--ct-text-dim)' }} />
              <input type="email" className="ct-input" style={{ paddingLeft: '2.75rem' }} placeholder="ornek@email.com" value={form.email} onChange={e => set('email', e.target.value)} required autoFocus />
            </div>
          </div>

          <div style={{ marginBottom: '1rem' }}>
            <label className="ct-label">Görünen Ad</label>
            <div style={{ position: 'relative' }}>
              <FiUser style={{ position: 'absolute', left: '.875rem', top: '50%', transform: 'translateY(-50%)', color: 'var(--ct-text-dim)' }} />
              <input type="text" className="ct-input" style={{ paddingLeft: '2.75rem' }} placeholder="Adınız" value={form.displayName} onChange={e => set('displayName', e.target.value)} minLength={2} maxLength={50} required />
            </div>
          </div>

          <div style={{ marginBottom: '1rem' }}>
            <label className="ct-label">Şifre</label>
            <div style={{ position: 'relative' }}>
              <FiLock style={{ position: 'absolute', left: '.875rem', top: '50%', transform: 'translateY(-50%)', color: 'var(--ct-text-dim)' }} />
              <input type={showPw ? 'text' : 'password'} className="ct-input" style={{ paddingLeft: '2.75rem', paddingRight: '2.75rem' }} placeholder="En az 6 karakter" value={form.password} onChange={e => set('password', e.target.value)} minLength={6} required />
              <button type="button" onClick={() => setShowPw(p => !p)} style={{ position: 'absolute', right: '.875rem', top: '50%', transform: 'translateY(-50%)', background: 'none', border: 'none', color: 'var(--ct-text-muted)', cursor: 'pointer' }}>
                {showPw ? <FiEyeOff /> : <FiEye />}
              </button>
            </div>
          </div>

          <div style={{ marginBottom: '1.75rem' }}>
            <label className="ct-label">Şifre Tekrar</label>
            <div style={{ position: 'relative' }}>
              <FiLock style={{ position: 'absolute', left: '.875rem', top: '50%', transform: 'translateY(-50%)', color: 'var(--ct-text-dim)' }} />
              <input type={showPw ? 'text' : 'password'} className="ct-input" style={{ paddingLeft: '2.75rem' }} placeholder="Şifrenizi tekrar girin" value={form.confirm} onChange={e => set('confirm', e.target.value)} required />
            </div>
          </div>

          <button type="submit" className="btn-primary-ct" style={{ width: '100%', justifyContent: 'center', padding: '.75rem', fontSize: '1rem' }} disabled={loading}>
            <FiUserPlus /> {loading ? 'Kayıt olunuyor…' : 'Kayıt Ol'}
          </button>
        </form>

        <p style={{ textAlign: 'center', marginTop: '1.5rem', color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>
          Zaten hesabınız var mı?{' '}
          <Link to="/login" style={{ color: 'var(--ct-secondary)', fontWeight: 700 }}>Giriş Yap</Link>
        </p>
      </div>
    </div>
  )
}
