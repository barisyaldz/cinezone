import api from './axiosInstance'

export const getConversations = () => api.get('/me/messages/conversations')
/** En yeni 50 mesaj; before verilirse o mesajdan eski 50. */
export const getMessages = (userId, before) => api.get(`/me/messages/${userId}`, { params: before ? { before } : {} })
export const sendTyping = (userId) => api.post(`/me/messages/${userId}/typing`)
export const sendMessage = (userId, content) => api.post(`/me/messages/${userId}`, { content })
export const deleteMessage = (messageId) => api.delete(`/me/messages/${messageId}`)
export const getUnreadCount = () => api.get('/me/messages/unread-count')
export const blockUser = (userId) => api.post(`/me/messages/block/${userId}`)
export const unblockUser = (userId) => api.delete(`/me/messages/block/${userId}`)
export const isBlocked = (userId) => api.get(`/me/messages/block/${userId}`)
