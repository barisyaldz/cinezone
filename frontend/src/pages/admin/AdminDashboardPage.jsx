import { Link } from 'react-router-dom'
import { useEffect } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchStats } from '../../features/admin/adminSlice'
import { fetchGenres } from '../../features/videos/videosSlice'
import AppSpinner from '../../components/common/AppSpinner'
import StatsPieChart from '../../components/charts/StatsPieChart'
import StatsLineChart from '../../components/charts/StatsLineChart'
import { FiUsers, FiFilm, FiMessageSquare, FiHeart, FiStar, FiBookmark, FiActivity, FiClock } from 'react-icons/fi'

const STAT_CARDS = [
  { key: 'totalUsers', to: '/admin/users', label: 'Toplam Kullanıcı', icon: FiUsers, color: '#7928ca', bg: 'rgba(121,40,202,.15)' },
  { key: 'totalVideos', to: '/admin/videos', label: 'Toplam Video', icon: FiFilm, color: '#3b82f6', bg: 'rgba(59,130,246,.15)' },
  { key: 'totalComments', to: '/admin/comments', label: 'Toplam Yorum', icon: FiMessageSquare, color: '#10b981', bg: 'rgba(16,185,129,.15)' },
  { key: 'totalLikes', label: 'Toplam Beğeni', icon: FiHeart, color: '#e94560', bg: 'rgba(233,69,96,.15)' },
  { key: 'totalRatings', label: 'Toplam Puan', icon: FiStar, color: '#f59e0b', bg: 'rgba(245,158,11,.15)' },
  { key: 'totalWatchlistItems', label: 'Watchlist Eklemeleri', icon: FiBookmark, color: '#a78bfa', bg: 'rgba(167,139,250,.15)' },
  { key: 'totalProgressRecords', label: 'İzleme Kaydı', icon: FiActivity, color: '#06b6d4', bg: 'rgba(6,182,212,.15)' },
  { key: 'totalWatchHistoryRecords', label: 'Geçmiş Kaydı', icon: FiClock, color: '#ec4899', bg: 'rgba(236,72,153,.15)' },
]

export default function AdminDashboardPage() {
  const dispatch = useDispatch()
  const { stats, loading } = useSelector(s => s.admin)

  useEffect(() => { dispatch(fetchStats()) }, [dispatch])

  if (loading && !stats) return <AppSpinner text="İstatistikler yükleniyor…" />

  const pieLabels = ['Aktif Kullanıcılar', 'Devre Dışı', 'Adminler']
  const pieValues = stats ? [
    stats.enabledUsers - stats.adminUsers,
    stats.disabledUsers,
    stats.adminUsers,
  ] : [0, 0, 0]

  const engagementLabels = ['Beğeniler', 'Puanlar', 'Yorumlar', 'Watchlist', 'İlerleme']
  const engagementValues = stats ? [
    stats.totalLikes,
    stats.totalRatings,
    stats.totalComments,
    stats.totalWatchlistItems,
    stats.totalProgressRecords,
  ] : []

  return (
    <div>
      <div className="page-header">
        <h1>📊 Admin Dashboard</h1>
        <p>Platform genel bakışı ve istatistikler</p>
      </div>

      {/* Stats cards */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: '1rem', marginBottom: '2rem' }}>
        {STAT_CARDS.map(({ key, to, label, icon: Icon, color, bg }) => {
          const Card = to ? Link : 'div'
          return (
            <Card key={key} to={to} className="stats-card" style={{ textDecoration: 'none', color: 'inherit' }}>
              <div className="stats-card-icon" style={{ background: bg, color }}>
                <Icon size={24} />
              </div>
              <div>
                <div className="stats-card-value">{stats ? Number(stats[key]).toLocaleString('tr-TR') : '—'}</div>
                <div className="stats-card-label">{label}</div>
              </div>
            </Card>
          )
        })}
      </div>

      
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(340px, 1fr))', gap: '1.5rem' }}>
        <div className="ct-card" style={{ padding: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1.25rem' }}>Kullanıcı Dağılımı</h3>
          <div style={{ maxHeight: 300 }}>
            <StatsPieChart labels={pieLabels} values={pieValues} />
          </div>
        </div>

        <div className="ct-card" style={{ padding: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1.25rem' }}>Etkileşim Özeti</h3>
          <div style={{ maxHeight: 300 }}>
            <StatsLineChart
              labels={engagementLabels}
              datasets={[{ label: 'Toplam', data: engagementValues }]}
            />
          </div>
        </div>
      </div>

     
      <div className="ct-card" style={{ padding: '1.5rem', marginTop: '1.5rem' }}>
        <h3 className="ct-section-title" style={{ marginBottom: '1rem' }}>Hızlı İşlemler</h3>
        <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap' }}>
          <Link to="/admin/videos/new" className="btn-primary-ct">🎬 Yeni Video Ekle</Link>
          <Link to="/admin/reports" className="btn-outline-ct">🚩 Şikâyetleri İncele</Link>
          <Link to="/admin/support" className="btn-outline-ct">🛟 Destek Taleplerine Bak</Link>
        </div>
      </div>
    </div>
  )
}
