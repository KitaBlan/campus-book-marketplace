import request from '@/utils/request'

export function addFavorite(bookId) {
  return request.post(`/favorite/${bookId}`)
}

export function removeFavorite(bookId) {
  return request.delete(`/favorite/${bookId}`)
}

export function checkFavorite(bookId) {
  return request.get(`/favorite/check/${bookId}`)
}

export function getFavorites(params) {
  return request.get('/favorite/list', { params })
}
