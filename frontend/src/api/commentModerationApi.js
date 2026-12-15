import api from './axiosInstance'

/** Film sayfasında da kullanıldığı için adminApi'den ayrı: ziyaretçi yönetim kodunu indirmesin. */
export const setCommentSpoiler = (id, spoiler) => api.patch(`/admin/comments/${id}/spoiler`, { spoiler })
