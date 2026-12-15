import axios from 'axios'
import { API_BASE_URL, TOKEN_KEY, USER_KEY } from '../utils/constants'

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (res) => res,
  (err) => {
    // Şifre değişirken yolda olan istek eski token'la 401 alabilir; o sırada yeni token
    // kaydedildiyse oturum geçerlidir, kullanıcı atılmaz.
    const sent = err.config?.headers?.Authorization
    const current = localStorage.getItem(TOKEN_KEY)
    const staleRequest = sent && current && sent !== `Bearer ${current}`
    if (err.response?.status === 401 && !staleRequest) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login?expired=1'
      }
    }
    return Promise.reject(err)
  }
)

export default api
