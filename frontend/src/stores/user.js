import { defineStore } from 'pinia'
import api from '@/api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('bm_token') || '',
    user: JSON.parse(localStorage.getItem('bm_user') || 'null')
  }),
  getters: {
    isLogin: (state) => !!state.token,
    isAdmin: (state) => state.user?.role === 'ADMIN',
    nickname: (state) => state.user?.nickname || state.user?.username || '同学'
  },
  actions: {
    setAuth(data) {
      this.token = data.token
      this.user = data.user
      localStorage.setItem('bm_token', data.token)
      localStorage.setItem('bm_user', JSON.stringify(data.user))
    },
    setUser(user) {
      this.user = user
      localStorage.setItem('bm_user', JSON.stringify(user))
    },
    async login(form) {
      const data = await api.login(form)
      this.setAuth(data)
      return data
    },
    async register(form) {
      const data = await api.register(form)
      this.setAuth(data)
      return data
    },
    async refresh() {
      if (!this.token) return
      try {
        const user = await api.me()
        this.setUser(user)
      } catch (e) {
        this.logout()
      }
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('bm_token')
      localStorage.removeItem('bm_user')
    }
  }
})
