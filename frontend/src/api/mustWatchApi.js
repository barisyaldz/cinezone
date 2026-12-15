import api from './axiosInstance'

export const checkMustWatch = (videoId) => api.get(`/me/must-watch/check/${videoId}`)
export const addToMustWatch = (videoId) => api.post(`/me/must-watch/${videoId}`)
export const removeFromMustWatch = (videoId) => api.delete(`/me/must-watch/${videoId}`)
