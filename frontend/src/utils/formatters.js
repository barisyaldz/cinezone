export function formatDate(dateStr) {
  if (!dateStr) return 'Tarih bilinmiyor'
  const d = new Date(dateStr)
  return d.toLocaleDateString('tr-TR', { year: 'numeric', month: 'long', day: 'numeric' })
}

export function formatYear(dateStr) {
  if (!dateStr) return '—'
  return new Date(dateStr).getFullYear()
}

export function formatRating(rating) {
  if (rating == null) return '—'
  return Number(rating).toFixed(1)
}

export function formatDuration(seconds) {
  if (!seconds) return '0:00'
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  const s = Math.floor(seconds % 60)
  if (h > 0) return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
  return `${m}:${String(s).padStart(2, '0')}`
}

export function formatPositionLabel(positionSeconds) {
  if (!positionSeconds || positionSeconds <= 0) return null
  const h = Math.floor(positionSeconds / 3600)
  const m = Math.floor((positionSeconds % 3600) / 60)
  if (h > 0 && m > 0) return `${h}sa ${m}dk`
  if (h > 0) return `${h} saat`
  if (m > 0) return `${m} dakika`
  return `${positionSeconds} saniye`
}

export function formatProgressPercent(position, duration) {
  if (!position || !duration) return 0
  return Math.min(Math.round((position / duration) * 100), 100)
}

/**
 * Filmin devam edeceği saniye; baştan başlamalıysa 0. Yeni başlanmış (ilk 10 sn) ve
 * bitmiş sayılan (son %5, jenerik) filmler baştan başlar.
 */
export function resumePosition(progress) {
  const { positionSeconds: position, durationSeconds: duration } = progress || {}
  if (!position || position < 10) return 0
  if (duration && position >= duration * 0.95) return 0
  return position
}

export function formatTimeAgo(dateStr) {
  if (!dateStr) return ''
  const now = new Date()
  const d = new Date(dateStr)
  const diffMs = now - d
  const diffSec = Math.floor(diffMs / 1000)
  const diffMin = Math.floor(diffSec / 60)
  const diffHour = Math.floor(diffMin / 60)
  const diffDay = Math.floor(diffHour / 24)
  if (diffDay > 30) return formatDate(dateStr)
  if (diffDay > 0) return `${diffDay} gün önce`
  if (diffHour > 0) return `${diffHour} saat önce`
  if (diffMin > 0) return `${diffMin} dakika önce`
  return 'Az önce'
}

export function truncate(str, n = 120) {
  if (!str) return ''
  return str.length > n ? str.slice(0, n) + '…' : str
}

/** 14:05 */
export function formatClock(dateStr) {
  return dateStr ? new Date(dateStr).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }) : ''
}

const daysAgo = (dateStr) => {
  const midnight = (d) => new Date(d.getFullYear(), d.getMonth(), d.getDate())
  return Math.round((midnight(new Date()) - midnight(new Date(dateStr))) / 86400000)
}

/** Sohbetteki gün ayracı: Bugün, Dün ya da tarih. */
export function formatDayLabel(dateStr) {
  const days = daysAgo(dateStr)
  if (days <= 0) return 'Bugün'
  return days === 1 ? 'Dün' : formatDate(dateStr)
}

/** Sohbet listesi: bugünse saat, dünse "Dün", daha eskiyse kısa tarih. */
export function formatListTime(dateStr) {
  if (!dateStr) return ''
  const days = daysAgo(dateStr)
  if (days <= 0) return formatClock(dateStr)
  return days === 1 ? 'Dün' : new Date(dateStr).toLocaleDateString('tr-TR')
}
