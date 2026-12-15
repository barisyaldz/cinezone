import api from './axiosInstance'

export const getTags = () => api.get('/admin/tags')
export const createTag = (data) => api.post('/admin/tags', data)
export const updateTag = (id, data) => api.put(`/admin/tags/${id}`, data)
export const deleteTag = (id) => api.delete(`/admin/tags/${id}`)
export const uploadTagImage = (file) => {
  const form = new FormData()
  form.append('file', file)
  return api.post('/admin/tags/image', form, { headers: { 'Content-Type': 'multipart/form-data' } })
}

export const getUserTags = (userId) => api.get(`/admin/users/${userId}/tags`)
export const assignTag = (userId, tagId) => api.post(`/admin/users/${userId}/tags/${tagId}`)
export const unassignTag = (userId, tagId) => api.delete(`/admin/users/${userId}/tags/${tagId}`)

export const getMyTags = () => api.get('/me/tags')
export const equipTag = (tagId) => api.put(`/me/tags/${tagId}/equip`)
export const unequipTag = () => api.delete('/me/tags/equipped')
