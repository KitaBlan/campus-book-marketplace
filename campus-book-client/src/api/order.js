import request from '@/utils/request'

export function createOrder(data) {
  return request.post('/order', data)
}

export function getOrders(params) {
  return request.get('/order/list', { params })
}

export function getOrderById(id) {
  return request.get(`/order/${id}`)
}

export function updateOrderStatus(id, status) {
  return request.put(`/order/${id}/status`, { status })
}

export function cancelOrder(id) {
  return request.put(`/order/${id}/cancel`)
}

export function createOrdersBatch(bookIds) {
  return request.post('/order/batch', { bookIds })
}

export function getAdminOrders(params) {
  return request.get('/admin/orders', { params })
}
