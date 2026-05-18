import request from '@/utils/request'

export function getConversations() {
  return request.get('/chat/conversations')
}

export function getMessages(userId, params = {}) {
  return request.get(`/chat/messages/${userId}`, { params })
}

export function sendMessage(data) {
  return request.post('/chat/send', data)
}
