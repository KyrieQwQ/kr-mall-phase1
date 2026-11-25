import { useUserStore } from '../stores/user'
import { useCartStore } from '../stores/cart'
import * as authApi from '../api/auth'

/**
 * 统一登出：先通知服务端吊销 token，再清本地状态。
 * 服务端不可用时仍然完成本地退出，避免用户被卡在已登录界面。
 */
export function useLogout() {
  const userStore = useUserStore()
  const cartStore = useCartStore()

  const logout = async () => {
    if (userStore.isLoggedIn) {
      try {
        await authApi.logout()
      } catch (e) {
        /* token 已失效或网络异常：继续清理本地状态 */
      }
    }
    userStore.logout()
    cartStore.clearLocal()
  }

  return { logout }
}
