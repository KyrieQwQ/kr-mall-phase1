/**
 * 用户状态 Store（Pinia）。
 * <p>
 * 登录态同时保存在 Pinia 和 localStorage：刷新页面后从 localStorage 恢复，
 * Axios 拦截器也能在任意时机清理（见 clearAuthStorage），不会出现
 * 「localStorage 已清、Pinia 里还留着 userId」的半退出状态。
 */
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

/** 所有与登录态相关的 localStorage 键，清理时必须整体处理 */
export const AUTH_KEYS = ['token', 'userId', 'nickname', 'role', 'shopId', 'shopStatus']

/** 清空登录态（不依赖 Pinia 实例，可被拦截器在任意时机调用） */
export const clearAuthStorage = () => {
  AUTH_KEYS.forEach((key) => localStorage.removeItem(key))
}

/** 给非组件代码（如路由守卫、拦截器）读取 token 用 */
export const getStoredToken = () => localStorage.getItem('token') || ''

export const useUserStore = defineStore('user', () => {
  const token = ref(getStoredToken())
  const userId = ref(localStorage.getItem('userId'))
  const nickname = ref(localStorage.getItem('nickname') || '')
  const role = ref(localStorage.getItem('role') || 'USER')
  const shopId = ref(Number(localStorage.getItem('shopId')) || 0)
  const shopStatus = ref(localStorage.getItem('shopStatus') || '')

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => role.value === 'ADMIN')
  // 商家后台要求账号已绑定店铺，和后端 MerchantInterceptor 的规则保持一致
  const isMerchant = computed(() => role.value === 'MERCHANT' && shopId.value > 0)

  /** 登录成功后调用：更新内存状态并持久化 */
  const setLoginInfo = (data) => {
    token.value = data.token || ''
    userId.value = data.userId ?? null
    nickname.value = data.nickname || ''
    role.value = data.role || 'USER'
    shopId.value = Number(data.shopId) || 0
    shopStatus.value = data.shopStatus || ''

    localStorage.setItem('token', token.value)
    localStorage.setItem('userId', userId.value ?? '')
    localStorage.setItem('nickname', nickname.value)
    localStorage.setItem('role', role.value)
    localStorage.setItem('shopId', String(shopId.value))
    localStorage.setItem('shopStatus', shopStatus.value)
  }

  /** 刷新身份资料（不含 token）：商家后台用来同步审核状态 */
  const setProfile = (data) => {
    nickname.value = data.nickname || nickname.value
    role.value = data.role || role.value
    shopId.value = Number(data.shopId) || 0
    shopStatus.value = data.shopStatus || ''

    localStorage.setItem('nickname', nickname.value)
    localStorage.setItem('role', role.value)
    localStorage.setItem('shopId', String(shopId.value))
    localStorage.setItem('shopStatus', shopStatus.value)
  }

  /** 退出登录：清空内存状态和 localStorage */
  const logout = () => {
    token.value = ''
    userId.value = null
    nickname.value = ''
    role.value = 'USER'
    shopId.value = 0
    shopStatus.value = ''
    clearAuthStorage()
  }

  return {
    token, userId, nickname, role, shopId, shopStatus,
    isLoggedIn, isAdmin, isMerchant,
    setLoginInfo, setProfile, logout
  }
})
