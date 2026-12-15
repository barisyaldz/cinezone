import api from './axiosInstance'

export const getUserProfile = (userId) => api.get(`/users/${userId}`)
