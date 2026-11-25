<template>
  <div class="admin-shell admin-shell--merchant">
    <aside class="admin-sidebar">
      <RouterLink to="/" class="admin-brand" aria-label="KR 商城首页">
        <img src="/images/brand-mark.png" alt="" width="40" height="24" />
        <span class="admin-brand__text">
          <span class="admin-brand__name">商家工作台</span>
          <span class="admin-brand__sub">店铺运营</span>
        </span>
      </RouterLink>

      <nav v-if="!statusLoading && !blocked" class="admin-nav" aria-label="商家后台导航">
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
        <span class="admin-topbar__role">商家</span>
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
        <div v-if="statusLoading" class="onboarding-loading" aria-busy="true" aria-label="加载店铺状态">
          <div class="skeleton onboarding-line"></div>
          <div class="skeleton onboarding-line short"></div>
        </div>

        <div v-else-if="blocked" class="onboarding">
          <div class="onboarding-card">
            <span class="onboarding-badge">{{ statusLabel }}</span>
            <h1>{{ statusTitle }}</h1>
            <p>{{ statusHint }}</p>
            <el-button type="primary" :loading="refreshing" @click="refreshStatus">
              刷新审核状态
            </el-button>
          </div>
        </div>

        <router-view v-else />
      </main>
    </div>
  </div>
</template>

<script setup>
/**
 * 商家后台布局：左侧导航 + 顶部身份栏 + 内容区。
 * 店铺处于待审核 / 已拒绝 / 已关停时，不渲染业务页面，只显示状态说明；
 * 管理员审核通过后点击「刷新审核状态」即可进入，不必重新登录。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Odometer, DataAnalysis, Goods, PriceTag, Tickets, Setting, RefreshLeft } from '@element-plus/icons-vue'
import { useUserStore } from '../../stores/user'
import { useNotificationStore } from '../../stores/notification'
import { useLogout } from '../../composables/useLogout'
import * as authApi from '../../api/auth'

const userStore = useUserStore()
const notificationStore = useNotificationStore()
const router = useRouter()
const { logout } = useLogout()

const statusLoading = ref(true)
const refreshing = ref(false)

const navItems = [
  { path: '/merchant/dashboard', label: '仪表盘', icon: Odometer },
  { path: '/merchant/analytics', label: '经营看板', icon: DataAnalysis },
  { path: '/merchant/products', label: '商品管理', icon: Goods },
  { path: '/merchant/categories', label: '分类管理', icon: PriceTag },
  { path: '/merchant/orders', label: '订单发货', icon: Tickets },
  { path: '/merchant/refunds', label: '退款审核', icon: RefreshLeft },
  { path: '/merchant/shop-setting', label: '店铺设置', icon: Setting }
]

const shopStatus = computed(() => userStore.shopStatus)
const blocked = computed(() => Boolean(shopStatus.value) && shopStatus.value !== 'ACTIVE')

const statusLabel = computed(() => {
  if (shopStatus.value === 'PENDING') return '待审核'
  if (shopStatus.value === 'REJECTED') return '已拒绝'
  if (shopStatus.value === 'CLOSED') return '已关停'
  return '状态异常'
})

const statusTitle = computed(() => {
  if (shopStatus.value === 'PENDING') return '店铺正在审核中'
  if (shopStatus.value === 'REJECTED') return '店铺审核未通过'
  if (shopStatus.value === 'CLOSED') return '店铺已关停'
  return '店铺状态异常'
})

const statusHint = computed(() => {
  if (shopStatus.value === 'PENDING') {
    return '平台审核通过后即可上架商品。审核完成后点击下方按钮刷新状态。'
  }
  if (shopStatus.value === 'REJECTED') {
    return '审核未通过，请联系平台客服了解原因；处理后可再次刷新。'
  }
  if (shopStatus.value === 'CLOSED') {
    return '店铺已被平台关停，请联系平台客服。'
  }
  return '请联系平台客服处理。'
})

const refreshStatus = async () => {
  refreshing.value = true
  try {
    userStore.setProfile(await authApi.me())
  } catch (e) {
    /* 拦截器已提示；保留本地状态 */
  } finally {
    refreshing.value = false
    statusLoading.value = false
  }
}

onMounted(refreshStatus)
onMounted(notificationStore.loadUnread)

const handleLogout = async () => {
  await logout()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>

<style scoped>
.onboarding {
  display: grid;
  place-items: center;
  min-height: 60vh;
}

.onboarding-card {
  width: min(520px, 100%);
  padding: var(--space-10) var(--space-8);
  text-align: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
}

.onboarding-badge {
  display: inline-block;
  padding: 3px 12px;
  border-radius: var(--radius-pill);
  background: var(--color-warning-soft);
  color: var(--color-warning);
  font-size: 12px;
  font-weight: 600;
}

.onboarding-card h1 {
  margin-top: var(--space-4);
  font-size: 1.4rem;
  font-weight: 750;
}

.onboarding-card p {
  margin: var(--space-3) 0 var(--space-6);
  color: var(--color-text-secondary);
  line-height: 1.7;
}

.onboarding-loading {
  padding: var(--space-8);
}

.onboarding-line {
  height: 18px;
  margin-bottom: var(--space-4);
}

.onboarding-line.short {
  width: 40%;
}
</style>
