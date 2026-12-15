import { Suspense, useEffect, useState } from 'react'
import { useParams, Link, useNavigate } from 'react-router-dom'
import { FiUser, FiStar, FiMessageSquare, FiHeart, FiBookmark, FiAward, FiSend, FiEdit2, FiShield } from 'react-icons/fi'
import { getUserProfile } from '../../api/usersApi'
import AppSpinner from '../../components/common/AppSpinner'
import { usePageTitle } from '../../hooks/usePageTitle'
import UserAvatar from '../../components/common/UserAvatar'
import { formatRating } from '../../utils/formatters'
import { PLACEHOLDER_POSTER } from '../../utils/constants'
import { useSelector } from 'react-redux'
import TagBadge from '../../components/common/TagBadge'
import { lazyPage } from '../../utils/lazyPage'

// Yalnız yöneticiye indirilir; ziyaretçinin dosyasında yönetim kodu bulunmaz.
const ModerationPanel = lazyPage(() => import('../../components/admin/ModerationPanel'))

const TITLE_STYLES = {
  'Site Yöneticisi': { variant: 'yellow', icon: <FiAward size={11} /> },
  'Admin':            { variant: 'purple', icon: <FiUser size={11} /> },
  'Efsane İzleyici': { variant: 'yellow', icon: <FiAward size={11} /> },
  'Sinema Gurmesi':   { variant: 'purple', icon: <FiStar size={11} /> },
  'Film Tutkunu':     { variant: 'blue',   icon: <FiStar size={11} /> },
  'Film Sevdalısı':   { variant: 'green',  icon: <FiHeart size={11} /> },
  'Meraklı İzleyici':{ variant: 'blue',   icon: <FiMessageSquare size={11} /> },
  'Yeni Üye':         { variant: 'gray',   icon: <FiUser size={11} /> },
}

function TitleBadge({ title }) {
  if (!title) return null
  const style = TITLE_STYLES[title] || { variant: 'gray', icon: null }
  return (
    <span className={`ct-badge ct-badge-${style.variant}`} style={{ display: 'inline-flex', alignItems: 'center', gap: '.3rem', marginTop: '.35rem' }}>
      {style.icon} {title}
    </span>
  )
}

export default function UserProfilePage() {
  const { userId } = useParams()
  const navigate = useNavigate()
  const { user: currentUser, token } = useSelector(s => s.auth)
  const [profile, setProfile] = useState(null)
  usePageTitle(profile?.displayName)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    setLoading(true)
    getUserProfile(userId)
      .then(res => setProfile(res.data))
      .catch(() => setError('Profil bulunamadı'))
      .finally(() => setLoading(false))
  }, [userId])

  const isOwnProfile = token && currentUser && String(currentUser.id) === String(userId)
  // Yönetim kartı yalnızca adminlere ve başkasının profilinde; yetki sunucuda da kontrol ediliyor.
  const isAdmin = !!token && (currentUser?.role === 'ADMIN' || currentUser?.role === 'SUPERADMIN')

  if (loading) return <AppSpinner text="Profil yükleniyor…" />
  if (error) return <div className="ct-alert ct-alert-error" style={{ margin: '2rem' }}>{error}</div>
  if (!profile) return null

  const equippedTag = profile.tags?.find(t => t.equipped)
  const joined = profile.createdAt
    ? new Date(profile.createdAt).toLocaleDateString('tr-TR', { year: 'numeric', month: 'long' })
    : null

  return (
    <div style={{ padding: '2rem', maxWidth: 900, margin: '0 auto' }}>
      <div className="page-header"><h1>Kullanıcı Profili</h1></div>

      {/* Header */}
      <div className="ct-card" style={{ padding: '2rem', marginBottom: '1.5rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '1.5rem', marginBottom: '1.5rem', flexWrap: 'wrap' }}>
          <UserAvatar avatarUrl={profile.avatarUrl} displayName={profile.displayName} size={80} fontSize={28} />
          <div style={{ flex: 1 }}>
            <h2 style={{ fontSize: '1.4rem', fontWeight: 800, marginBottom: '.1rem' }}>{profile.displayName || 'Kullanıcı'}</h2>
            <TitleBadge title={profile.title} />
            {equippedTag && <div style={{ marginTop: '.5rem' }}><TagBadge tag={equippedTag} /></div>}
            {joined && <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginTop: '.35rem' }}>Katıldı: {joined}</p>}
          </div>
          {isOwnProfile && (
            <button className="btn-outline-ct" onClick={() => navigate('/profile')} style={{ flexShrink: 0 }}>
              <FiEdit2 size={15} /> Profili Düzenle
            </button>
          )}
          {isAdmin && !isOwnProfile && (
            <button className="btn-outline-ct" onClick={() => navigate(`/admin/users/${userId}`)} style={{ flexShrink: 0 }}>
              <FiShield size={15} /> Admin Panelinde Aç
            </button>
          )}
          {token && !isOwnProfile && (
            <button
              className="btn-primary-ct"
              onClick={() => navigate(`/messages/${userId}`)}
              style={{ flexShrink: 0 }}
            >
              <FiSend size={15} /> Mesaj Gönder
            </button>
          )}
        </div>

        {/* Stats */}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(130px, 1fr))', gap: '1rem' }}>
          {[
            { icon: FiStar, value: profile.ratingCount, label: 'Puanlama', color: 'var(--ct-warning)' },
            { icon: FiMessageSquare, value: profile.commentCount, label: 'Yorum', color: 'var(--ct-info)' },
            { icon: FiHeart, value: profile.likeCount, label: 'Beğeni', color: 'var(--ct-accent)' },
          ].map(({ icon: Icon, value, label, color }) => (
            <div key={label} className="ct-card" style={{ padding: '1rem', textAlign: 'center' }}>
              <Icon size={22} style={{ color, marginBottom: '.4rem' }} />
              <div style={{ fontSize: '1.4rem', fontWeight: 800 }}>{value}</div>
              <div style={{ color: 'var(--ct-text-muted)', fontSize: '.82rem' }}>{label}</div>
            </div>
          ))}
        </div>
      </div>

      {isAdmin && !isOwnProfile && <Suspense fallback={<AppSpinner />}><ModerationPanel userId={userId} /></Suspense>}

      {profile.tags?.length > 0 && (
        <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1rem', display: 'flex', alignItems: 'center', gap: '.5rem' }}>
            <FiAward style={{ color: 'var(--ct-secondary)' }} /> Kazandığı Unvanlar ({profile.tags.length})
          </h3>
          <div style={{ display: 'flex', gap: '.45rem', flexWrap: 'wrap' }}>
            {profile.tags.map(t => <TagBadge key={t.id} tag={t} />)}
          </div>
        </div>
      )}

      {profile.mustWatchList?.length > 0 && (
        <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1rem', display: 'flex', alignItems: 'center', gap: '.5rem' }}>
            <FiBookmark style={{ color: 'var(--ct-secondary)' }} /> Mutlaka İzlemelisin
          </h3>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(110px, 1fr))', gap: '1rem' }}>
            {profile.mustWatchList.map(m => (
              <Link key={m.videoId} to={`/movies/${m.videoId}`} style={{ textDecoration: 'none', color: 'inherit' }}>
                <div style={{ borderRadius: 'var(--ct-radius)', overflow: 'hidden', border: '1px solid var(--ct-border)', transition: 'transform .15s' }}
                  onMouseEnter={e => e.currentTarget.style.transform = 'scale(1.03)'}
                  onMouseLeave={e => e.currentTarget.style.transform = 'scale(1)'}>
                  <img src={m.posterUrl || PLACEHOLDER_POSTER} alt={m.videoTitle}
                    style={{ width: '100%', aspectRatio: '2/3', objectFit: 'cover', display: 'block' }}
                    onError={e => { e.target.src = PLACEHOLDER_POSTER }} />
                  <div style={{ padding: '.4rem .5rem' }}>
                    <div style={{ fontSize: '.76rem', fontWeight: 600, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{m.videoTitle}</div>
                  </div>
                </div>
              </Link>
            ))}
          </div>
        </div>
      )}

    
      {profile.recentRatings?.length > 0 && (
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1rem' }}>Son Puanlamalar</h3>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(110px, 1fr))', gap: '1rem' }}>
            {profile.recentRatings.map(r => (
              <Link key={r.videoId} to={`/movies/${r.videoId}`} style={{ textDecoration: 'none', color: 'inherit' }}>
                <div style={{ borderRadius: 'var(--ct-radius)', overflow: 'hidden', border: '1px solid var(--ct-border)', transition: 'transform .15s' }}
                  onMouseEnter={e => e.currentTarget.style.transform = 'scale(1.03)'}
                  onMouseLeave={e => e.currentTarget.style.transform = 'scale(1)'}>
                  <img src={r.posterUrl || PLACEHOLDER_POSTER} alt={r.videoTitle}
                    style={{ width: '100%', aspectRatio: '2/3', objectFit: 'cover', display: 'block' }}
                    onError={e => { e.target.src = PLACEHOLDER_POSTER }} />
                  <div style={{ padding: '.4rem .5rem' }}>
                    <div style={{ fontSize: '.76rem', fontWeight: 600, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{r.videoTitle}</div>
                    <div style={{ fontSize: '.75rem', color: 'var(--ct-warning)', display: 'flex', alignItems: 'center', gap: '.2rem', marginTop: '.2rem' }}>
                      <FiStar size={11} /> {r.rating}/10
                    </div>
                  </div>
                </div>
              </Link>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}
