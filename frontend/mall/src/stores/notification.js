import { defineStore } from 'pinia'
import { ref } from 'vue'
import { useUserStore } from './user'
import * as notificationApi from '../api/notification'

/**
 * 站内通知未读数。
 * 只保存全局未读数，消息列表由页面自己分页加载。
 */
export const useNotificationStore = defineStore('notification', () => {
  const unread = ref(0)

  const loadUnread = async () => {
    const user = useUserStore()
    if (!user.isLoggedIn) {
      unread.value = 0
      return
    }
    try {
      unread.value = Number(await notificationApi.getUnreadCount()) || 0
    } catch (e) {
      /* 网络异常时保留旧值，不打断页面 */
    }
  }

  const clear = () => {
    unread.value = 0
  }

  return { unread, loadUnread, clear }
})
