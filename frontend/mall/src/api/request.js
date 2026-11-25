/**
 * Axios 统一封装。
 *
 * 职责边界：
 * - 请求拦截：自动附加 Authorization；
 * - 响应拦截：拆开后端 Result<T>，成功直接返回 data，失败统一抛 Error；
 * - 错误提示只在这里做一次，页面里不再重复 ElMessage.error；
 * - 401 统一清理登录态并跳登录页，且用 redirecting 防止并发请求重复跳转。
 *
 * 页面需要静默失败（例如轮询、可选数据）时，可传 `{ silent: true }`：
 *   request.get('/xxx', { silent: true })
 */
import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearAuthStorage } from '../stores/user'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000
})

let redirecting = false

/** 生成幂等标识：下单等写操作使用，网络重试不会重复生成业务数据 */
export const newRequestId = () =>
  globalThis.crypto?.randomUUID
    ? globalThis.crypto.randomUUID()
    : `req-${Date.now()}-${Math.random().toString(16).slice(2)}`

/** 401：清登录态 + 跳登录页（保留原路径，登录后可跳回） */
const handleUnauthorized = () => {
  clearAuthStorage()
  if (redirecting) return
  if (window.location.pathname.startsWith('/login')) return
  redirecting = true
  ElMessage.warning('登录已过期，请重新登录')
  const redirect = encodeURIComponent(window.location.pathname + window.location.search)
  window.location.assign(`/login?redirect=${redirect}`)
}

/** 把失败统一包装成 Error，页面只关心 message/code */
const rejectWith = (message, code, silent) => {
  const error = new Error(message)
  error.code = code
  error.silent = silent
  return Promise.reject(error)
}

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const body = response.data
    // 非 Result 结构（文件流等）原样返回
    if (!body || typeof body !== 'object' || !('code' in body)) {
      return body
    }
    if (body.code === 200) {
      return body.data
    }
    const silent = response.config?.silent === true
    const message = body.message || '请求失败'
    if (!silent) ElMessage.error(message)
    return rejectWith(message, body.code, silent)
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const silent = error.config?.silent === true
    const message = body?.message
      || body?.error
      || (error.code === 'ECONNABORTED' ? '请求超时，请稍后重试' : '')
      || (status ? `请求失败（${status}）` : '网络异常，请检查网络后重试')

    if (status === 401) {
      handleUnauthorized()
    } else if (!silent) {
      ElMessage.error(message)
    }
    return rejectWith(message, body?.code ?? status, silent)
  }
)

export default request
