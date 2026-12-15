import api from './axiosInstance'

export const submitReport = (data) => api.post('/reports', data)
export const getAdminReports = (status, page = 0, size = 20) => {
  const q = new URLSearchParams({ page, size })
  if (status) q.append('status', status)
  return api.get(`/admin/reports?${q}`)
}
export const getAdminReportsPendingCount = () => api.get('/admin/reports/pending-count')
export const resolveReport = (id, responseMessage) => api.patch(`/admin/reports/${id}/resolve`, { responseMessage })
