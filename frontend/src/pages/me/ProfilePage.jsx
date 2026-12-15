import { Link } from 'react-router-dom'
import { useEffect, useRef, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchProfile, updateProfile } from '../../features/me/meSlice'
import AppSpinner from '../../components/common/AppSpinner'
import UserAvatar from '../../components/common/UserAvatar'
import { getMyStats, uploadAvatar } from '../../api/meApi'
import { getMyTags } from '../../api/tagsApi'
import TagBadge from '../../components/common/TagBadge'
import MyTagsCard from '../../components/profile/MyTagsCard'
import AccountSecurityCard from '../../components/profile/AccountSecurityCard'
import { FiUser, FiMail, FiEdit2, FiSave, FiShield, FiClock, FiFilm, FiCamera, FiLock } from 'react-icons/fi'
import ChangePasswordModal from '../../components/common/ChangePasswordModal'

export default function ProfilePage() {
  const dispatch = useDispatch()
  const { profile, loading, error } = useSelector(s => s.me)
  const { user } = useSelector(s => s.auth)
  const [editing, setEditing] = useState(false)
  const [displayName, setDisplayName] = useState('')
  const [saved, setSaved] = useState(false)
  const [stats, setStats] = useState(null)
  const [avatarUploading, setAvatarUploading] = useState(false)
  const [avatarError, setAvatarError] = useState('')
  const fileInputRef = useRef()
  const [pwOpen, setPwOpen] = useState(false)
  const [pwChanged, setPwChanged] = useState(false)

  useEffect(() => { dispatch(fetchProfile()) }, [dispatch])
  useEffect(() => { if (profile) setDisplayName(profile.displayName || '') }, [profile])
  const [tags, setTags] = useState([])
  useEffect(() => {
    getMyStats().then(r => setStats(r.data)).catch(() => {})
    getMyTags().then(r => setTags(r.data)).catch(() => {})
  }, [])

  const equippedTag = tags.find(t => t.equipped)

  const handleSave = async () => {
    await dispatch(updateProfile({ displayName }))
    setSaved(true); setEditing(false)
    setTimeout(() => setSaved(false), 3000)
  }

  const handleAvatarClick = () => fileInputRef.current?.click()

  const handleAvatarChange = async (e) => {
    const file = e.target.files?.[0]
    if (!file) return
    setAvatarUploading(true)
    setAvatarError('')
    try {
      await uploadAvatar(file)
      dispatch(fetchProfile())
    } catch (err) {
      setAvatarError(err.response?.data?.message || 'Yükleme başarısız')
    } finally {
      setAvatarUploading(false)
      e.target.value = ''
    }
  }

  // "Şifreniz 24 gün önce değiştirildi"
  const passwordAgeText = () => {
    const daysSince = (iso) => Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 86400000))
    const ago = (d) => d === 0 ? 'bugün' : `${d} gün önce`
    if (profile?.passwordChangedAt) return `Şifreniz ${ago(daysSince(profile.passwordChangedAt))} değiştirildi.`
    if (profile?.createdAt) return `Şifrenizi hesabınızı açtığınızdan beri (${ago(daysSince(profile.createdAt))}) değiştirmediniz.`
    return null
  }

  const formatWatchTime = (minutes) => {
    if (!minutes) return '0 dk'
    if (minutes < 60) return `${minutes} dk`
    const h = Math.floor(minutes / 60)
    const m = minutes % 60
    return m > 0 ? `${h} sa ${m} dk` : `${h} sa`
  }

  if (loading && !profile) return <AppSpinner text="Profil yükleniyor…" />

  return (
    <div style={{ padding: '2rem', maxWidth: 700, margin: '0 auto' }}>
      <div className="page-header">
        <h1>Profilim</h1>
        <p>Hesap bilgilerinizi görüntüleyin ve güncelleyin</p>
      </div>

      {saved && <div className="ct-alert ct-alert-success" style={{ marginBottom: '1.5rem' }}>✅ Profil başarıyla güncellendi</div>}
      {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1.5rem' }}>{error}</div>}

      {/* Profil kartı */}
      <div className="ct-card" style={{ padding: '2rem', marginBottom: '1.5rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '1.5rem', marginBottom: '2rem' }}>
          <div style={{ position: 'relative', flexShrink: 0 }}>
            <UserAvatar avatarUrl={profile?.avatarUrl} displayName={profile?.displayName} size={80} fontSize={28} />
            <button
              onClick={handleAvatarClick}
              disabled={avatarUploading}
              title="Avatar değiştir"
              style={{
                position: 'absolute', bottom: 0, right: 0,
                width: 26, height: 26, borderRadius: '50%',
                background: 'var(--ct-primary)', color: '#fff',
                border: '2px solid var(--ct-bg-card)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
                cursor: 'pointer', padding: 0,
              }}
            >
              {avatarUploading ? <div className="ct-spinner" style={{ width: 14, height: 14, borderWidth: 2 }} /> : <FiCamera size={13} />}
            </button>
            <input ref={fileInputRef} type="file" accept="image/jpeg,image/png,image/gif,image/webp" style={{ display: 'none' }} onChange={handleAvatarChange} />
          </div>
          <div>
            <h2 style={{ fontSize: '1.4rem', fontWeight: 800 }}>{profile?.displayName || 'Kullanıcı'}</h2>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>{profile?.email}</p>
            <Link to={`/users/${user?.id}`} style={{ display: 'inline-block', fontSize: '.82rem', fontWeight: 600, color: 'var(--ct-secondary)', marginTop: '.2rem' }}>
              Herkese açık profilimi gör
            </Link>
            {user?.role === 'ADMIN' && <span className="ct-badge ct-badge-purple" style={{ marginTop: '.3rem' }}><FiShield size={11} /> Admin</span>}
            {equippedTag && (
              <div style={{ marginTop: '.4rem' }}><TagBadge tag={equippedTag} /></div>
            )}
          </div>
        </div>

        {avatarError && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem', fontSize: '.88rem' }}>{avatarError}</div>}

        <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
          <div>
            <label className="ct-label"><FiMail size={13} /> E-posta</label>
            <input className="ct-input" value={profile?.email || ''} disabled style={{ opacity: .6, cursor: 'not-allowed' }} />
          </div>
          <div>
            <label className="ct-label"><FiUser size={13} /> Görünen Ad</label>
            {editing ? (
              <div style={{ display: 'flex', gap: '.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
                <input className="ct-input" value={displayName} onChange={e => setDisplayName(e.target.value)} minLength={2} maxLength={50} autoFocus style={{ flex: '1 1 200px', minWidth: 0 }} />
                <button className="btn-primary-ct" onClick={handleSave} disabled={loading} style={{ flexShrink: 0 }}><FiSave /> Kaydet</button>
                <button className="btn-ghost-ct" onClick={() => setEditing(false)} style={{ flexShrink: 0 }}>İptal</button>
              </div>
            ) : (
              <div style={{ display: 'flex', gap: '.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
                <input className="ct-input" value={profile?.displayName || ''} disabled style={{ opacity: .6, flex: '1 1 200px', minWidth: 0 }} />
                <button className="btn-outline-ct" onClick={() => setEditing(true)} style={{ flexShrink: 0 }}><FiEdit2 /> Düzenle</button>
                <button className="btn-outline-ct" onClick={() => setPwOpen(true)} style={{ flexShrink: 0 }}><FiLock /> Şifre Değiştir</button>
              </div>
            )}
          </div>
          <div>
            <label className="ct-label"><FiLock size={13} /> Şifre</label>
            {pwChanged && <div className="ct-alert ct-alert-success" style={{ marginBottom: '.5rem', fontSize: '.88rem' }}>Şifreniz başarıyla değiştirildi.</div>}
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>{passwordAgeText()}</p>
          </div>
        </div>
      </div>

    
      <MyTagsCard tags={tags} onChange={setTags} />

      {stats && (
        <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1rem' }}>İzleme İstatistikleri</h3>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(150px, 1fr))', gap: '1rem' }}>
            <div style={{ background: 'var(--ct-bg-elevated)', borderRadius: 'var(--ct-radius-sm)', padding: '1rem', textAlign: 'center' }}>
              <FiFilm size={22} style={{ color: 'var(--ct-primary)', marginBottom: '.4rem' }} />
              <div style={{ fontSize: '1.5rem', fontWeight: 800 }}>{stats.totalFilmsWatched}</div>
              <div style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>Film İzlendi</div>
            </div>
            <div style={{ background: 'var(--ct-bg-elevated)', borderRadius: 'var(--ct-radius-sm)', padding: '1rem', textAlign: 'center' }}>
              <FiClock size={22} style={{ color: 'var(--ct-secondary)', marginBottom: '.4rem' }} />
              <div style={{ fontSize: '1.5rem', fontWeight: 800 }}>{formatWatchTime(stats.totalWatchTimeMinutes)}</div>
              <div style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>Toplam İzleme</div>
            </div>
            {stats.favoriteGenre && (
              <div style={{ background: 'var(--ct-bg-elevated)', borderRadius: 'var(--ct-radius-sm)', padding: '1rem', textAlign: 'center' }}>
                <div style={{ fontSize: '1.3rem', marginBottom: '.4rem' }}>🎭</div>
                <div style={{ fontSize: '1rem', fontWeight: 700, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{stats.favoriteGenre}</div>
                <div style={{ color: 'var(--ct-text-muted)', fontSize: '.8rem' }}>Favori Tür</div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Site yöneticisi hesabı silinemez (sunucu da reddeder). */}
      <AccountSecurityCard canDelete={user?.role !== 'SUPERADMIN'} />

      <ChangePasswordModal
        open={pwOpen}
        onClose={() => setPwOpen(false)}
        onChanged={() => { setPwChanged(true); dispatch(fetchProfile()); setTimeout(() => setPwChanged(false), 4000) }}
      />
    </div>
  )
}
