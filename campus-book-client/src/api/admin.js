import request from '@/utils/request'

export function getUsers(params) {
  return request.get('/admin/users', { params })
}

export function updateUserStatus(id, status) {
  return request.put(`/admin/users/${id}/status`, { status })
}

export function getPendingBooks(params) {
  return request.get('/admin/books/pending', { params })
}

export function getReviewedBooks(params) {
  return request.get('/admin/books/reviewed', { params })
}

export function auditBook(id, data) {
  return request.put(`/admin/books/${id}/audit`, data)
}

export function getStatistics() {
  return request.get('/admin/statistics')
}

export function getCategories() {
  return request.get('/categories')
}

export function createCategory(data) {
  return request.post('/admin/categories', data)
}

export function updateCategory(id, data) {
  return request.put(`/admin/categories/${id}`, data)
}

export function deleteCategory(id) {
  return request.delete(`/admin/categories/${id}`)
}

export function getAnnouncements() {
  return request.get('/admin/announcements')
}

export function createAnnouncement(data) {
  return request.post('/admin/announcements', data)
}

export function updateAnnouncement(id, data) {
  return request.put(`/admin/announcements/${id}`, data)
}

export function deleteAnnouncement(id) {
  return request.delete(`/admin/announcements/${id}`)
}
