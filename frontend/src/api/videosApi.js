import api from './axiosInstance'

export const getHomeRows = () => api.get('/home/rows')

export const getTrending = (limit = 20) => api.get(`/trending?limit=${limit}`)
export const getGenres = () => api.get('/genres')

export const searchVideos = (query, page = 0, size = 20, sort = 'newest') =>
  api.get(`/videos/search?query=${encodeURIComponent(query)}&page=${page}&size=${size}&sort=${sort}`)

export const getSearchSuggestions = (q) =>
  api.get(`/videos/search/suggestions?q=${encodeURIComponent(q)}`)

export const discoverVideos = (params) => {
  const q = new URLSearchParams()
  const skip = new Set(['page']) 
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') {
      if (k === 'page' && v === 0) return
      q.append(k, v)
    }
  })
  return api.get(`/videos/discover?${q.toString()}`)
}

export const getTopRated = (page = 0, size = 20) =>
  api.get(`/videos/top-rated?page=${page}&size=${size}`)

export const getNewReleases = (page = 0, size = 20) =>
  api.get(`/videos/new-releases?page=${page}&size=${size}`)

export const getByGenre = (genre, page = 0, size = 20, sort = 'rating') =>
  api.get(`/videos/by-genre/${encodeURIComponent(genre)}?page=${page}&size=${size}&sort=${sort}`)

export const getVideoFullDetail = (id) => api.get(`/videos/${id}/full-detail`)
/** Yönetmen, oyuncular, yaş sınırı, Türkçe ve özgün ad. İlk açılışta TMDB beklenebilir. */
export const getVideoExtras = (id) => api.get(`/videos/${id}/extras`)
/** Filmin altyazıları: [{ lang, label, url }]. */
export const getSubtitles = (id) => api.get(`/media/subtitles/${id}`)
export const getVideoComments = (id, page = 0, size = 10) =>
  api.get(`/videos/${id}/comments?page=${page}&size=${size}`)
export const getCommentReplies = (videoId, commentId) =>
  api.get(`/videos/${videoId}/comments/${commentId}/replies`)
