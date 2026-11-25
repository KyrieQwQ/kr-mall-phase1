<template>
  <div class="app-shell">
    <a class="skip-link" href="#main-content">跳到主要内容</a>

    <header class="app-nav">
      <div class="nav-inner">
        <RouterLink to="/" class="brand" aria-label="KR商城首页">
          <img src="/images/brand-mark.png" alt="" class="brand-mark" width="40" height="24" />
          <span class="brand-text">KR<span class="brand-accent">商城</span></span>
        </RouterLink>

        <nav class="nav-links" aria-label="主导航">
          <RouterLink to="/" class="nav-link" :class="{ active: route.path === '/' }">首页</RouterLink>
          <RouterLink to="/cart" class="nav-link" :class="{ active: route.path === '/cart' }" data-cart-target>
            购物车
            <span
              v-if="cartStore.count > 0"
              :key="cartStore.count"
              class="cart-badge badge-pop"
              aria-hidden="true"
            >{{ cartStore.count > 99 ? '99+' : cartStore.count }}</span>
          </RouterLink>
          <RouterLink to="/orders" class="nav-link" :class="{ active: route.path === '/orders' }">我的订单</RouterLink>
          <RouterLink to="/profile" class="nav-link" :class="{ active: route.path === '/profile' }">个人中心</RouterLink>
        </nav>

        <div class="nav-actions">
          <ThemeToggle class="desktop-only" />
          <template v-if="userStore.isLoggedIn">
            <el-button
              text
              class="desktop-only notify-btn"
              aria-label="消息通知"
              @click="router.push('/notifications')"
            >
              <el-icon :size="18" aria-hidden="true"><Bell /></el-icon>
              <span v-if="notificationStore.unread > 0" class="notify-badge">
                {{ notificationStore.unread > 99 ? '99+' : notificationStore.unread }}
              </span>
            </el-button>
            <el-button
              v-if="userStore.isAdmin"
              type="primary"
              size="small"
              plain
              class="desktop-only"
              @click="router.push('/admin')"
            >进入后台</el-button>
            <el-button
              v-else-if="userStore.isMerchant"
              type="warning"
              size="small"
              plain
              class="desktop-only"
              @click="router.push('/merchant')"
            >商家后台</el-button>
            <span class="nickname desktop-only">Hi, {{ userStore.nickname }}</span>
            <el-button size="small" text class="desktop-only" @click="handleLogout">退出</el-button>
          </template>
          <el-button v-else type="primary" size="small" class="desktop-only" @click="router.push('/login')">
            登录 / 注册
          </el-button>

          <button
            type="button"
            class="menu-toggle"
            :aria-expanded="menuOpen"
            aria-controls="mobile-menu"
            @click="menuOpen = !menuOpen"
          >
            <span class="sr-only">{{ menuOpen ? '关闭菜单' : '打开菜单' }}</span>
            <el-icon :size="20" aria-hidden="true">
              <Close v-if="menuOpen" />
              <Menu v-else />
            </el-icon>
          </button>
        </div>
      </div>

      <Transition name="menu">
        <div v-if="menuOpen" id="mobile-menu" class="mobile-menu">
          <nav class="mobile-links" aria-label="移动端导航">
            <RouterLink to="/" class="mobile-link" @click="menuOpen = false">首页</RouterLink>
            <RouterLink to="/cart" class="mobile-link" @click="menuOpen = false">购物车</RouterLink>
            <RouterLink to="/orders" class="mobile-link" @click="menuOpen = false">我的订单</RouterLink>
            <RouterLink to="/profile" class="mobile-link" @click="menuOpen = false">个人中心</RouterLink>
            <RouterLink to="/notifications" class="mobile-link" @click="menuOpen = false">
              消息通知
              <span v-if="notificationStore.unread > 0" class="notify-badge">
                {{ notificationStore.unread > 99 ? '99+' : notificationStore.unread }}
              </span>
            </RouterLink>
          </nav>

          <div class="mobile-row">
            <ThemeToggle />
            <template v-if="userStore.isLoggedIn">
              <el-button
                v-if="userStore.isAdmin"
                type="primary"
                size="small"
                plain
                @click="go('/admin')"
              >进入后台</el-button>
              <el-button
                v-else-if="userStore.isMerchant"
                type="warning"
                size="small"
                plain
                @click="go('/merchant')"
              >商家后台</el-button>
              <el-button size="small" text @click="handleLogout">退出登录</el-button>
            </template>
            <el-button v-else type="primary" size="small" @click="go('/login')">登录 / 注册</el-button>
          </div>
        </div>
      </Transition>
    </header>

    <main id="main-content" class="main-content" tabindex="-1">
      <RouterView v-slot="{ Component }">
        <Transition name="page" mode="out-in">
          <component :is="Component" />
        </Transition>
      </RouterView>
    </main>
  </div>
</template>

<script setup>
/**
 * 应用壳层：品牌导航、主题切换、路由出口。
 * 所有页面共享同一套主题与样式系统；后台布局会覆盖整个视口。
 */
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Close, Menu, Bell } from '@element-plus/icons-vue'
import { useUserStore } from './stores/user'
import { useCartStore } from './stores/cart'
import { useNotificationStore } from './stores/notification'
import { useLogout } from './composables/useLogout'
import ThemeToggle from './components/ThemeToggle.vue'

const userStore = useUserStore()
const cartStore = useCartStore()
const notificationStore = useNotificationStore()
const route = useRoute()
const router = useRouter()
const { logout } = useLogout()

const menuOpen = ref(false)

// 路由变化时关闭移动端菜单
watch(
  () => route.path,
  () => {
    menuOpen.value = false
  },
  { flush: 'sync' }
)

// 登录态变化时同步购物车与未读消息：登录后加载，退出后清空
onMounted(() => {
  if (userStore.isLoggedIn) {
    cartStore.load()
    notificationStore.loadUnread()
  }
})

let notifyTimer = null

watch(() => userStore.token, (token) => {
  if (token) {
    cartStore.load(true)
    notificationStore.loadUnread()
  } else {
    cartStore.clearLocal()
    notificationStore.clear()
  }
})

const onKeydown = (event) => {
  if (event.key === 'Escape') menuOpen.value = false
}
onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  notifyTimer = window.setInterval(() => {
    if (userStore.isLoggedIn) notificationStore.loadUnread()
  }, 60000)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  if (notifyTimer) window.clearInterval(notifyTimer)
})

/** 移动菜单内跳转后关闭菜单 */
const go = (path) => {
  menuOpen.value = false
  router.push(path)
}

/** 退出登录：服务端吊销 token 后清空状态并跳回首页 */
const handleLogout = async () => {
  menuOpen.value = false
  await logout()
  ElMessage.success('已退出登录')
  router.push('/')
}
</script>

<style scoped>
.app-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: var(--color-bg);
  color: var(--color-text);
}

.app-nav {
  position: sticky;
  top: 0;
  z-index: 100;
  background: var(--color-surface);
  background: color-mix(in srgb, var(--color-surface) 88%, transparent);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--color-border);
}

.nav-inner {
  width: min(var(--container-width), 100% - 48px);
  margin-inline: auto;
  height: var(--nav-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-6);
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: var(--color-text);
}

.brand-mark {
  width: 40px;
  height: 24px;
  padding: 2px;
  object-fit: contain;
  border-radius: 6px;
  background: #fff;
}

.brand-accent {
  color: var(--color-primary-ink);
}

.nav-links {
  display: flex;
  align-items: center;
  gap: var(--space-8);
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-secondary);
}

.nav-link {
  position: relative;
  padding: 6px 0;
  transition: color var(--duration-base) var(--ease-standard);
}

.nav-link:hover {
  color: var(--color-text);
}

.nav-link.active {
  color: var(--color-primary-ink);
}

.nav-link::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  border-radius: var(--radius-pill);
  background: var(--color-primary);
  transform: scaleX(0);
  transform-origin: center;
  transition: transform var(--duration-base) var(--ease-standard);
}

.nav-link:hover::after,
.nav-link.active::after {
  transform: scaleX(1);
}

.cart-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  margin-left: 6px;
  padding: 0 5px;
  border-radius: var(--radius-pill);
  background: var(--color-primary);
  color: var(--color-on-primary);
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
  vertical-align: top;
}

.notify-btn {
  position: relative;
  padding: 6px;
}

.notify-badge {
  position: absolute;
  top: -2px;
  right: -4px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: var(--radius-pill);
  background: var(--color-danger);
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 16px;
  text-align: center;
}

.mobile-link .notify-badge {
  position: static;
  display: inline-block;
  margin-left: 6px;
  vertical-align: middle;
}

.nav-actions {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.nickname {
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: var(--color-text-secondary);
}

.menu-toggle {
  display: none;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  padding: 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text);
  cursor: pointer;
}

.mobile-menu {
  position: absolute;
  top: var(--nav-height);
  left: 0;
  right: 0;
  padding: var(--space-4) var(--space-6) var(--space-6);
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
  box-shadow: var(--shadow-md);
}

.mobile-links {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.mobile-link {
  padding: var(--space-3) var(--space-2);
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  animation: menu-item-in 300ms var(--ease-standard) both;
}

.mobile-link:nth-child(2) {
  animation-delay: 30ms;
}

.mobile-link:nth-child(3) {
  animation-delay: 60ms;
}

.mobile-link:nth-child(4) {
  animation-delay: 90ms;
}

.mobile-link:nth-child(5) {
  animation-delay: 120ms;
}

.mobile-link:nth-child(6) {
  animation-delay: 150ms;
}

.mobile-link:hover,
.mobile-link.router-link-active {
  background: var(--color-primary-soft);
  color: var(--color-primary-ink);
}

.mobile-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-3);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
}

.menu-enter-active,
.menu-leave-active {
  transition: opacity var(--duration-base) var(--ease-standard),
    transform var(--duration-base) var(--ease-standard);
}

.menu-enter-from,
.menu-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

.main-content {
  flex: 1;
  width: 100%;
}

@media (max-width: 900px) {
  .nav-links,
  .desktop-only {
    display: none;
  }

  .menu-toggle {
    display: inline-flex;
  }
}

@media (max-width: 640px) {
  .nav-inner {
    width: calc(100% - 32px);
  }

  .brand-text {
    font-size: 17px;
  }
}
</style>
