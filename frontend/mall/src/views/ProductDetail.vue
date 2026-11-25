<template>
  <div class="detail-page container">
    <button type="button" class="back-link" @click="$router.back()">
      <el-icon aria-hidden="true"><ArrowLeft /></el-icon>
      返回
    </button>

    <div v-if="loading" class="detail-skeleton" aria-busy="true" aria-label="商品加载中">
      <div class="skeleton skeleton-media"></div>
      <div class="skeleton-copy">
        <div class="skeleton skeleton-line w-30"></div>
        <div class="skeleton skeleton-line w-80"></div>
        <div class="skeleton skeleton-line w-60"></div>
        <div class="skeleton skeleton-line w-40"></div>
      </div>
    </div>

    <div v-else-if="!product" class="missing">
      <p class="missing-title">这件商品已下架或不存在</p>
      <p class="missing-hint">可能是链接失效，也可能商品已售完。</p>
      <el-button type="primary" @click="$router.push('/')">回到首页</el-button>
    </div>

    <template v-else>
      <section class="product-main">
        <div class="media">
          <img
            :src="product.imageUrl"
            :alt="product.name"
            class="cover"
            :class="{ 'is-loaded': imageLoaded }"
            @load="imageLoaded = true"
            @error="handleImageError"
          />
        </div>

        <div class="info">
          <p class="seller">{{ product.shopName || '平台自营' }}</p>
          <h1 class="title">{{ product.name }}</h1>
          <p class="desc">{{ product.description || '暂无商品描述' }}</p>

          <div class="price-block">
            <span class="price tabular">
              <span class="currency">¥</span>{{ money(product.price) }}
            </span>
            <span class="stock" :class="stockTone">{{ stockText }}</span>
          </div>

          <dl class="meta">
            <div class="meta-row">
              <dt>卖家</dt>
              <dd>{{ product.shopName || '平台自营' }}</dd>
            </div>
            <div class="meta-row">
              <dt>库存</dt>
              <dd class="tabular">{{ product.stock }} 件</dd>
            </div>
            <div v-if="hasStats" class="meta-row">
              <dt>评价</dt>
              <dd class="tabular">{{ avgText }} 分 · {{ product.reviewCount }} 条</dd>
            </div>
          </dl>

          <div class="buy-row">
            <el-input-number
              v-model="quantity"
              :min="1"
              :max="Math.max(1, product.stock || 1)"
              size="large"
              aria-label="购买数量"
            />
            <el-button
              type="primary"
              size="large"
              class="buy-btn"
              :disabled="Number(product.stock) <= 0"
              :loading="adding"
              @click="handleAddToCart"
            >
              {{ Number(product.stock) > 0 ? '加入购物车' : '暂时缺货' }}
            </el-button>
          </div>
          <p class="buy-hint">一次结算会按店铺拆单，可在订单页分别查看。</p>
        </div>
      </section>

      <section class="reviews">
        <header class="reviews-head">
          <div>
            <h2>商品评价</h2>
            <p v-if="hasStats" class="reviews-meta tabular">
              {{ avgText }} 分 · 共 {{ product.reviewCount }} 条
            </p>
            <p v-else class="reviews-meta">还没有评价</p>
          </div>
        </header>

        <p v-if="reviews.length === 0" class="reviews-empty">
          购买并支付后，可以在这里写下第一条评价。
        </p>
        <ul v-else class="review-list">
          <li v-for="review in reviews" :key="review.id" class="review-item">
            <div class="review-top">
              <span class="sr-only">评分 {{ review.rating }} 星</span>
              <el-rate :model-value="review.rating" disabled aria-hidden="true" />
              <span class="review-time">{{ formatTime(review.createdAt) }}</span>
            </div>
            <p class="review-content">{{ review.content }}</p>
          </li>
        </ul>

        <PagerBar
          v-if="reviewTotal > 0"
          :page="reviewPage"
          :size="reviewSize"
          :total="reviewTotal"
          :page-sizes="[10, 20, 50]"
          @update:page="handleReviewPageChange"
          @update:size="handleReviewSizeChange"
        />

        <div class="review-form">
          <h3>写评价</h3>

          <template v-if="!userStore.isLoggedIn">
            <p class="form-hint">登录后可以评价已购买的商品。</p>
            <el-button type="primary" plain @click="goLogin">去登录</el-button>
          </template>

          <template v-else-if="reviewableOrders.length === 0">
            <p class="form-hint">购买并支付后可评价。已经评价过的订单不会重复出现在这里。</p>
          </template>

          <template v-else>
            <label class="field-label" for="review-order">选择订单</label>
            <el-select
              id="review-order"
              v-model="selectedOrderId"
              class="order-select"
              placeholder="选择要评价的订单"
            >
              <el-option
                v-for="order in reviewableOrders"
                :key="order.orderId"
                :value="order.orderId"
                :label="`#${order.orderId} · ${order.productName}`"
              />
            </el-select>

            <div class="rating-row">
              <span class="field-label">评分</span>
              <el-rate v-model="myRating" aria-label="评分" />
            </div>

            <el-input
              v-model="myContent"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="写下你的使用感受..."
              aria-label="评价内容"
            />
            <el-button
              type="primary"
              class="submit-review"
              :loading="submitting"
              @click="submitReview"
            >提交评价</el-button>
          </template>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
/**
 * 商品详情页：商品信息、库存与加购、评价列表与统计、基于已购订单的写评价。
 * 评价必须选择已支付订单，订单列表来自后端可评价订单接口。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import * as productApi from '../api/product'
import * as userApi from '../api/user'
import { useUserStore } from '../stores/user'
import { useCartStore } from '../stores/cart'
import { formatDateTime, money, onImageError } from '../utils/format'
import PagerBar from '../components/PagerBar.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const product = ref(null)
const quantity = ref(1)
const loading = ref(true)
const imageLoaded = ref(false)
const adding = ref(false)

const reviews = ref([])
const reviewPage = ref(0)
const reviewSize = ref(10)
const reviewTotal = ref(0)

const reviewableOrders = ref([])
const selectedOrderId = ref(null)
const myRating = ref(5)
const myContent = ref('')
const submitting = ref(false)

const formatTime = formatDateTime

const hasStats = computed(() =>
  Number(product.value?.reviewCount || 0) > 0 || product.value?.avgRating != null
)
const avgText = computed(() => {
  const value = Number(product.value?.avgRating)
  return Number.isFinite(value) ? value.toFixed(1) : '—'
})
const stockTone = computed(() => {
  const stock = Number(product.value?.stock || 0)
  if (stock <= 0) return 'is-out'
  return stock <= 5 ? 'is-low' : ''
})
const stockText = computed(() => {
  const stock = Number(product.value?.stock || 0)
  if (stock <= 0) return '暂时缺货'
  return stock <= 5 ? `仅剩 ${stock} 件` : '现货充足'
})

const handleImageError = (event) => {
  onImageError(event)
  imageLoaded.value = true
}

/** 加载商品详情（含评价统计） */
const loadProduct = async () => {
  try {
    product.value = await productApi.getProduct(route.params.id)
  } catch (e) {
    product.value = null
  }
}

/** 加载评价分页 */
const loadReviews = async () => {
  try {
    const result = await userApi.listReviews(route.params.id, {
      page: reviewPage.value,
      size: reviewSize.value
    })
    reviews.value = result?.content || []
    reviewTotal.value = result?.totalElements || 0
  } catch (e) {
    reviews.value = []
    reviewTotal.value = 0
  }
}

/** 加载当前用户对这件商品可评价的订单；未登录不请求 */
const loadReviewableOrders = async () => {
  if (!userStore.isLoggedIn) {
    reviewableOrders.value = []
    selectedOrderId.value = null
    return
  }
  try {
    reviewableOrders.value = (await userApi.listReviewableOrders(route.params.id)) || []
    if (!selectedOrderId.value && reviewableOrders.value.length === 1) {
      selectedOrderId.value = reviewableOrders.value[0].orderId
    }
  } catch (e) {
    reviewableOrders.value = []
  }
}

onMounted(async () => {
  try {
    await Promise.all([loadProduct(), loadReviews(), loadReviewableOrders()])
  } finally {
    loading.value = false
  }
})

const handleReviewPageChange = (nextPage) => {
  reviewPage.value = nextPage
  loadReviews()
}

const handleReviewSizeChange = (nextSize) => {
  reviewSize.value = nextSize
  reviewPage.value = 0
  loadReviews()
}

const goLogin = () => {
  router.push({ path: '/login', query: { redirect: route.fullPath } })
}

/** 加入购物车：未登录跳登录页，登录后直接加购 */
const handleAddToCart = async () => {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    goLogin()
    return
  }
  adding.value = true
  try {
    await cartStore.add(product.value.id, quantity.value)
    ElMessage.success('已加入购物车')
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    adding.value = false
  }
}

/** 提交评价：必须选择可评价订单，后端会再次校验归属与状态 */
const submitReview = async () => {
  if (!selectedOrderId.value) {
    ElMessage.warning('请选择要评价的订单')
    return
  }
  if (!myContent.value.trim()) {
    ElMessage.warning('写点评价内容吧')
    return
  }
  submitting.value = true
  try {
    await userApi.addReview({
      productId: Number(route.params.id),
      orderId: selectedOrderId.value,
      rating: myRating.value,
      content: myContent.value.trim()
    })
    ElMessage.success('评价成功')
    myContent.value = ''
    selectedOrderId.value = null
    reviewPage.value = 0
    await Promise.all([loadReviews(), loadProduct(), loadReviewableOrders()])
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.detail-page {
  padding: var(--space-8) 0 var(--space-16);
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: var(--space-5);
  padding: 6px 0;
  border: none;
  background: transparent;
  color: var(--color-text-secondary);
  font-size: 14px;
  cursor: pointer;
  transition: color var(--duration-base) var(--ease-standard);
}

.back-link:hover {
  color: var(--color-primary-ink);
}

.product-main {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  gap: var(--space-10);
  padding: var(--space-6);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  animation: rise-in var(--duration-slow) var(--ease-standard) both;
}

@media (prefers-reduced-motion: reduce) {
  .product-main {
    animation: none;
  }
}

.media {
  overflow: hidden;
  border-radius: var(--radius-lg);
  background: var(--color-surface-muted);
  aspect-ratio: 1 / 1;
}

.cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0.72;
  transition: opacity var(--duration-slow) var(--ease-standard);
}

.cover.is-loaded {
  opacity: 1;
}

.info {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.seller {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-primary-ink);
}

.title {
  margin-top: var(--space-2);
  font-size: clamp(1.5rem, 2.6vw, 2.25rem);
  font-weight: 750;
  line-height: 1.2;
  letter-spacing: -0.01em;
}

.desc {
  margin-top: var(--space-3);
  color: var(--color-text-secondary);
  line-height: 1.7;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.price-block {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  margin-top: var(--space-6);
  padding-top: var(--space-5);
  border-top: 1px solid var(--color-border);
}

.price {
  font-size: clamp(2rem, 4vw, 2.75rem);
  font-weight: 800;
  line-height: 1;
  color: var(--color-primary-ink);
}

.currency {
  margin-right: 3px;
  font-size: 1.1rem;
  font-weight: 700;
}

.stock {
  font-size: 13px;
  color: var(--color-success);
}

.stock.is-low {
  color: var(--color-warning);
}

.stock.is-out {
  color: var(--color-text-muted);
}

.meta {
  margin-top: var(--space-5);
  border-top: 1px solid var(--color-border);
}

.meta-row {
  display: flex;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-3) 0;
  border-bottom: 1px solid var(--color-border);
  font-size: 14px;
}

.meta-row dt {
  color: var(--color-text-muted);
}

.meta-row dd {
  margin: 0;
  color: var(--color-text);
  font-weight: 500;
}

.buy-row {
  display: flex;
  gap: var(--space-3);
  margin-top: var(--space-6);
}

.buy-btn {
  flex: 1;
  min-height: 44px;
}

.buy-hint {
  margin-top: var(--space-3);
  font-size: 12px;
  color: var(--color-text-muted);
}

.reviews {
  margin-top: var(--space-6);
  padding: var(--space-8) var(--space-6);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  animation: rise-in var(--duration-slow) var(--ease-standard) 80ms both;
}

@media (prefers-reduced-motion: reduce) {
  .reviews {
    animation: none;
  }
}

.reviews-head h2 {
  font-size: 1.25rem;
  font-weight: 700;
}

.reviews-meta {
  margin-top: var(--space-2);
  font-size: 13px;
  color: var(--color-text-muted);
}

.reviews-empty {
  margin-top: var(--space-5);
  color: var(--color-text-muted);
  font-size: 14px;
}

.review-list {
  margin: var(--space-4) 0 0;
  padding: 0;
  list-style: none;
}

.review-item {
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--color-border);
}

.review-item:last-child {
  border-bottom: none;
}

.review-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.review-time {
  font-size: 12px;
  color: var(--color-text-muted);
}

.review-content {
  margin-top: var(--space-2);
  line-height: 1.7;
  color: var(--color-text-secondary);
  white-space: pre-wrap;
}

.review-form {
  margin-top: var(--space-6);
  padding-top: var(--space-6);
  border-top: 1px solid var(--color-border);
}

.review-form h3 {
  font-size: 1rem;
  font-weight: 600;
}

.form-hint {
  margin-top: var(--space-3);
  margin-bottom: var(--space-3);
  font-size: 13px;
  color: var(--color-text-muted);
}

.field-label {
  display: block;
  margin: var(--space-4) 0 var(--space-2);
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-secondary);
}

.order-select {
  width: min(420px, 100%);
}

.rating-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.rating-row .field-label {
  margin: 0;
}

.submit-review {
  margin-top: var(--space-4);
}

.detail-skeleton {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  gap: var(--space-10);
  padding: var(--space-6);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
}

.skeleton-media {
  aspect-ratio: 1 / 1;
  border-radius: var(--radius-lg);
}

.skeleton-copy {
  padding-top: var(--space-4);
}

.skeleton-line {
  height: 16px;
  margin-bottom: var(--space-4);
}

.w-30 { width: 30%; }
.w-40 { width: 40%; }
.w-60 { width: 60%; }
.w-80 { width: 80%; }

.missing {
  padding: var(--space-16) var(--space-6);
  text-align: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
}

.missing-title {
  font-size: 1.1rem;
  font-weight: 700;
}

.missing-hint {
  margin: var(--space-2) 0 var(--space-5);
  color: var(--color-text-muted);
  font-size: 14px;
}

@keyframes rise-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 900px) {
  .product-main,
  .detail-skeleton {
    grid-template-columns: 1fr;
    gap: var(--space-6);
  }

  .media,
  .skeleton-media {
    aspect-ratio: 4 / 3;
  }
}

@media (max-width: 640px) {
  .detail-page {
    padding-top: var(--space-5);
  }

  .product-main,
  .reviews {
    padding: var(--space-5) var(--space-4);
    border-radius: var(--radius-lg);
  }

  .buy-row {
    flex-direction: column;
  }

  .buy-btn {
    width: 100%;
  }

  .order-select {
    width: 100%;
  }
}
</style>
