import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { useSearchParams } from 'react-router-dom'
import { fetchSearch } from '../../features/videos/videosSlice'
import VideoGrid from '../../components/video/VideoGrid'
import { usePageParam } from '../../hooks/usePageParam'
import AppPagination from '../../components/common/AppPagination'
import { FiSearch } from 'react-icons/fi'
import { SORT_OPTIONS } from '../../utils/constants'

export default function SearchPage() {
  const dispatch = useDispatch()
  const [searchParams, setSearchParams] = useSearchParams()
  const { searchPage, loading } = useSelector(s => s.videos)
  const [page, setPage] = usePageParam()
  const [sort, setSort] = useState('newest')
  const [query, setQuery] = useState(searchParams.get('q') || '')

  useEffect(() => {
    const q = searchParams.get('q')
    if (q) setQuery(q)
  }, [searchParams])

  useEffect(() => {
    const q = searchParams.get('q')
    if (q) dispatch(fetchSearch({ query: q, page, size: 24, sort }))
  }, [dispatch, searchParams.get('q'), page, sort])

  const handleSearch = (e) => {
    e.preventDefault()
    if (query.trim()) setSearchParams({ q: query.trim() }) // sayfa numarası da sıfırlanır
  }

  const q = searchParams.get('q')

  return (
    <div style={{ padding: '2rem', maxWidth: 1400, margin: '0 auto' }}>
      <div className="page-header">
        <h1>Arama Sonuçları</h1>
        {q && <p>"{q}" için {searchPage?.totalElements ?? 0} sonuç bulundu</p>}
      </div>

      <div style={{ display: 'flex', gap: '1rem', marginBottom: '1.5rem', flexWrap: 'wrap' }}>
        <form onSubmit={handleSearch} style={{ display: 'flex', gap: '.75rem', flex: 1, minWidth: 240 }}>
          <div className="search-bar" style={{ flex: 1 }}>
            <FiSearch className="search-bar-icon" />
            <input className="ct-input" placeholder="Aramayı güncelleyin…" value={query} onChange={e => setQuery(e.target.value)} />
          </div>
          <button type="submit" className="btn-primary-ct"><FiSearch /> Ara</button>
        </form>
        <select className="ct-input" style={{ width: 'auto' }} value={sort} onChange={e => { setSort(e.target.value); setPage(0, { replace: true }) }}>
          {SORT_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
        </select>
      </div>

      {!q ? (
        <div className="empty-state">
          <div className="empty-state-icon"><FiSearch /></div>
          <h3>Bir şey arayın</h3>
          <p>Film veya dizi adı girerek arama yapın.</p>
        </div>
      ) : (
        <>
          <VideoGrid videos={searchPage?.content} loading={loading} />
          <AppPagination page={page} totalPages={searchPage?.totalPages} onChange={setPage} />
        </>
      )}
    </div>
  )
}
