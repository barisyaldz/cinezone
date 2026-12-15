import api from './axiosInstance'

export const getNotifications = (page = 0, size = 20) =>
  api.get(`/me/notifications?page=${page}&size=${size}`)
export const getUnreadCount = () => api.get('/me/notifications/unread-count')
export const markRead = (id) => api.patch(`/me/notifications/${id}/read`)
export const markAllRead = () => api.patch('/me/notifications/read-all')
