import { useEffect } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchNewReleases } from '../../features/videos/videosSlice'
import VideoGrid from '../../components/video/VideoGrid'
import { usePageParam } from '../../hooks/usePageParam'
import AppPagination from '../../components/common/AppPagination'
import { FiCalendar } from 'react-icons/fi'

export default function NewReleasesPage() {
  const dispatch = useDispatch()
  const { newReleasesPage, loading } = useSelector(s => s.videos)
  const [page, setPage] = usePageParam()

  useEffect(() => { dispatch(fetchNewReleases({ page, size: 24 })) }, [dispatch, page])

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header">
        <h1 style={{ display: 'flex', alignItems: 'center', gap: '.6rem' }}>
          <FiCalendar color="var(--ct-secondary)" /> Yeni Çıkanlar
        </h1>
        <p>En son eklenen film ve diziler</p>
      </div>
      <VideoGrid videos={newReleasesPage?.content} loading={loading} />
      <AppPagination page={page} totalPages={newReleasesPage?.totalPages} onChange={setPage} />
    </div>
  )
}
