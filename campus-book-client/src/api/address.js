import request from '@/utils/request'

export function getAddresses() {
  return request.get('/address')
}

export function getAddressById(id) {
  return request.get(`/address/${id}`)
}

export function createAddress(data) {
  return request.post('/address', data)
}

export function updateAddress(id, data) {
  return request.put(`/address/${id}`, data)
}

export function deleteAddress(id) {
  return request.delete(`/address/${id}`)
}

export function setDefaultAddress(id) {
  return request.put(`/address/${id}/default`)
}
