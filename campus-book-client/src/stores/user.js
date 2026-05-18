import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login, register, getProfile, updateProfile } from '@/api/user'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref(JSON.parse(localStorage.getItem('userInfo') || 'null'))

  const isLoggedIn = computed(() => !!token.value)

  const isAdmin = computed(() => userInfo.value?.role === 'ADMIN')

  const creditLevel = computed(() => {
    const score = userInfo.value?.creditScore ?? 100
    if (score >= 90) return { label: '优秀', color: '#67c23a' }
    if (score >= 70) return { label: '良好', color: '#409eff' }
    if (score >= 60) return { label: '一般', color: '#e6a23c' }
    return { label: '较差', color: '#f56c6c' }
  })

  async function loginAction(username, password) {
    const res = await login({ username, password })
    const { token: newToken, userInfo: info } = res.data
    token.value = newToken
    userInfo.value = info
    localStorage.setItem('token', newToken)
    localStorage.setItem('userInfo', JSON.stringify(info))
    return res
  }

  async function registerAction(data) {
    return await register(data)
  }

  function logout() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  async function fetchProfile() {
    const res = await getProfile()
    userInfo.value = res.data
    localStorage.setItem('userInfo', JSON.stringify(res.data))
    return res
  }

  async function updateProfileAction(data) {
    const res = await updateProfile(data)
    if (res.data) {
      userInfo.value = res.data
      localStorage.setItem('userInfo', JSON.stringify(res.data))
    }
    return res
  }

  return {
    token,
    userInfo,
    isLoggedIn,
    isAdmin,
    creditLevel,
    loginAction,
    registerAction,
    logout,
    fetchProfile,
    updateProfile: updateProfileAction
  }
})
