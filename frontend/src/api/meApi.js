import api from './axiosInstance'
import { API_BASE_URL, TOKEN_KEY } from '../utils/constants'

export const getMe = () => api.get('/me')
export const updateMe = (data) => api.patch('/me', data)

export const getLibrary = () => api.get('/me/library')

export const getWatchlist = () => api.get('/me/watchlist')
export const addToWatchlist = (videoId) => api.post(`/me/watchlist/${videoId}`)
export const removeFromWatchlist = (videoId) => api.delete(`/me/watchlist/${videoId}`)

export const likeVideo = (videoId) => api.post(`/me/likes/${videoId}`)
export const unlikeVideo = (videoId) => api.delete(`/me/likes/${videoId}`)

export const rateVideo = (videoId, rating) => api.put(`/me/ratings/${videoId}`, { rating })

export const addComment = (videoId, comment) => api.post(`/me/comments/${videoId}`, { comment })
export const addReply = (commentId, comment) => api.post(`/me/replies/${commentId}`, { comment })
export const deleteMyComment = (commentId) => api.delete(`/me/comments/${commentId}`)
export const likeComment = (commentId) => api.post(`/me/comment-likes/${commentId}`)
export const unlikeComment = (commentId) => api.delete(`/me/comment-likes/${commentId}`)

export const saveProgress = (videoId, positionSeconds, durationSeconds) =>
  api.put(`/me/progress/${videoId}`, { positionSeconds, durationSeconds })
export const clearProgress = (videoId) => api.delete(`/me/progress/${videoId}`)

export const getContinueWatching = () => api.get('/me/continue-watching')

export const getWatchHistory = (page = 0, size = 20) =>
  api.get(`/me/watch-history?page=${page}&size=${size}`)
export const deleteWatchHistory = (videoId) => api.delete(`/me/watch-history/${videoId}`)
export const clearWatchHistory = () => api.delete('/me/watch-history')

export const getVideoState = (videoId) => api.get(`/me/videos/${videoId}/state`)

export const getMyStats = () => api.get('/me/stats')

export const uploadAvatar = (file) => {
  const formData = new FormData()
  formData.append('file', file)
  return api.post('/me/avatar/upload', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
}

export const changePassword = (oldPassword, newPassword) =>
  api.patch('/me/password', { oldPassword, newPassword })

/**
 * Film sayfasındaki kilitler: { watchedSeconds, durationSeconds, interactRequiredSeconds, canInteract,
 * mustWatchRequiredSeconds, canMustWatch, myCommentCount, maxComments }.
 * Yorum/beğeni/puan için 20 dk, "Mutlaka İzle" için filmin %75'i gerçekten izlenmiş olmalı.
 */
export const getWatchGate = (videoId) => api.get(`/me/watch-time/${videoId}/gate`)

/** Bu filmden kazanılan süre ve filmin süresi: { totalSeconds, durationSeconds }. */
export const getWatchTime = (videoId) => api.get(`/me/watch-time/${videoId}`)

/** Gerçek izleme süresi: son gönderimden bu yana filmin ekranda oynadığı saniye. */
export const sendWatchTime = (videoId, seconds) => api.post(`/me/watch-time/${videoId}`, { seconds })

/**
 * Sayfa kapanırken/sekme gizlenirken son süreyi kaybetmemek için: keepalive fetch,
 * tarayıcı sayfayı kapatsa da isteği tamamlar (sendBeacon Authorization başlığı taşıyamıyor).
 */
export const sendWatchTimeOnExit = (videoId, seconds) => {
  const token = localStorage.getItem(TOKEN_KEY)
  return fetch(`${API_BASE_URL}/me/watch-time/${videoId}`, {
    method: 'POST',
    keepalive: true,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify({ seconds }),
  }).catch(() => {})
}

/** Aktif kısıtlamalarım (yorum/mesaj yasağı, timeout): ilgili alanlar kilitli gösterilir. */
export const getMyRestrictions = () => api.get('/me/restrictions')

export const editMyComment = (commentId, comment) => api.patch(`/me/comments/${commentId}`, { comment })
/** Yazdığım yorum ve yanıtlar, en yeniden eskiye. */
export const getMyComments = (page = 0, size = 20) => api.get('/me/comments', { params: { page, size } })

/** Hesabıma yapılan son girişler: [{ id, createdAt, ipAddress, location, device }]. */
export const getLoginHistory = () => api.get('/me/login-history')

/** Verilmiş tüm oturumları kapatır. keepCurrent ise bu cihaz için yeni token döner: { token }. */
export const revokeSessions = (keepCurrent) => api.post('/me/sessions/revoke', { keepCurrent })

/** Hesabı kalıcı olarak siler; şifre onayı ister. */
export const deleteMyAccount = (password) => api.delete('/me', { data: { password } })
