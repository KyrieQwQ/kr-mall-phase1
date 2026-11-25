<template>
  <div class="admin-shell admin-shell--admin">
    <aside class="admin-sidebar">
      <RouterLink to="/" class="admin-brand" aria-label="KR 商城首页">
        <img src="/images/brand-mark.png" alt="" width="40" height="24" />
        <span class="admin-brand__text">
          <span class="admin-brand__name">KR 管理后台</span>
          <span class="admin-brand__sub">平台运营</span>
        </span>
      </RouterLink>

      <nav class="admin-nav" aria-label="管理后台导航">
        <RouterLink
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="admin-nav__link"
        >
          <el-icon class="admin-nav__icon" aria-hidden="true"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>

      <RouterLink to="/" class="admin-back">返回商城</RouterLink>
    </aside>

    <div class="admin-body">
      <header class="admin-topbar">
        <span class="admin-topbar__role">平台管理员</span>
        <span class="admin-topbar__user">{{ userStore.nickname }}</span>
        <span class="admin-topbar__spacer"></span>
        <el-button size="small" text @click="router.push('/notifications')">
          消息
          <span v-if="notificationStore.unread > 0" class="topbar-badge">
            {{ notificationStore.unread > 99 ? '99+' : notificationStore.unread }}
          </span>
        </el-button>
        <el-button size="small" plain @click="handleLogout">退出登录</el-button>
      </header>

      <main class="admin-main">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
/**
 * 管理员后台布局：左侧导航 + 顶部身份栏 + 内容区。
 * 只负责壳层；数据隔离与权限由后端 AdminInterceptor 保证。
 */
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Goods, PriceTag, Tickets, User, Shop, RefreshLeft, CollectionTag } from '@element-plus/icons-vue'
import { useUserStore } from '../../stores/user'
import { useNotificationStore } from '../../stores/notification'
import { useLogout } from '../../composables/useLogout'

const userStore = useUserStore()
const notificationStore = useNotificationStore()
const router = useRouter()
const { logout } = useLogout()

onMounted(notificationStore.loadUnread)

const navItems = [
  { path: '/admin/products', label: '商品管理', icon: Goods },
  { path: '/admin/categories', label: '分类管理', icon: PriceTag },
  { path: '/admin/brands', label: '品牌管理', icon: CollectionTag },
  { path: '/admin/orders', label: '订单管理', icon: Tickets },
  { path: '/admin/refunds', label: '退款审核', icon: RefreshLeft },
  { path: '/admin/users', label: '用户管理', icon: User },
  { path: '/admin/shops', label: '商家管理', icon: Shop }
]

const handleLogout = async () => {
  await logout()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>
