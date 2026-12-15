import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { FiMonitor, FiStar } from 'react-icons/fi'
import { getUserActivity } from '../../api/adminApi'
import AppBadge from '../common/AppBadge'
import AppPagination from '../common/AppPagination'
import AppSpinner from '../common/AppSpinner'
import { formatDateTime } from '../../utils/restrictions'

const FILM_KINDS = {
  ratings: { empty: 'Hiçbir filme puan vermemiş.', date: 'Puanlama' },
  likes: { empty: 'Hiçbir filmi beğenmemiş.', date: 'Beğeni' },
  watchlist: { empty: 'İzleme listesi boş.', date: 'Eklenme' },
  'must-watch': { empty: 'Mutlaka İzle listesi boş.', date: 'Eklenme' },
  'watch-time': { empty: 'Henüz film izlememiş.', date: 'Son izleme' },
}
const EMPTY = { logins: 'Kayıtlı giriş yok.', reports: 'Yaptığı ya da hakkında yapılan şikâyet yok.' }
const REPORT_TYPES = { COMMENT: 'Yorum', USER: 'Kullanıcı', VIDEO: 'Film', MESSAGE: 'Mesaj' }

export const formatMinutes = (seconds) => {
  const m = Math.floor((seconds || 0) / 60)
  if (m === 0 && seconds > 0) return '1 dk\'dan az'
  return m < 60 ? `${m} dk` : `${Math.floor(m / 60)} sa ${m % 60} dk`
}

/** Yönetici panelindeki kullanıcı sayfasında tek bir etkinlik listesi (puanlar, beğeniler, girişler...). */
export default function UserActivityTab({ userId, kind }) {
  const [data, setData] = useState(null)
  const [page, setPage] = useState(0)
  const [error, setError] = useState(false)

  useEffect(() => {
    let stale = false
    setData(null)
    setError(false)
    getUserActivity(userId, kind, page)
      .then(r => { if (!stale) setData(r.data) })
      .catch(() => { if (!stale) setError(true) })
    return () => { stale = true }
  }, [userId, kind, page])

  if (error) return <div className="ct-alert ct-alert-error">Liste yüklenemedi. Sayfayı yenileyip tekrar deneyin.</div>
  if (!data) return <div className="ct-card"><AppSpinner /></div>

  const film = FILM_KINDS[kind]
  return (
    <div className="ct-card" style={{ padding: '1.5rem' }}>
      {data.content.length === 0 ? (
        <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem 0' }}>{film?.empty || EMPTY[kind]}</p>
      ) : (
        <>
          <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginBottom: '.5rem' }}>Toplam {data.totalElements} kayıt</p>
          {film && data.content.map(f => <FilmRow key={f.videoId} f={f} dateLabel={film.date} />)}
          {kind === 'logins' && data.content.map(l => <LoginRow key={l.id} l={l} />)}
          {kind === 'reports' && data.content.map(r => <ReportRow key={r.id} r={r} />)}
          <AppPagination page={page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
    </div>
  )
}

const rowStyle = { display: 'flex', alignItems: 'center', gap: '1rem', padding: '.65rem 0', borderTop: '1px solid var(--ct-border)' }
const muted = { color: 'var(--ct-text-muted)', fontSize: '.8rem' }

function FilmRow({ f, dateLabel }) {
  const percent = f.watchedSeconds != null && f.durationMinutes
    ? Math.min(100, Math.round(f.watchedSeconds / (f.durationMinutes * 60) * 100)) : null
  return (
    <div style={rowStyle}>
      {f.posterUrl
        ? <img src={f.posterUrl} alt="" loading="lazy" style={{ width: 36, height: 54, objectFit: 'cover', borderRadius: 4, flexShrink: 0 }} />
        : <div style={{ width: 36, height: 54, background: 'var(--ct-border)', borderRadius: 4, flexShrink: 0 }} />}
      <div style={{ flex: 1, minWidth: 0 }}>
        {f.exists
          ? <Link to={`/movies/${f.videoId}`} style={{ fontWeight: 600, fontSize: '.9rem', color: 'var(--ct-text)' }}>{f.title}</Link>
          : <span style={{ fontWeight: 600, fontSize: '.9rem', color: 'var(--ct-text-muted)' }}>{f.title}</span>}
        <div style={muted}>{dateLabel}: {formatDateTime(f.at)}</div>
      </div>
      {f.rating != null && (
        <span style={{ display: 'flex', alignItems: 'center', gap: '.3rem', fontWeight: 800, color: 'var(--ct-warning)', whiteSpace: 'nowrap' }}>
          <FiStar size={14} /> {f.rating}/10
        </span>
      )}
      {f.watchedSeconds != null && (
        <span style={{ textAlign: 'right', whiteSpace: 'nowrap', fontWeight: 700, fontSize: '.9rem' }}>
          {formatMinutes(f.watchedSeconds)}
          {percent != null && <span style={{ ...muted, display: 'block', fontWeight: 400 }}>filmin yüzde {percent} kadarı</span>}
        </span>
      )}
    </div>
  )
}

function LoginRow({ l }) {
  return (
    <div style={rowStyle}>
      <FiMonitor size={16} style={{ color: 'var(--ct-text-muted)', flexShrink: 0 }} />
      <div style={{ flex: 1, minWidth: 0 }}>
        <div style={{ fontWeight: 600, fontSize: '.9rem' }}>{l.device}</div>
        <div style={muted}>{[l.location, l.ipAddress].filter(Boolean).join(' · ')}</div>
      </div>
      <span style={{ ...muted, whiteSpace: 'nowrap' }}>{formatDateTime(l.at)}</span>
    </div>
  )
}

function ReportRow({ r }) {
  return (
    <div style={{ ...rowStyle, display: 'block' }}>
      <div style={{ display: 'flex', gap: '.5rem', alignItems: 'center', flexWrap: 'wrap', marginBottom: '.35rem' }}>
        <AppBadge variant={r.made ? 'blue' : 'red'}>{r.made ? 'Şikâyet etti' : 'Hakkında şikâyet'}</AppBadge>
        <AppBadge variant="gray">{REPORT_TYPES[r.type] || r.type}</AppBadge>
        <AppBadge variant={r.status === 'PENDING' ? 'yellow' : 'green'}>{r.status === 'PENDING' ? 'Bekliyor' : 'Sonuçlandı'}</AppBadge>
        <span style={{ ...muted, marginLeft: 'auto' }}>{formatDateTime(r.at)}</span>
      </div>
      {r.preview && <div style={{ fontSize: '.88rem', fontWeight: 600, overflowWrap: 'anywhere' }}>{r.preview}</div>}
      <div style={{ fontSize: '.86rem', color: 'var(--ct-text-muted)', overflowWrap: 'anywhere' }}>{r.message}</div>
      {r.response && <div style={{ ...muted, marginTop: '.25rem' }}>Yönetici yanıtı: {r.response}</div>}
    </div>
  )
}
