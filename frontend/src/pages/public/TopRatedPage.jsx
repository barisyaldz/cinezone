import { useEffect } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchTopRated } from '../../features/videos/videosSlice'
import VideoGrid from '../../components/video/VideoGrid'
import { usePageParam } from '../../hooks/usePageParam'
import AppPagination from '../../components/common/AppPagination'
import { FiStar } from 'react-icons/fi'

export default function TopRatedPage() {
  const dispatch = useDispatch()
  const { topRatedPage, loading } = useSelector(s => s.videos)
  const [page, setPage] = usePageParam()

  useEffect(() => { dispatch(fetchTopRated({ page, size: 24 })) }, [dispatch, page])

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header">
        <h1 style={{ display: 'flex', alignItems: 'center', gap: '.6rem' }}>
          <FiStar color="var(--ct-warning)" /> En Çok Puan Alan İçerikler
        </h1>
        <p>İzleyicilerin en beğendiği filmler ve diziler</p>
      </div>
      <VideoGrid videos={topRatedPage?.content} loading={loading} />
      <AppPagination page={page} totalPages={topRatedPage?.totalPages} onChange={setPage} />
    </div>
  )
}
