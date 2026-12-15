import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { useParams } from 'react-router-dom'
import { fetchByGenre } from '../../features/videos/videosSlice'
import VideoGrid from '../../components/video/VideoGrid'
import { usePageParam } from '../../hooks/usePageParam'
import AppPagination from '../../components/common/AppPagination'
import { FiTag } from 'react-icons/fi'
import { SORT_OPTIONS } from '../../utils/constants'

export default function GenrePage() {
  const { genre } = useParams()
  const dispatch = useDispatch()
  const { genrePage, loading } = useSelector(s => s.videos)
  const [page, setPage] = usePageParam()
  const [sort, setSort] = useState('rating')

  useEffect(() => {
    if (genre) dispatch(fetchByGenre({ genre, page, size: 24, sort }))
  }, [dispatch, genre, page, sort])

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <h1 style={{ display: 'flex', alignItems: 'center', gap: '.6rem' }}>
            <FiTag color="var(--ct-primary)" /> {genre}
          </h1>
          <p>"{genre}" türündeki tüm içerikler</p>
        </div>
        <select className="ct-input" style={{ width: 'auto' }} value={sort} onChange={e => { setSort(e.target.value); setPage(0, { replace: true }) }}>
          {SORT_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
        </select>
      </div>
      <VideoGrid videos={genrePage?.content} loading={loading} />
      <AppPagination page={page} totalPages={genrePage?.totalPages} onChange={setPage} />
    </div>
  )
}
