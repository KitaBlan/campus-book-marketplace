import request from '@/utils/request'

export function uploadImage(formData) {
  return request.post('/file/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}
