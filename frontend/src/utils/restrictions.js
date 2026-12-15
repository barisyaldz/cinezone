/**
 * Kullanıcının aktif kısıtlamaları (/me/restrictions). Sunucu süresizleri ve en geç biteni
 * önce döndürür; kurallar zaten sunucuda uygulanıyor, burası yalnızca arayüzü kilitler.
 */
const COMMENT_BLOCKING = ['COMMENT_BAN', 'TIMEOUT']
const MESSAGE_BLOCKING = ['MESSAGE_BAN', 'TIMEOUT']

export const commentBlock = (list) => (list || []).find(s => COMMENT_BLOCKING.includes(s.type)) || null
export const messageBlock = (list) => (list || []).find(s => MESSAGE_BLOCKING.includes(s.type)) || null

export function formatDateTime(value) {
  if (!value) return ''
  return new Date(value).toLocaleString('tr-TR', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' })
}

/** "Susturulduğun için 12.10.2026 14:00 tarihine kadar yorum yapamazsın." */
export function restrictionText(s, action) {
  if (!s) return ''
  const who = s.type === 'TIMEOUT' ? 'Susturulduğun için' : `${s.typeLabel} nedeniyle`
  const until = s.expiresAt ? `${formatDateTime(s.expiresAt)} tarihine kadar` : 'süresiz olarak'
  return `${who} ${until} ${action}.${s.reason ? ` Sebep: ${s.reason}` : ''}`
}
