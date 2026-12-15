import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchStats } from '../../features/admin/adminSlice'
import AppSpinner from '../../components/common/AppSpinner'
import StatsPieChart from '../../components/charts/StatsPieChart'
import StatsLineChart from '../../components/charts/StatsLineChart'
import api from '../../api/axiosInstance'
import { FiCheckCircle, FiAlertCircle, FiImage, FiFilm, FiTag, FiStar, FiPlay, FiFileText, FiCalendar } from 'react-icons/fi'

export default function AdminStatsPage() {
  const dispatch = useDispatch()
  const { stats, loading } = useSelector(s => s.admin)
  const [quality, setQuality] = useState(null)
  const [qLoading, setQLoading] = useState(true)

  useEffect(() => {
    dispatch(fetchStats())
    api.get('/admin/stats/data-quality')
      .then(r => setQuality(r.data))
      .catch(() => {})
      .finally(() => setQLoading(false))
  }, [dispatch])

  if (loading && !stats) return <AppSpinner text="İstatistikler yükleniyor…" />
  if (!stats) return null

  const userPieLabels = ['Normal Kullanıcılar', 'Adminler', 'Devre Dışı']
  const userPieValues = [stats.enabledUsers - stats.adminUsers, stats.adminUsers, stats.disabledUsers]

  const engLabels = ['Beğeniler', 'Puanlar', 'Yorumlar', 'Watchlist', 'Progress', 'Geçmiş']
  const engValues = [stats.totalLikes, stats.totalRatings, stats.totalComments, stats.totalWatchlistItems, stats.totalProgressRecords, stats.totalWatchHistoryRecords]

  const qualityFields = quality ? [
    { icon: FiImage,    label: 'Poster Eksik',      count: quality.missingPoster,      pct: quality.pctMissingPoster,      ok: quality.total - quality.missingPoster },
    { icon: FiImage,    label: 'Backdrop Eksik',     count: quality.missingBackdrop,    pct: quality.pctMissingBackdrop,    ok: quality.total - quality.missingBackdrop },
    { icon: FiTag,      label: 'Tür Eksik',          count: quality.missingGenre,       pct: quality.pctMissingGenre,       ok: quality.total - quality.missingGenre },
    { icon: FiStar,     label: 'Puan Eksik',         count: quality.missingRating,      pct: quality.pctMissingRating,      ok: quality.total - quality.missingRating },
    { icon: FiPlay,     label: 'Fragman Eksik',      count: quality.missingTrailer,     pct: quality.pctMissingTrailer,     ok: quality.total - quality.missingTrailer },
    { icon: FiFileText, label: 'Açıklama Eksik',     count: quality.missingDescription, pct: quality.pctMissingDescription, ok: quality.total - quality.missingDescription },
    { icon: FiCalendar, label: 'Çıkış Tarihi Eksik', count: quality.missingReleaseDate, pct: quality.pctMissingReleaseDate, ok: quality.total - quality.missingReleaseDate },
  ] : []

  return (
    <div>
      <div className="page-header">
        <h1>📈 İstatistikler</h1>
        <p>Platform aktivite ve içerik istatistikleri</p>
      </div>

    
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(160px, 1fr))', gap: '1rem', marginBottom: '1.5rem' }}>
        {[
          { label: 'Toplam Kullanıcı', value: stats.totalUsers, color: 'var(--ct-primary)' },
          { label: 'Aktif Kullanıcı', value: stats.enabledUsers, color: 'var(--ct-success)' },
          { label: 'Devre Dışı', value: stats.disabledUsers, color: 'var(--ct-danger)' },
          { label: 'Toplam Video', value: stats.totalVideos, color: 'var(--ct-info)' },
          { label: 'Toplam Yorum', value: stats.totalComments, color: 'var(--ct-secondary)' },
          { label: 'Toplam Beğeni', value: stats.totalLikes, color: 'var(--ct-accent)' },
        ].map(item => (
          <div key={item.label} className="ct-card" style={{ padding: '1.25rem', textAlign: 'center' }}>
            <div style={{ fontSize: '1.75rem', fontWeight: 800, color: item.color }}>{Number(item.value).toLocaleString('tr-TR')}</div>
            <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.2rem' }}>{item.label}</div>
          </div>
        ))}
      </div>

     
      <div className="ct-card" style={{ padding: '1.5rem', marginBottom: '1.5rem', border: '1px solid var(--ct-border)' }}>
        <h3 className="ct-section-title" style={{ marginBottom: '1.25rem' }}>
          🗃 Veri Kalitesi — {quality ? `${Number(quality.total).toLocaleString('tr-TR')} film` : '…'}
        </h3>

        {qLoading ? <AppSpinner /> : quality && (
          <>
         
            <div style={{ display: 'flex', gap: '1.5rem', marginBottom: '1.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
                <FiCheckCircle size={20} style={{ color: 'var(--ct-success)' }} />
                <div>
                  <div style={{ fontSize: '1.4rem', fontWeight: 800, color: 'var(--ct-success)' }}>
                    {Number(quality.fullyComplete).toLocaleString('tr-TR')}
                  </div>
                  <div style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)' }}>Tam Veri ({quality.pctComplete}%)</div>
                </div>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
                <FiAlertCircle size={20} style={{ color: 'var(--ct-warning)' }} />
                <div>
                  <div style={{ fontSize: '1.4rem', fontWeight: 800, color: 'var(--ct-warning)' }}>
                    {Number(quality.total - quality.fullyComplete).toLocaleString('tr-TR')}
                  </div>
                  <div style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)' }}>Eksik Alan Var ({(100 - quality.pctComplete).toFixed(1)}%)</div>
                </div>
              </div>
            </div>

           
            <div style={{ overflowX: 'auto' }}>
              <table className="ct-table">
                <thead>
                  <tr>
                    <th>Alan</th>
                    <th>Dolu</th>
                    <th>Eksik</th>
                    <th style={{ width: 220 }}>Doluluk Oranı</th>
                    <th>% Eksik</th>
                  </tr>
                </thead>
                <tbody>
                  {qualityFields.map(f => {
                    const fillPct = 100 - f.pct
                    const barColor = fillPct >= 90 ? 'var(--ct-success)'
                      : fillPct >= 60 ? 'var(--ct-warning)'
                      : 'var(--ct-danger)'
                    return (
                      <tr key={f.label}>
                        <td style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
                          <f.icon size={14} style={{ color: 'var(--ct-text-muted)' }} /> {f.label}
                        </td>
                        <td style={{ color: 'var(--ct-success)', fontWeight: 600 }}>
                          {Number(f.ok).toLocaleString('tr-TR')}
                        </td>
                        <td style={{ color: f.count > 0 ? 'var(--ct-accent)' : 'var(--ct-success)', fontWeight: 600 }}>
                          {Number(f.count).toLocaleString('tr-TR')}
                        </td>
                        <td>
                          <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
                            <div style={{ flex: 1, height: 8, background: 'var(--ct-border)', borderRadius: 99, overflow: 'hidden' }}>
                              <div style={{ width: `${fillPct}%`, height: '100%', background: barColor, borderRadius: 99, transition: 'width .4s' }} />
                            </div>
                            <span style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', width: 38, textAlign: 'right' }}>
                              {fillPct.toFixed(1)}%
                            </span>
                          </div>
                        </td>
                        <td style={{ color: f.pct > 20 ? 'var(--ct-accent)' : 'var(--ct-text-muted)', fontSize: '.88rem' }}>
                          %{f.pct}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>

      {/* Charts */}
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1.5rem', marginBottom: '1.5rem' }}>
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1.25rem' }}>Kullanıcı Dağılımı</h3>
          <StatsPieChart labels={userPieLabels} values={userPieValues} />
        </div>
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1.25rem' }}>Etkileşim İstatistikleri</h3>
          <StatsLineChart labels={engLabels} datasets={[{ label: 'Toplam', data: engValues }]} />
        </div>
      </div>
    </div>
  )
}
