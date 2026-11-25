/**
 * 路由配置。
 *
 * meta 约定：
 * - auth:  true  -> 该页面必须登录后才能访问
 * - admin: true  -> 该页面必须是 ADMIN 角色才能访问（同时要求 auth）
 * - merchant: true -> 该页面必须是 MERCHANT 角色才能访问
 *
 * 全局前置守卫统一处理未登录跳登录页、越权访问跳首页。
 */
import { createRouter, createWebHistory } from 'vue-router'
import { getStoredToken } from '../stores/user'

const routes = [
  // ---------------- 买家端 ----------------
  { path: '/', name: 'Home', component: () => import('../views/Home.vue') },
  { path: '/c/:slug', name: 'Channel', component: () => import('../views/Channel.vue') },
  { path: '/brand/:id', name: 'Brand', component: () => import('../views/Brand.vue') },
  { path: '/search', name: 'Search', component: () => import('../views/Search.vue') },
  { path: '/compare', name: 'Compare', component: () => import('../views/Compare.vue') },
  { path: '/product/:id', name: 'ProductDetail', component: () => import('../views/ProductDetail.vue') },
  { path: '/cart', name: 'Cart', component: () => import('../views/Cart.vue'), meta: { auth: true } },
  { path: '/orders', name: 'Orders', component: () => import('../views/Orders.vue'), meta: { auth: true } },
  { path: '/profile', name: 'Profile', component: () => import('../views/Profile.vue'), meta: { auth: true } },
  { path: '/notifications', name: 'Notifications', component: () => import('../views/Notifications.vue'), meta: { auth: true } },
  { path: '/login', name: 'Login', component: () => import('../views/Login.vue') },

  // ---------------- 平台管理员后台 ----------------
  {
    path: '/admin',
    component: () => import('../views/admin/AdminLayout.vue'),
    meta: { auth: true, admin: true },
    children: [
      { path: '', redirect: '/admin/products' },
      { path: 'products', name: 'AdminProducts', component: () => import('../views/admin/ProductManage.vue') },
      { path: 'categories', name: 'AdminCategories', component: () => import('../views/admin/CategoryManage.vue') },
      { path: 'brands', name: 'AdminBrands', component: () => import('../views/admin/BrandManage.vue') },
      { path: 'orders', name: 'AdminOrders', component: () => import('../views/admin/OrderManage.vue') },
      { path: 'refunds', name: 'AdminRefunds', component: () => import('../views/admin/RefundManage.vue') },
      { path: 'users', name: 'AdminUsers', component: () => import('../views/admin/UserManage.vue') },
      { path: 'shops', name: 'AdminShops', component: () => import('../views/admin/ShopManage.vue') }
    ]
  },

  // ---------------- 商家后台（POP 二期开放入驻） ----------------
  {
    path: '/merchant',
    component: () => import('../views/merchant/MerchantLayout.vue'),
    meta: { auth: true, merchant: true },
    children: [
      { path: '', redirect: '/merchant/dashboard' },
      { path: 'dashboard', name: 'MerchantDashboard', component: () => import('../views/merchant/Dashboard.vue') },
      { path: 'analytics', name: 'MerchantAnalytics', component: () => import('../views/merchant/Analytics.vue') },
      { path: 'products', name: 'MerchantProducts', component: () => import('../views/merchant/MerchantProduct.vue') },
      { path: 'orders', name: 'MerchantOrders', component: () => import('../views/merchant/MerchantOrder.vue') },
      { path: 'refunds', name: 'MerchantRefunds', component: () => import('../views/merchant/MerchantRefund.vue') },
      { path: 'shop-setting', name: 'ShopSetting', component: () => import('../views/merchant/ShopSetting.vue') }
    ]
  },

  // 兜底路由：未匹配的路径重定向到首页
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  }
})

/**
 * 全局路由守卫：统一鉴权。
 * 未登录访问受保护页 -> 跳登录页；
 * 非管理员访问平台后台 -> 跳首页；
 * 非商家访问商家后台 -> 跳首页。
 */
router.beforeEach((to) => {
  const token = getStoredToken()
  const role = localStorage.getItem('role')
  const shopId = Number(localStorage.getItem('shopId')) || 0

  if (to.meta.auth && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin && role !== 'ADMIN') {
    return { path: '/' }
  }
  // 商家后台必须是已绑定店铺的 MERCHANT；管理员请使用 /admin
  if (to.meta.merchant && (role !== 'MERCHANT' || shopId <= 0)) {
    return { path: role === 'ADMIN' ? '/admin' : '/' }
  }
  return true
})

export default router
