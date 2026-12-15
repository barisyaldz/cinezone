import api from './axiosInstance'

export const login = (data) => api.post('/auth/login', data)
/** Yönetici girişinin ikinci adımı (e-posta kodu). */
export const verifyLogin = (data) => api.post('/auth/login/verify', data)
export const resendLoginCode = (challengeToken) => api.post('/auth/login/resend', { challengeToken })
export const register = (data) => api.post('/auth/register', data)
export const verifyEmailCode = (data) => api.post('/auth/verify-email', data)
export const resendVerification = (data) => api.post('/auth/resend-verification', data)
export const forgotPassword = (data) => api.post('/auth/forgot-password', data)
export const verifyResetCode = (data) => api.post('/auth/verify-reset-code', data)
export const resetPassword = (data) => api.post('/auth/reset-password', data)
