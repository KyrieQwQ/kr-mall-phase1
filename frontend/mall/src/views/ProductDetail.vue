<template>
  <div v-if="product" class="detail container">
    <nav class="crumb" aria-label="面包屑">
      <RouterLink to="/">首页</RouterLink>
      <span aria-hidden="true">/</span>
      <RouterLink v-if="channel" :to="`/c/${channel.slug}`">{{ channel.name }}</RouterLink>
      <span v-if="channel" aria-hidden="true">/</span>
      <span class="crumb-current">{{ product.name }}</span>
    </nav>

    <div class="detail-top">
      <div class="gallery">
        <img :src="imageSrc" :alt="product.name" @error="imageFailed = true" />
      </div>

      <div class="info">
        <p class="info-brand">
          <RouterLink v-if="product.brand" :to="`/brand/${product.brand.id}`">
            {{ product.brand.name }}
          </RouterLink>
          <span v-else class="faint">无品牌</span>
          <span class="faint">· {{ product.shopName }}</span>
        </p>

        <h1 class="info-name">{{ product.name }}</h1>
        <p v-if="product.subTitle" class="info-sub">{{ product.subTitle }}</p>

        <div class="price-block">
          <PriceTag
            :value="currentPrice"
            size="lg"
            :suffix="showFrom ? '起' : ''"
          />
          <span v-if="product.reviewCount" class="price-review faint">
            已有 {{ product.reviewCount }} 条评价<span v-if="product.avgRating">
              · 平均 {{ product.avgRating }} 分</span>
          </span>
        </div>

        <SkuSelector
          v-if="product.specs.length"
          :specs="product.specs"
          :skus="product.skus"
          :selection="selection"
          :all-sold-out="allSoldOut"
          @update:selection="onSelect"
        />

        <div class="qty">
          <span class="qty-label">数量</span>
          <div class="qty-stepper">
            <button type="button" class="qty-btn" :disabled="quantity <= 1" @click="step(-1)">−</button>
            <input
              v-model.number="quantity"
              class="qty-input num"
              type="number"
              min="1"
              :max="maxQuantity"
              aria-label="购买数量"
            />
            <button
              type="button"
              class="qty-btn"
              :disabled="quantity >= maxQuantity"
              @click="step(1)"
            >+</button>
          </div>
          <span class="qty-stock faint">
            {{ stock > 0 ? `库存 ${stock} 件` : '暂时缺货' }}
          </span>
        </div>

        <div class="actions">
          <button
            type="button"
            class="btn btn-primary btn-block"
            :disabled="!canBuy || adding"
            @click="addToCart"
          >
            {{ actionLabel }}
          </button>
          <button type="button" class="btn" @click="addToCompare">
            {{ inCompare ? '已在对比' : '加入对比' }}
          </button>
        </div>

        <p v-if="hint" class="hint">{{ hint }}</p>
      </div>
    </div>

    <section class="block">
      <div class="section-head">
        <h2 class="section-title">参数</h2>
      </div>
      <table class="params">
        <tbody>
          <tr v-for="param in product.params" :key="param.name">
            <th scope="row">{{ param.name }}</th>
            <td>{{ param.value }}</td>
          </tr>
          <tr v-if="!product.params.length">
            <td class="faint" colspan="2">这件商品暂未填写参数</td>
          </tr>
        </tbody>
      </table>
    </section>

    <section class="block">
      <div class="section-head">
        <h2 class="section-title">评价</h2>
        <span class="faint">{{ reviews.total }} 条</span>
      </div>

      <div v-if="reviews.content.length" class="reviews">
        <article v-for="review in reviews.content" :key="review.id" class="review">
          <div class="review-head">
            <span class="review-user">{{ review.nickname || review.username || '匿名用户' }}</span>
            <span class="review-stars" :aria-label="`${review.rating} 分`">
              {{ '★'.repeat(review.rating || 0) }}<span class="faint">{{
                '★'.repeat(5 - (review.rating || 0))
              }}</span>
            </span>
            <span class="review-time faint">{{ formatTime(review.createdAt) }}</span>
          </div>
          <p class="review-body">{{ review.content }}</p>
        </article>
      </div>
      <p v-else class="faint empty-inline">还没有评价，买过的用户可以先说两句。</p>

      <form v-if="reviewableOrders.length" class="review-form" @submit.prevent="submitReview">
        <h3 class="review-form-title">写评价</h3>
        <div class="review-form-row">
          <label class="field-label" for="review-order">选择订单</label>
          <select id="review-order" v-model="reviewForm.orderId" class="input">
            <option v-for="order in reviewableOrders" :key="order.id" :value="order.id">
              {{ order.orderNo || order.id }} · {{ formatTime(order.createdAt) }}
            </option>
          </select>
        </div>
        <div class="review-form-row">
          <label class="field-label" for="review-rating">评分</label>
          <select id="review-rating" v-model.number="reviewForm.rating" class="input">
            <option v-for="n in 5" :key="n" :value="n">{{ n }} 分</option>
          </select>
        </div>
        <div class="review-form-row">
          <label class="field-label" for="review-content">内容</label>
          <textarea
            id="review-content"
            v-model="reviewForm.content"
            class="input review-textarea"
            rows="3"
            maxlength="500"
            placeholder="用起来怎么样？"
          />
        </div>
        <button type="submit" class="btn btn-primary">提交评价</button>
      </form>
    </section>
  </div>

  <div v-else-if="loading" class="container loading-block">
    <div class="skeleton line"></div>
    <div class="skeleton line short"></div>
  </div>

  <div v-else class="container empty">
    <p class="empty-title">商品不存在或已下架</p>
    <RouterLink to="/" class="btn">回到首页</RouterLink>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PriceTag from '../components/PriceTag.vue'
import SkuSelector from '../components/SkuSelector.vue'
import { getProduct, listCategories } from '../api/product'
import { addReview, listReviewableOrders, listReviews } from '../api/user'
import { useCartStore } from '../stores/cart'
import { useUserStore } from '../stores/user'
import {
  buildMatrix,
  defaultSelection,
  priceRange,
  resolveSku,
  stockOf
} from '../composables/useSkuMatrix'
import { addCompare, listCompare } from '../composables/useCompare'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()
const userStore = useUserStore()

const FALLBACK = '/images/product-placeholder.svg'

const product = ref(null)
const channel = ref(null)
const loading = ref(true)
const imageFailed = ref(false)
const selection = ref({})
const quantity = ref(1)
const adding = ref(false)
const added = ref(false)
const inCompare = ref(false)
const hint = ref('')

const reviews = ref({ content: [], total: 0 })
const reviewableOrders = ref([])
const reviewForm = ref({ orderId: null, rating: 5, content: '' })

const imageSrc = computed(() => {
  if (imageFailed.value || !product.value) {
    return FALLBACK
  }
  const sku = currentSku.value
  return sku?.imageUrl || product.value.imageUrl || FALLBACK
})

const currentSku = computed(() => {
  if (!product.value) {
    return null
  }
  return resolveSku(
    buildMatrix(product.value.specs, product.value.skus),
    product.value.specs,
    selection.value
  )
})

const priceInfo = computed(() => priceRange(product.value?.skus || []))

const currentPrice = computed(() => {
  if (currentSku.value) {
    return currentSku.value.price
  }
  return priceInfo.value.min
})

/** 没有选中 SKU 时，价格是区间的最低值，要带「起」 */
const showFrom = computed(() => !currentSku.value && !priceInfo.value.single)

const stock = computed(() => (currentSku.value ? stockOf(currentSku.value) : 0))

/** 整件商品一件都没有：此时仍允许选规格看价格，但按钮显示缺货而不是「请选择」 */
const allSoldOut = computed(
  () => Boolean(product.value?.skus?.length) && (product.value?.totalStock || 0) <= 0
)

const maxQuantity = computed(() => Math.max(1, Math.min(stock.value || 1, 99)))

const canBuy = computed(() => Boolean(currentSku.value) && stock.value > 0)

const actionLabel = computed(() => {
  if (adding.value) return '加入中…'
  if (added.value) return '已加入购物车'
  if (allSoldOut.value) return '暂时缺货'
  if (!product.value?.specs?.length) return '加入购物车'
  if (!currentSku.value) {
    const missing = product.value.specs
      .filter((group) => selection.value[group.id] == null)
      .map((group) => group.name)
    return `请选择 ${missing.join(' / ')}`
  }
  if (stock.value <= 0) return '该规格暂时缺货'
  return '加入购物车'
})

function onSelect(next) {
  selection.value = next
  quantity.value = 1
  hint.value = ''
}

function step(delta) {
  const next = Number(quantity.value || 1) + delta
  quantity.value = Math.min(Math.max(next, 1), maxQuantity.value)
}

async function loadProduct() {
  loading.value = true
  imageFailed.value = false
  try {
    const detail = await getProduct(route.params.id)
    product.value = detail
    selection.value = defaultSelection(
      buildMatrix(detail.specs, detail.skus),
      detail.specs
    )
    inCompare.value = listCompare().includes(detail.id)

    // 面包屑：用分类 id 反查频道
    if (detail.categoryId) {
      const tree = await listCategories().catch(() => [])
      for (const root of tree || []) {
        if (root.id === detail.categoryId) {
          channel.value = root
          break
        }
        if (root.children?.some((child) => child.id === detail.categoryId)) {
          channel.value = root
          break
        }
      }
    }
  } catch (e) {
    product.value = null
  } finally {
    loading.value = false
  }
}

async function loadReviews() {
  try {
    reviews.value = await listReviews(route.params.id, { page: 0, size: 5 })
  } catch (e) {
    reviews.value = { content: [], total: 0 }
  }
}

async function loadReviewable() {
  if (!userStore.isLoggedIn) {
    reviewableOrders.value = []
    return
  }
  try {
    reviewableOrders.value = (await listReviewableOrders(route.params.id)) || []
    if (reviewableOrders.value.length && !reviewForm.value.orderId) {
      reviewForm.value.orderId = reviewableOrders.value[0].id
    }
  } catch (e) {
    reviewableOrders.value = []
  }
}

async function addToCart() {
  if (!canBuy.value) {
    return
  }
  if (!userStore.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  adding.value = true
  hint.value = ''
  try {
    await cartStore.add(currentSku.value.id, Number(quantity.value || 1))
    added.value = true
    window.setTimeout(() => {
      added.value = false
    }, 1600)
  } catch (e) {
    hint.value = e?.message || '加入购物车失败，请稍后重试'
  } finally {
    adding.value = false
  }
}

function addToCompare() {
  const result = addCompare(product.value.id)
  if (result.ok) {
    inCompare.value = true
    ElMessage.success('已加入对比')
  } else {
    ElMessage.warning(result.reason)
  }
}

async function submitReview() {
  if (!reviewForm.value.orderId || !reviewForm.value.content.trim()) {
    ElMessage.warning('请选择订单并填写评价内容')
    return
  }
  await addReview({
    productId: Number(product.value.id),
    orderId: reviewForm.value.orderId,
    rating: reviewForm.value.rating,
    content: reviewForm.value.content.trim()
  })
  reviewForm.value.content = ''
  ElMessage.success('评价已提交')
  await Promise.all([loadReviews(), loadProduct(), loadReviewable()])
}

function formatTime(raw) {
  if (!raw) {
    return ''
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return String(raw)
  }
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

watch(
  () => route.params.id,
  () => {
    if (!route.params.id) return
    loadProduct()
    loadReviews()
    loadReviewable()
  }
)

onMounted(() => {
  loadProduct()
  loadReviews()
  loadReviewable()
})
</script>

<style scoped>
.detail {
  padding-top: var(--space-6);
}

.crumb {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--text-xs);
  color: var(--color-ink-30);
}

.crumb a:hover {
  color: var(--color-ink);
}

.crumb-current {
  color: var(--color-ink-60);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-top {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: var(--space-10);
  margin-top: var(--space-6);
  padding-bottom: var(--space-10);
  border-bottom: 2px solid var(--color-ink);
}

.gallery {
  background: var(--color-bone);
  aspect-ratio: 4 / 3;
  border: var(--rule);
}

.gallery img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.info-brand {
  display: flex;
  gap: 6px;
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.info-brand a {
  color: var(--color-ink);
  border-bottom: 1px solid var(--color-rule-strong);
}

.info-name {
  margin-top: var(--space-3);
  font-size: var(--text-display);
  letter-spacing: -0.02em;
}

.info-sub {
  margin-top: var(--space-2);
  color: var(--color-ink-60);
}

.price-block {
  display: flex;
  align-items: baseline;
  gap: var(--space-4);
  flex-wrap: wrap;
  margin: var(--space-6) 0;
  padding: var(--space-4) 0;
  border-top: var(--rule);
  border-bottom: var(--rule);
}

.price-review {
  font-size: var(--text-xs);
}

.qty {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-top: var(--space-6);
}

.qty-label {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.qty-stepper {
  display: inline-flex;
  border: var(--rule-strong);
}

.qty-btn {
  width: 34px;
  height: 34px;
  border: 0;
  background: var(--color-paper);
  color: var(--color-ink);
  font-size: var(--text-lg);
  cursor: pointer;
}

.qty-btn:disabled {
  color: var(--color-ink-30);
  cursor: not-allowed;
}

.qty-input {
  width: 56px;
  height: 34px;
  border: 0;
  border-left: var(--rule);
  border-right: var(--rule);
  text-align: center;
  font: inherit;
  font-family: var(--font-num);
  background: var(--color-paper);
  color: var(--color-ink);
  appearance: textfield;
}

.qty-input::-webkit-outer-spin-button,
.qty-input::-webkit-inner-spin-button {
  appearance: none;
  margin: 0;
}

.qty-stock {
  font-size: var(--text-xs);
}

.actions {
  display: flex;
  gap: var(--space-3);
  margin-top: var(--space-6);
}

.actions .btn-primary {
  flex: 2;
}

.actions .btn {
  flex: 1;
}

.hint {
  margin-top: var(--space-3);
  font-size: var(--text-sm);
  color: var(--color-alert);
}

.block {
  padding-top: var(--space-10);
}

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-4);
  padding-bottom: var(--space-3);
  margin-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
}

.params {
  width: 100%;
  border-collapse: collapse;
  font-size: var(--text-sm);
}

.params th,
.params td {
  padding: var(--space-3) var(--space-2);
  border-bottom: var(--rule);
  text-align: left;
  vertical-align: top;
}

.params th {
  width: 160px;
  color: var(--color-ink-60);
  font-weight: var(--weight-regular);
}

.reviews {
  display: flex;
  flex-direction: column;
}

.review {
  padding: var(--space-5) 0;
  border-bottom: var(--rule);
}

.review-head {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  font-size: var(--text-sm);
}

.review-user {
  font-weight: var(--weight-medium);
}

.review-stars {
  color: var(--color-alert);
  font-family: var(--font-num);
}

.review-time {
  margin-left: auto;
  font-size: var(--text-xs);
}

.review-body {
  margin-top: var(--space-2);
  color: var(--color-ink-60);
}

.empty-inline {
  padding: var(--space-6) 0;
}

.review-form {
  margin-top: var(--space-6);
  padding: var(--space-5);
  border: var(--rule);
  background: var(--color-bone);
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  max-width: 520px;
}

.review-form-title {
  font-size: var(--text-base);
}

.review-form-row {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.review-textarea {
  padding: var(--space-2) var(--space-3);
  min-height: 84px;
  resize: vertical;
}

.loading-block {
  padding: var(--space-16) 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.loading-block .line {
  height: 16px;
}

.loading-block .short {
  width: 40%;
}

@media (max-width: 860px) {
  .detail-top {
    grid-template-columns: minmax(0, 1fr);
    gap: var(--space-6);
  }
}
</style>
