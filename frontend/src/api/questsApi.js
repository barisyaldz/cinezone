import api from './axiosInstance'

export const getMyQuests = () => api.get('/me/quests')

export const getAdminQuests = () => api.get('/admin/quests')
export const getQuestTypes = () => api.get('/admin/quests/types')
export const createQuest = (data) => api.post('/admin/quests', data)
export const updateQuest = (id, data) => api.put(`/admin/quests/${id}`, data)
export const setQuestActive = (id, active) => api.patch(`/admin/quests/${id}/active`, { active })
export const deleteQuest = (id) => api.delete(`/admin/quests/${id}`)
export const getQuestGenres = () => api.get('/admin/quests/genres')
