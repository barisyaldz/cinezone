import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { useSearchParams } from 'react-router-dom'
import { fetchDiscover } from '../../features/videos/videosSlice'
import VideoGrid from '../../components/video/VideoGrid'
import { usePageParam } from '../../hooks/usePageParam'
import AppPagination from '../../components/common/AppPagination'
import { FiSearch } from 'react-icons/fi'
import { useDebounce } from '../../hooks/useDebounce'

export default function BrowsePage() {
  const dispatch = useDispatch()
  const [searchParams] = useSearchParams()
  const { discoverPage, loading } = useSelector(s => s.videos)
  const [query, setQuery] = useState('')
  const [page, setPage] = usePageParam()
  const debouncedQuery = useDebounce(query, 500)

  const genre = searchParams.get('genre') || ''
  const sort = searchParams.get('sort') || 'newest'
  const minRating = searchParams.get('minRating') || undefined
  const maxRating = searchParams.get('maxRating') || undefined
  const fromYear = searchParams.get('fromYear') || undefined
  const toYear = searchParams.get('toYear') || undefined
  const minDuration = searchParams.get('minDuration') || undefined
  const maxDuration = searchParams.get('maxDuration') || undefined

  useEffect(() => {
    dispatch(fetchDiscover({
      query: debouncedQuery || undefined,
      genre: genre || undefined,
      sort,
      minRating,
      maxRating,
      fromYear,
      toYear,
      minDuration,
      maxDuration,
      page,
      size: 20,
    }))
  }, [dispatch, debouncedQuery, genre, sort, minRating, maxRating, fromYear, toYear, minDuration, maxDuration, page])

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header">
        <h1>🎬 Tüm İçerikler</h1>
        <p>
          {genre && <span>Tür: <strong>{genre}</strong> — </span>}
          {discoverPage ? `${discoverPage.totalElements} içerik` : 'İstediğiniz filtreyle en uygun içeriği bulun'}
        </p>
      </div>

      <div style={{ display: 'flex', gap: '1rem', marginBottom: '1.5rem', alignItems: 'center' }}>
        <div className="search-bar" style={{ flex: 1, maxWidth: 480 }}>
          <FiSearch className="search-bar-icon" />
          <input
            className="ct-input"
            placeholder="Film veya dizi ara…"
            value={query}
            onChange={e => { setQuery(e.target.value); if (page) setPage(0, { replace: true }) }}
          />
        </div>
        {discoverPage && (
          <span style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', whiteSpace: 'nowrap' }}>
            {discoverPage.totalElements} sonuç
          </span>
        )}
      </div>

      <VideoGrid videos={discoverPage?.content} loading={loading} />
      <AppPagination page={page} totalPages={discoverPage?.totalPages} onChange={setPage} />
    </div>
  )
}
