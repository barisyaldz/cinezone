import { useEffect } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchTrending } from '../../features/videos/videosSlice'
import VideoGrid from '../../components/video/VideoGrid'
import { FiTrendingUp } from 'react-icons/fi'

export default function TrendingPage() {
  const dispatch = useDispatch()
  const { trendingList, loading } = useSelector(s => s.videos)

  useEffect(() => { dispatch(fetchTrending(50)) }, [dispatch])

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header">
        <h1 style={{ display: 'flex', alignItems: 'center', gap: '.6rem' }}>
          <FiTrendingUp color="var(--ct-primary)" /> Trend İçerikler
        </h1>
        <p>Şu an en çok izlenen filmler ve diziler</p>
      </div>
      <VideoGrid videos={trendingList} loading={loading} />
    </div>
  )
}
