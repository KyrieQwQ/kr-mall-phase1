<template>
  <div class="shell">
    <a class="skip-link" href="#main-content">跳到主要内容</a>

    <header class="nav">
      <div class="nav-inner container">
        <RouterLink to="/" class="wordmark" aria-label="KR 商城首页">
          KR<span class="wordmark-cn">商城</span>
        </RouterLink>

        <nav class="nav-channels" aria-label="商品频道">
          <RouterLink
            v-for="channel in channels"
            :key="channel.id"
            :to="`/c/${channel.slug}`"
            class="channel"
            :class="{ active: route.path === `/c/${channel.slug}` }"
          >
            {{ channel.name }}
          </RouterLink>
        </nav>

        <form class="nav-search" role="search" @submit.prevent="submitSearch">
          <label class="sr-only" for="nav-search-input">搜索商品</label>
          <input
            id="nav-search-input"
            v-model="keyword"
            class="nav-search-input"
            type="search"
            placeholder="搜商品、品牌"
            autocomplete="off"
          />
          <button type="submit" class="nav-search-btn">搜索</button>
        </form>

        <div class="nav-actions">
          <ThemeToggle class="nav-theme" />

          <RouterLink to="/cart" class="nav-link" data-cart-target>
            购物车
            <span v-if="cartStore.count > 0" class="nav-count num">
              {{ cartStore.count > 99 ? '99+' : cartStore.count }}
            </span>
          </RouterLink>

          <RouterLink v-if="userStore.isLoggedIn" to="/orders" class="nav-link nav-hide-sm">
            订单
          </RouterLink>

          <RouterLink v-if="userStore.isLoggedIn" to="/notifications" class="nav-link nav-hide-sm">
            消息
            <span v-if="notificationStore.unread > 0" class="nav-dot" aria-hidden="true"></span>
          </RouterLink>

          <RouterLink v-if="userStore.isAdmin" to="/admin" class="nav-link nav-hide-sm">
            后台
          </RouterLink>
          <RouterLink
            v-else-if="userStore.isMerchant"
            to="/merchant"
            class="nav-link nav-hide-sm"
          >
            商家
          </RouterLink>

          <button
            v-if="userStore.isLoggedIn"
            type="button"
            class="nav-link nav-btn"
            @click="handleLogout"
          >
            退出
          </button>
          <RouterLink v-else to="/login" class="nav-link nav-cta">登录</RouterLink>

          <button
            type="button"
            class="menu-toggle"
            :aria-expanded="menuOpen"
            aria-controls="mobile-menu"
            @click="menuOpen = !menuOpen"
          >
            <span class="sr-only">{{ menuOpen ? '关闭菜单' : '打开菜单' }}</span>
            {{ menuOpen ? '关闭' : '菜单' }}
          </button>
        </div>
      </div>

      <div v-if="menuOpen" id="mobile-menu" class="mobile-menu">
        <div class="container">
          <RouterLink
            v-for="channel in channels"
            :key="channel.id"
            :to="`/c/${channel.slug}`"
            class="mobile-link"
            @click="menuOpen = false"
          >
            {{ channel.name }}
          </RouterLink>
          <RouterLink to="/orders" class="mobile-link" @click="menuOpen = false">我的订单</RouterLink>
          <RouterLink to="/profile" class="mobile-link" @click="menuOpen = false">个人中心</RouterLink>
          <RouterLink to="/notifications" class="mobile-link" @click="menuOpen = false">
            消息通知
          </RouterLink>
          <RouterLink to="/compare" class="mobile-link" @click="menuOpen = false">参数对比</RouterLink>
        </div>
      </div>
    </header>

    <main id="main-content" class="main">
      <RouterView />
    </main>

    <footer class="foot">
      <div class="container foot-inner">
        <div class="foot-brand">
          <p class="wordmark foot-wordmark">KR<span class="wordmark-cn">商城</span></p>
          <p class="faint">综合百货自营 · 一期演示版本</p>
        </div>
        <nav class="foot-links" aria-label="页脚导航">
          <RouterLink to="/">全部商品</RouterLink>
          <RouterLink to="/profile">个人中心</RouterLink>
          <RouterLink to="/orders">我的订单</RouterLink>
          <RouterLink to="/compare">参数对比</RouterLink>
        </nav>
        <p class="faint foot-note">
          商品图为演示素材，仅供开发调试。价格、库存与订单以服务端为准。
        </p>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ThemeToggle from './components/ThemeToggle.vue'
import { listCategories } from './api/product'
import { useCartStore } from './stores/cart'
import { useNotificationStore } from './stores/notification'
import { useUserStore } from './stores/user'
import { useLogout } from './composables/useLogout'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()
const notificationStore = useNotificationStore()
const userStore = useUserStore()
const { logout } = useLogout()

const channels = ref([])
const keyword = ref('')
const menuOpen = ref(false)
let pollTimer = null

function submitSearch() {
  const q = keyword.value.trim()
  if (!q) {
    return
  }
  router.push({ path: '/search', query: { q } })
  menuOpen.value = false
}

function handleLogout() {
  logout()
}

async function loadChannels() {
  try {
    channels.value = (await listCategories()) || []
  } catch (e) {
    // 分类加载失败不阻塞页面：导航留空即可，用户仍可搜索
    channels.value = []
  }
}

/** 路由变化时收起移动端菜单并同步搜索框内容 */
watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
    keyword.value = typeof route.query.q === 'string' ? route.query.q : ''
  }
)

onMounted(() => {
  loadChannels()
  if (userStore.isLoggedIn) {
    cartStore.load()
    notificationStore.loadUnread?.()
    pollTimer = window.setInterval(() => notificationStore.loadUnread?.(), 60000)
  }
})

onBeforeUnmount(() => {
  if (pollTimer) {
    window.clearInterval(pollTimer)
  }
})
</script>

<style scoped>
.shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: var(--color-paper);
}

/* ---------- 顶部 ---------- */

.nav {
  position: sticky;
  top: 0;
  z-index: 100;
  background: var(--color-paper);
  border-bottom: var(--rule);
}

.nav-inner {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  height: var(--nav-height);
}

.wordmark {
  font-family: var(--font-num);
  font-size: 26px;
  font-weight: var(--weight-bold);
  letter-spacing: -0.04em;
  line-height: 1;
  white-space: nowrap;
}

.wordmark-cn {
  margin-left: 4px;
  font-family: var(--font-sans);
  font-size: 14px;
  font-weight: var(--weight-medium);
  letter-spacing: 0.12em;
  vertical-align: 2px;
}

.nav-channels {
  display: flex;
  align-items: center;
  gap: var(--space-5);
  min-width: 0;
  overflow: hidden;
}

.channel {
  position: relative;
  padding: 4px 0;
  font-size: var(--text-base);
  font-weight: var(--weight-medium);
  color: var(--color-ink);
  white-space: nowrap;
}

.channel::after {
  content: "";
  position: absolute;
  left: 0;
  right: 100%;
  bottom: 0;
  height: 2px;
  background: var(--color-ink);
  transition: right var(--duration-base) var(--ease-standard);
}

.channel:hover::after,
.channel.active::after {
  right: 0;
}

.nav-search {
  display: flex;
  align-items: center;
  margin-left: auto;
  border: var(--rule-strong);
  min-width: 220px;
}

.nav-search-input {
  flex: 1;
  min-width: 0;
  height: 36px;
  padding: 0 var(--space-3);
  border: 0;
  background: transparent;
  color: var(--color-ink);
  font: inherit;
  font-size: var(--text-sm);
  outline-offset: -2px;
}

.nav-search-input::placeholder {
  color: var(--color-ink-30);
}

.nav-search-btn {
  height: 36px;
  padding: 0 var(--space-4);
  border: 0;
  border-left: var(--rule-strong);
  background: var(--color-paper);
  color: var(--color-ink);
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  cursor: pointer;
}

.nav-search-btn:hover {
  background: var(--color-bone);
}

.nav-actions {
  display: flex;
  align-items: center;
  gap: var(--space-4);
}

.nav-link {
  position: relative;
  font-size: var(--text-sm);
  color: var(--color-ink);
  white-space: nowrap;
}

.nav-link:hover {
  color: var(--color-alert);
}

.nav-btn {
  padding: 0;
  border: 0;
  background: none;
  cursor: pointer;
}

.nav-cta {
  padding: 5px var(--space-3);
  border: var(--rule-strong);
}

.nav-count {
  display: inline-block;
  min-width: 18px;
  margin-left: 3px;
  padding: 0 4px;
  background: var(--color-alert);
  color: #fff;
  font-size: var(--text-xs);
  font-weight: var(--weight-bold);
  line-height: 18px;
  text-align: center;
}

.nav-dot {
  position: absolute;
  top: -2px;
  right: -6px;
  width: 6px;
  height: 6px;
  background: var(--color-alert);
}

.menu-toggle {
  display: none;
  padding: 4px var(--space-2);
  border: var(--rule);
  background: none;
  font-size: var(--text-sm);
  cursor: pointer;
}

.mobile-menu {
  border-top: var(--rule);
  padding: var(--space-3) 0;
}

.mobile-link {
  display: block;
  padding: var(--space-3) 0;
  border-bottom: var(--rule);
  font-size: var(--text-base);
}

.main {
  flex: 1;
}

/* ---------- 页脚 ---------- */

.foot {
  margin-top: var(--space-16);
  border-top: 2px solid var(--color-ink);
  background: var(--color-bone);
}

.foot-inner {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  align-items: flex-start;
  justify-content: space-between;
  padding-top: var(--space-8);
  padding-bottom: var(--space-8);
}

.foot-wordmark {
  margin-bottom: var(--space-2);
}

.foot-links {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-5);
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.foot-links a:hover {
  color: var(--color-ink);
}

.foot-note {
  flex-basis: 100%;
  font-size: var(--text-xs);
}

/* ---------- 响应式 ---------- */

@media (max-width: 1180px) {
  .nav-channels {
    display: none;
  }
}

@media (max-width: 860px) {
  .nav-inner {
    gap: var(--space-3);
  }

  .nav-search {
    min-width: 0;
  }

  .nav-hide-sm,
  .nav-theme {
    display: none;
  }

  .menu-toggle {
    display: inline-block;
  }
}

@media (max-width: 560px) {
  .nav-search {
    display: none;
  }
}
</style>
