import request from '@/utils/request'

export function createReview(data) {
  return request.post('/review', data)
}

export function getUserReviews(userId) {
  return request.get(`/review/user/${userId}`)
}

export function getReviewByOrderId(orderId) {
  return request.get(`/review/order/${orderId}`)
}
