import { createRouter, createWebHistory } from 'vue-router'
import i18n from '@/i18n'
import { useUserStore } from '@/stores/user'

const routes = [
  { path: '/', name: 'home', component: () => import('@/views/Home.vue'), meta: { titleKey: 'route.home' } },
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue'), meta: { titleKey: 'route.login', guest: true } },
  { path: '/register', name: 'register', component: () => import('@/views/Register.vue'), meta: { titleKey: 'route.register', guest: true } },
  { path: '/books', name: 'books', component: () => import('@/views/BookList.vue'), meta: { titleKey: 'route.books' } },
  { path: '/book/:id', name: 'bookDetail', component: () => import('@/views/BookDetail.vue'), meta: { titleKey: 'route.bookDetail' } },
  { path: '/publish', name: 'publish', component: () => import('@/views/Publish.vue'), meta: { titleKey: 'route.publish', auth: true } },
  { path: '/book/:id/edit', name: 'bookEdit', component: () => import('@/views/Publish.vue'), meta: { titleKey: 'route.bookEdit', auth: true } },
  { path: '/cart', name: 'cart', component: () => import('@/views/Cart.vue'), meta: { titleKey: 'route.cart', auth: true } },
  { path: '/orders', name: 'orders', component: () => import('@/views/Orders.vue'), meta: { titleKey: 'route.orders', auth: true } },
  { path: '/chat', name: 'chat', component: () => import('@/views/Chat.vue'), meta: { titleKey: 'route.chat', auth: true } },
  { path: '/notifications', name: 'notifications', component: () => import('@/views/Notifications.vue'), meta: { titleKey: 'route.notifications', auth: true } },
  { path: '/favorites', name: 'favorites', component: () => import('@/views/Favorites.vue'), meta: { titleKey: 'route.favorites', auth: true } },
  { path: '/profile', name: 'profile', component: () => import('@/views/Profile.vue'), meta: { titleKey: 'route.profile', auth: true } },
  { path: '/addresses', name: 'addresses', component: () => import('@/views/Addresses.vue'), meta: { titleKey: 'route.addresses', auth: true } },
  { path: '/my-books', name: 'myBooks', component: () => import('@/views/MyBooks.vue'), meta: { titleKey: 'route.myBooks', auth: true } },
  {
    path: '/admin',
    component: () => import('@/views/admin/AdminLayout.vue'),
    meta: { auth: true, admin: true },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', component: () => import('@/views/admin/Dashboard.vue'), meta: { titleKey: 'route.admin.dashboard' } },
      { path: 'users', component: () => import('@/views/admin/Users.vue'), meta: { titleKey: 'route.admin.users' } },
      { path: 'books', component: () => import('@/views/admin/BookAudit.vue'), meta: { titleKey: 'route.admin.books' } },
      { path: 'orders', component: () => import('@/views/admin/AdminOrders.vue'), meta: { titleKey: 'route.admin.orders' } },
      { path: 'categories', component: () => import('@/views/admin/Categories.vue'), meta: { titleKey: 'route.admin.categories' } },
      { path: 'announcements', component: () => import('@/views/admin/Announcements.vue'), meta: { titleKey: 'route.admin.announcements' } },
      { path: 'after-sales', component: () => import('@/views/admin/AfterSales.vue'), meta: { titleKey: 'route.admin.afterSales' } },
      { path: 'reviews', component: () => import('@/views/admin/ReviewModeration.vue'), meta: { titleKey: 'route.admin.reviews' } },
      { path: 'moderation', component: () => import('@/views/admin/ImageModeration.vue'), meta: { titleKey: 'route.admin.moderation' } },
      { path: 'reports', component: () => import('@/views/admin/Reports.vue'), meta: { titleKey: 'route.admin.reports' } },
      { path: 'sensitive-words', component: () => import('@/views/admin/SensitiveWords.vue'), meta: { titleKey: 'route.admin.sensitiveWords' } },
      { path: 'feedback', component: () => import('@/views/admin/Feedback.vue'), meta: { titleKey: 'route.admin.feedback' } },
      { path: 'logs', component: () => import('@/views/admin/AuditLogs.vue'), meta: { titleKey: 'route.admin.logs' } }
    ]
  },
  { path: '/:pathMatch(.*)*', name: 'notFound', component: () => import('@/views/NotFound.vue'), meta: { titleKey: 'route.notFound' } }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.afterEach((to) => {
  const key = to.meta?.titleKey
  const site = i18n.global.t('shell.officialName')
  document.title = key ? `${i18n.global.t(key)} · ${site}` : site
})

router.beforeEach((to) => {
  const store = useUserStore()
  if (to.meta.auth && !store.isLogin) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin && !store.isAdmin) {
    return { path: '/' }
  }
  if (to.meta.guest && store.isLogin) {
    return { path: '/' }
  }
  return true
})

export default router
