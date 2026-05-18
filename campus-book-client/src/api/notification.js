import request from '@/utils/request'

export function getNotifications(params) {
  return request.get('/notification', { params })
}

export function getUnreadCount() {
  return request.get('/notification/unread-count')
}

export function markAsRead(id) {
  return request.put(`/notification/${id}/read`)
}
