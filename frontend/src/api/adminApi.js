import api from './axiosInstance'

export const getAdminStats = () => api.get('/admin/stats')

export const getAdminUsers = (query, page = 0, size = 20) => {
  const q = new URLSearchParams({ page, size })
  if (query) q.append('query', query)
  return api.get(`/admin/users?${q.toString()}`)
}
export const getAdminUser = (id) => api.get(`/admin/users/${id}`)
export const updateUserRole = (id, role) => api.patch(`/admin/users/${id}/role`, { role })
export const updateUserStatus = (id, enabled) => api.patch(`/admin/users/${id}/status`, { enabled })

export const getAdminVideos = (params = {}) => {
  const { query, page = 0, size = 20, genre, sort, minRating, maxRating, fromYear, toYear } = params
  const q = new URLSearchParams({ page, size })
  if (query) q.append('query', query)
  if (genre) q.append('genre', genre)
  if (sort) q.append('sort', sort)
  if (minRating != null && minRating !== '') q.append('minRating', minRating)
  if (maxRating != null && maxRating !== '') q.append('maxRating', maxRating)
  if (fromYear != null && fromYear !== '') q.append('fromYear', fromYear)
  if (toYear != null && toYear !== '') q.append('toYear', toYear)
  return api.get(`/admin/videos?${q.toString()}`)
}
export const replaceGenre = (oldGenre, newGenre) =>
  api.patch('/admin/videos/genres/replace', { oldGenre, newGenre })
export const getAdminVideo = (id) => api.get(`/admin/videos/${id}`)
export const createVideo = (data) => api.post('/admin/videos', data)
export const updateVideo = (id, data) => api.put(`/admin/videos/${id}`, data)
export const deleteVideo = (id) => api.delete(`/admin/videos/${id}`)

export const deleteUser = (id) => api.delete(`/admin/users/${id}`)
export const sendUserMessage = (id, message) => api.post(`/admin/users/${id}/message`, { message })
export const getUserComments = (id, page = 0, size = 20) =>
  api.get(`/admin/users/${id}/comments?page=${page}&size=${size}`)
export const getUserWatchHistory = (id, page = 0, size = 20) =>
  api.get(`/admin/users/${id}/watch-history?page=${page}&size=${size}`)

export const getAdminComments = (page = 0, size = 20, query) => {
  const q = new URLSearchParams({ page, size })
  if (query) q.append('query', query)
  return api.get(`/admin/comments?${q.toString()}`)
}
export const deleteComment = (id) => api.delete(`/admin/comments/${id}`)

/** Kullanıcının etkinliği. kind: ratings, likes, watchlist, must-watch, watch-time, logins, reports. */
export const getUserActivity = (id, kind, page = 0, size = 20) =>
  api.get(`/admin/users/${id}/activity/${kind}`, { params: { page, size } })
export const getUserActivitySummary = (id) => api.get(`/admin/users/${id}/activity/summary`)

/** İşlem geçmişi (yalnız site yöneticisi). Boş süzgeçler gönderilmez. */
export const getAudit = ({ page = 0, size = 25, ...filters } = {}) =>
  api.get('/admin/audit', { params: { page, size, ...Object.fromEntries(Object.entries(filters).filter(([, v]) => v)) } })
export const getAuditFilters = () => api.get('/admin/audit/filters')

// Yaptırımlar: uyarı, yorum/mesaj yasağı, timeout, ban. durationMinutes null = süresiz.
export const getUserSanctions = (userId) => api.get(`/admin/users/${userId}/sanctions`)
export const applySanction = (userId, type, reason, durationMinutes, message = null) =>
  api.post(`/admin/users/${userId}/sanctions`, { type, reason, durationMinutes, message })
export const revokeSanction = (sanctionId, message = null) =>
  api.post(`/admin/sanctions/${sanctionId}/revoke`, { message })
export const listSanctions = ({ filter = 'bans', q = '', page = 0, size = 20 } = {}) =>
  api.get('/admin/sanctions', { params: { filter, q, page, size } })
