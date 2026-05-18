import request from '@/utils/request'

export function getCart() {
  return request.get('/cart')
}

export function addToCart(bookId) {
  return request.post(`/cart/${bookId}`)
}

export function removeFromCart(bookId) {
  return request.delete(`/cart/${bookId}`)
}

export function clearCart() {
  return request.delete('/cart/clear')
}
