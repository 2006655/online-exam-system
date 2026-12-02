import { defineStore } from 'pinia'
import { api } from '../api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('exam_token') || '',
    user: JSON.parse(localStorage.getItem('exam_user') || 'null')
  }),
  getters: {
    isLogin: (state) => Boolean(state.token),
    role: (state) => state.user?.role || '',
    isStudent: (state) => state.user?.role === 'STUDENT',
    isTeacher: (state) => state.user?.role === 'TEACHER' || state.user?.role === 'ADMIN'
  },
  actions: {
    async login(username, password) {
      const data = await api.login({ username, password })
      this.token = data.token
      this.user = data.user
      localStorage.setItem('exam_token', data.token)
      localStorage.setItem('exam_user', JSON.stringify(data.user))
      return data.user
    },
    async logout() {
      try {
        await api.logout()
      } catch (e) {
        // 令牌可能已失效，忽略异常
      }
      this.token = ''
      this.user = null
      localStorage.removeItem('exam_token')
      localStorage.removeItem('exam_user')
    }
  }
})