import request from '@/utils/request'

export function submitFeedback(data) {
  return request.post('/feedback', data)
}

export function getFeedbacks(params) {
  return request.get('/feedback/admin', { params })
}

export function replyFeedback(id, reply) {
  return request.put(`/feedback/admin/${id}/reply`, { reply })
}

export function updateFeedbackStatus(id, status) {
  return request.put(`/feedback/admin/${id}/status`, { status })
}
