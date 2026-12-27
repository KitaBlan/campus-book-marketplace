import axios from 'axios'
import { ElMessage } from 'element-plus'
import i18n, { currentLocale } from '@/i18n'

const http = axios.create({ baseURL: '/api', timeout: 15000 })

const t = (key) => i18n.global.t(key)

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('bm_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  // 后端按 Accept-Language 返回对应语言的错误消息
  config.headers['Accept-Language'] = currentLocale()
  return config
})

let redirecting = false
http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) return body.data
      ElMessage.error(body.message || t('common.requestFailed'))
      return Promise.reject(new Error(body.message || t('common.requestFailed')))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const message = body?.message || (status === 401 ? t('common.loginRequired') : t('common.networkError'))
    if (status === 401 && !redirecting) {
      redirecting = true
      localStorage.removeItem('bm_token')
      localStorage.removeItem('bm_user')
      const redirect = encodeURIComponent(location.pathname + location.search)
      if (!location.pathname.startsWith('/login')) {
        location.href = `/login?redirect=${redirect}`
      }
      setTimeout(() => { redirecting = false }, 1500)
    } else if (status !== 401) {
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

const api = {
  // 认证
  login: (data) => http.post('/user/login', data),
  register: (data) => http.post('/user/register', data),
  me: () => http.get('/user/me'),
  updateProfile: (data) => http.put('/user/profile', data),
  changePassword: (data) => http.put('/user/password', data),
  logout: () => http.post('/user/logout'),
  userStats: () => http.get('/user/stats'),
  publicUser: (id) => http.get(`/user/${id}`),

  // 书籍
  books: (params) => http.get('/book/list', { params }),
  hotBooks: (limit = 8) => http.get('/book/hot', { params: { limit } }),
  bookDetail: (id) => http.get(`/book/${id}`),
  myBooks: (params) => http.get('/book/my', { params }),
  publishBook: (data) => http.post('/book', data),
  updateBook: (id, data) => http.put(`/book/${id}`, data),
  offShelf: (id) => http.put(`/book/${id}/off-shelf`),
  deleteBook: (id) => http.delete(`/book/${id}`),

  // 分类 / 公告
  categories: () => http.get('/categories'),
  allCategories: () => http.get('/categories/all'),
  announcements: (type) => http.get('/announcements', { params: { type } }),
  publicStats: () => http.get('/public/stats'),

  // 购物车 / 收藏
  cart: () => http.get('/cart'),
  cartCount: () => http.get('/cart/count'),
  addCart: (bookId) => http.post('/cart', { bookId }),
  removeCart: (bookId) => http.delete(`/cart/${bookId}`),
  selectCart: (bookId, selected) => http.put(`/cart/${bookId}/selected`, null, { params: { selected } }),
  favorites: () => http.get('/favorites'),
  toggleFavorite: (bookId) => http.post(`/favorites/${bookId}`),

  // 订单
  createOrders: (data) => http.post('/orders/batch', data),
  orders: (params) => http.get('/orders', { params }),
  orderDetail: (id) => http.get(`/orders/${id}`),
  payOrder: (id) => http.post(`/orders/${id}/pay`),
  shipOrder: (id, data) => http.post(`/orders/${id}/ship`, data || {}),
  orderTracking: (id) => http.get(`/orders/${id}/tracking`),
  receiveOrder: (id) => http.post(`/orders/${id}/receive`),
  completeOrder: (id) => http.post(`/orders/${id}/complete`),
  cancelOrder: (id, reason) => http.post(`/orders/${id}/cancel`, { reason }),

  // 支付
  createPayment: (data) => http.post('/payments', data),
  paymentByOrder: (orderId) => http.get(`/payments/order/${orderId}`),
  mockPay: (paymentNo) => http.post('/payments/mock/pay', { paymentNo }),

  // 售后
  applyAfterSale: (data) => http.post('/after-sales', data),
  afterSales: (params) => http.get('/after-sales', { params }),
  afterSaleDetail: (id) => http.get(`/after-sales/${id}`),
  sellerHandleAfterSale: (id, data) => http.post(`/after-sales/${id}/seller-handle`, data),
  returnShipAfterSale: (id, data) => http.post(`/after-sales/${id}/return-ship`, data),
  escalateAfterSale: (id) => http.post(`/after-sales/${id}/escalate`),
  cancelAfterSale: (id) => http.post(`/after-sales/${id}/cancel`),
  addAfterSaleEvidence: (id, data) => http.post(`/after-sales/${id}/evidence`, data),

  // 实名认证 / 短信
  sendSms: (data) => http.post('/verification/sms', data),
  submitRealName: (data) => http.post('/verification/real-name', data),
  verificationStatus: () => http.get('/verification/status'),

  // 隐私与账号
  recordConsent: (data) => http.post('/privacy/consents', data),
  consents: () => http.get('/privacy/consents'),
  consentStatus: () => http.get('/privacy/consent-status'),
  createExport: () => http.post('/privacy/export'),
  exportStatus: (id) => http.get(`/privacy/export/${id}`),
  downloadExport: (id) => http.get(`/privacy/export/${id}/download`, { responseType: 'blob' }),
  deleteAccount: (data) => http.post('/privacy/delete', data),
  privacyRequests: () => http.get('/privacy/requests'),

  // 举报 / 申诉
  reportContent: (data) => http.post('/reports', data),
  myReports: (params) => http.get('/reports/my', { params }),
  appealContent: (data) => http.post('/appeals', data),
  myAppeals: (params) => http.get('/appeals/my', { params }),

  // 评价
  createReview: (data) => http.post('/reviews', data),
  userReviews: (userId) => http.get(`/reviews/user/${userId}`),
  bookReviews: (bookId) => http.get(`/reviews/book/${bookId}`),
  reviewStats: (userId) => http.get(`/reviews/stats/${userId}`),

  // 聊天 / 通知
  conversations: () => http.get('/chat/conversations'),
  messages: (peerId) => http.get(`/chat/messages/${peerId}`),
  chatUnread: () => http.get('/chat/unread'),
  notifications: (params) => http.get('/notifications', { params }),
  notificationUnread: () => http.get('/notifications/unread-count'),
  readNotification: (id) => http.put(`/notifications/${id}/read`),
  readAllNotifications: () => http.put('/notifications/read-all'),

  // 地址 / 反馈 / 上传
  addresses: () => http.get('/addresses'),
  saveAddress: (data) => http.post('/addresses', data),
  updateAddress: (id, data) => http.put(`/addresses/${id}`, data),
  deleteAddress: (id) => http.delete(`/addresses/${id}`),
  setDefaultAddress: (id) => http.put(`/addresses/${id}/default`),
  submitFeedback: (data) => http.post('/feedback', data),
  myFeedback: (params) => http.get('/feedback/my', { params }),
  uploadImage: (file, scene = 'book') => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/upload/image', form, { headers: { 'Content-Type': 'multipart/form-data' }, params: { scene } })
  },

  // 管理后台
  adminStats: () => http.get('/admin/statistics'),
  adminUsers: (params) => http.get('/admin/users', { params }),
  adminUserStatus: (id, status) => http.put(`/admin/users/${id}/status`, { status }),
  adminBooks: (params) => http.get('/admin/books', { params }),
  adminAuditBook: (id, data) => http.put(`/admin/books/${id}/audit`, data),
  adminOrders: (params) => http.get('/admin/orders', { params }),
  adminScanTimeout: () => http.post('/admin/orders/scan-timeout'),
  adminAuditLogs: (params) => http.get('/admin/audit-logs', { params }),
  adminCategories: () => http.get('/admin/categories'),
  adminSaveCategory: (data) => http.post('/admin/categories', data),
  adminDeleteCategory: (id) => http.delete(`/admin/categories/${id}`),
  adminAnnouncements: () => http.get('/admin/announcements'),
  adminCreateAnnouncement: (data) => http.post('/admin/announcements', data),
  adminUpdateAnnouncement: (id, data) => http.put(`/admin/announcements/${id}`, data),
  adminDeleteAnnouncement: (id) => http.delete(`/admin/announcements/${id}`),
  adminFeedback: (params) => http.get('/admin/feedback', { params }),
  adminReplyFeedback: (id, data) => http.put(`/admin/feedback/${id}/reply`, data),

  // 管理后台 · 治理
  adminAfterSales: (params) => http.get('/admin/after-sales', { params }),
  adminArbitrate: (id, data) => http.post(`/admin/after-sales/${id}/arbitrate`, data),
  adminReviews: (params) => http.get('/admin/reviews', { params }),
  adminModerationAssets: (params) => http.get('/admin/moderation/assets', { params }),
  adminModerationAssetFile: (id) => http.get(`/admin/moderation/assets/${id}/file`, { responseType: 'blob' }),
  adminReviewModerationAsset: (id, data) => http.post(`/admin/moderation/assets/${id}/review`, data),
  adminModerateReview: (id, data) => http.post(`/admin/reviews/${id}/moderate`, data),
  adminReports: (params) => http.get('/admin/reports', { params }),
  adminHandleReport: (id, data) => http.post(`/admin/reports/${id}/handle`, data),
  adminAppeals: (params) => http.get('/admin/appeals', { params }),
  adminHandleAppeal: (id, data) => http.post(`/admin/appeals/${id}/handle`, data),
  adminSensitiveWords: () => http.get('/admin/sensitive-words'),
  adminAddSensitiveWord: (data) => http.post('/admin/sensitive-words', data),
  adminDeleteSensitiveWord: (id) => http.delete(`/admin/sensitive-words/${id}`)
}

export default api
