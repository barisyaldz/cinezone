import api from './axiosInstance'

// ---- kullanıcı
export const getSupportCategories = () => api.get('/me/support/categories')
export const getMyTickets = () => api.get('/me/support/tickets')
export const getMyTicketUnreadCount = () => api.get('/me/support/tickets/unread-count')
export const createTicket = (category, subject, message) =>
  api.post('/me/support/tickets', { category, subject, message })
export const getMyTicket = (id) => api.get(`/me/support/tickets/${id}`)
export const replyMyTicket = (id, message) => api.post(`/me/support/tickets/${id}/messages`, { message })
export const closeMyTicket = (id) => api.post(`/me/support/tickets/${id}/close`)

// ---- destek ekibi (ADMIN / SUPERADMIN)
export const getStaffTickets = ({ status, category, page = 0, size = 20 } = {}) => {
  const q = new URLSearchParams({ page, size })
  if (status) q.append('status', status)
  if (category) q.append('category', category)
  return api.get(`/admin/support/tickets?${q.toString()}`)
}
export const getStaffOpenCount = () => api.get('/admin/support/tickets/open-count')
export const getStaffTicket = (id) => api.get(`/admin/support/tickets/${id}`)
export const replyStaffTicket = (id, message) => api.post(`/admin/support/tickets/${id}/messages`, { message })
export const closeStaffTicket = (id) => api.post(`/admin/support/tickets/${id}/close`)
export const getMyStaffCategories = () => api.get('/admin/support/my-categories')

// ---- giriş sayfası (oturum yok; e-posta + şifreyle doğrulanır)
export const getGuestSupportCategories = () => api.get('/auth/support/categories')
export const createGuestTicket = (form) => api.post('/auth/support/tickets', form)

// ---- ekip unvanları (listeyi her ekip üyesi görür, değiştirmek site yöneticisine özel)
export const getStaffRoles = () => api.get('/admin/support/roles')
export const createStaffRole = (role) => api.post('/admin/support/roles', role)
export const updateStaffRole = (id, role) => api.put(`/admin/support/roles/${id}`, role)
export const deleteStaffRole = (id) => api.delete(`/admin/support/roles/${id}`)
export const getSupportStaff = () => api.get('/admin/support/staff')
export const setStaffRoles = (userId, roleIds) => api.put(`/admin/support/staff/${userId}/roles`, roleIds)

/** Hata gövdesinden kullanıcıya gösterilecek Türkçe mesaj. */
export const apiErrorMessage = (err, fallback = 'İşlem başarısız. Lütfen tekrar deneyin.') => {
  const d = err?.response?.data
  if (!err?.response) return 'Sunucuya ulaşılamadı. Bağlantınızı kontrol edin.'
  const field = d?.details && Object.values(d.details).find(v => typeof v === 'string')
  return field || d?.message || fallback
}
