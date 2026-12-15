export const API_BASE_URL = '/api'
export const TOKEN_KEY = 'jw_token'
export const USER_KEY = 'jw_user'

export const SORT_OPTIONS = [
  { value: 'newest', label: 'En Yeni (Çıkış Tarihi)' },
  { value: 'oldest', label: 'En Eski (Çıkış Tarihi)' },
  { value: 'rating', label: 'En Yüksek Puan' },
  { value: 'title', label: 'A-Z' },
  { value: 'shortest', label: 'En Kısa Süre' },
  { value: 'longest', label: 'En Uzun Süre' },
]

/** Görseli olmayan ya da yüklenemeyen filmler için; dış siteye istek atmaz. */
const placeholder = (w, h, text) => `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}"><rect width="100%" height="100%" fill="#1a1a2e"/><text x="50%" y="50%" fill="#a78bfa" font-family="sans-serif" font-size="${Math.round(w / 13)}" text-anchor="middle">${text}</text></svg>`)}`
export const PLACEHOLDER_POSTER = placeholder(300, 450, 'Afiş yok')
export const PLACEHOLDER_BACKDROP = placeholder(1280, 720, '')
