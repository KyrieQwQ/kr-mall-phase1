<template>
  <div class="home container">
    <section class="hero">
      <img
        src="/images/home-banner.jpg"
        alt=""
        class="hero-bg"
        width="1600"
        height="900"
      />
      <div class="hero-overlay" aria-hidden="true"></div>
      <div class="hero-copy">
        <p class="eyebrow" v-motion="reveal(0)">精选商品</p>
        <h1 class="title" v-motion="reveal(1)">
          发现 <span class="gradient-text">精选好物</span>
        </h1>
        <p class="subtitle" v-motion="reveal(2)">多商户精选 · 快速送达 · 安心购物</p>
      </div>
    </section>

    <div class="toolbar" v-motion="reveal(3)">
      <div class="category-bar" role="group" aria-label="商品分类">
        <button
          type="button"
          class="chip"
          :class="{ active: currentCategoryId === null }"
          :aria-pressed="currentCategoryId === null"
          @click="selectCategory(null)"
        >
          <span class="chip-icon" aria-hidden="true">🌌</span>
          全部
        </button>
        <button
          v-for="cat in categories"
          :key="cat.id"
          type="button"
          class="chip"
          :class="{ active: currentCategoryId === cat.id }"
          :aria-pressed="currentCategoryId === cat.id"
          @click="selectCategory(cat.id)"
        >
          <span class="chip-icon" aria-hidden="true">{{ cat.icon || '📁' }}</span>
          {{ cat.name }}
        </button>
      </div>

      <div class="search-box">
        <el-input
          v-model="keyword"
          placeholder="搜索商品..."
          size="large"
          clearable
          aria-label="搜索商品"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix>
            <el-icon color="var(--color-primary-ink)" aria-hidden="true"><Search /></el-icon>
          </template>
          <template #append>
            <el-button class="search-btn" @click="handleSearch">搜索</el-button>
          </template>
        </el-input>
      </div>
    </div>

    <div v-if="loadError" class="state-card">
      <el-alert type="error" :closable="false" show-icon>
        <template #title>商品加载失败：{{ loadError }}</template>
      </el-alert>
      <el-button type="primary" plain @click="loadProducts">重新加载</el-button>
    </div>

    <p v-else-if="!loading && products.length > 0" class="result-meta tabular">
      共 {{ totalDisplay }} 件商品
    </p>

    <div v-if="loading && products.length > 0" class="loading-bar" aria-hidden="true"></div>

    <div class="grid" :aria-busy="loading">
      <template v-if="loading && products.length === 0">
        <ProductCardSkeleton v-for="n in 8" :key="`skeleton-${n}`" />
      </template>

      <div
        v-for="(p, i) in products"
        :key="`${viewKey}-${p.id}`"
        class="motion-reveal"
        v-motion="reveal(i)"
      >
        <ProductCard
          :product="p"
          :adding="addingId === p.id"
          :added="addedId === p.id"
          @add="addToCart"
        />
      </div>
    </div>

    <div v-if="!loading && !loadError && products.length === 0" class="empty-state">
      <el-empty description="没有找到相关商品">
        <el-button
          v-if="currentCategoryId !== null || keyword"
          type="primary"
          plain
          @click="clearFilters"
        >清空筛选</el-button>
      </el-empty>
    </div>

    <PagerBar
      v-if="total > 0"
      :page="page"
      :size="size"
      :total="total"
      :page-sizes="PAGE_SIZE_OPTIONS"
      @update:page="handlePageChange"
      @update:size="handleSizeChange"
    />
  </div>
</template>

<script setup>
/**
 * 商品广场：分类筛选 + 关键字搜索 + 分页网格 + 加购。
 * 业务逻辑与原实现一致；新增的只有 UI 状态（加购反馈、骨架、错误态）。
 */
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { useReducedMotion } from '@vueuse/motion'
import { listProducts, listCategories } from '../api/product'
import { useUserStore } from '../stores/user'
import { useCartStore } from '../stores/cart'
import PagerBar from '../components/PagerBar.vue'
import ProductCard from '../components/ProductCard.vue'
import ProductCardSkeleton from '../components/ProductCardSkeleton.vue'
import { useCountUp } from '../composables/useCountUp'
import { useFlyToCart } from '../composables/useFlyToCart'

const PAGE_SIZE_OPTIONS = [12, 24, 48]

const userStore = useUserStore()
const cartStore = useCartStore()
const reducedMotion = useReducedMotion()

const products = ref([])
const categories = ref([])
const currentCategoryId = ref(null)
const keyword = ref('')
const loading = ref(false)
const loadError = ref('')
const page = ref(0)
const size = ref(12)
const total = ref(0)
const addingId = ref(null)
const addedId = ref(null)
// 每次成功加载后递增，用于让当前页卡片重新播放入场动画
const viewKey = ref(0)
let addedTimer = null

const { flyToCart } = useFlyToCart()
const { displayed: totalDisplay } = useCountUp(total, { reducedMotion })

/** 入场动效：reduced-motion 下返回空 variants，内容直接可见 */
const reveal = (index = 0) => {
  if (reducedMotion.value) return {}
  return {
    initial: { opacity: 0, y: 14 },
    enter: {
      opacity: 1,
      y: 0,
      transition: {
        duration: 420,
        delay: Math.min(index, 11) * 45,
        ease: [0.22, 1, 0.36, 1]
      }
    }
  }
}

/** 拉取平台公共分类（商家私有分类不会出现在前台） */
const loadCategories = async () => {
  try {
    categories.value = (await listCategories()) || []
  } catch (e) { /* 拦截器已提示 */ }
}

/** 拉取商品分页数据 */
const loadProducts = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const result = await listProducts({
      categoryId: currentCategoryId.value ?? undefined,
      keyword: keyword.value.trim() || undefined,
      page: page.value,
      size: size.value
    })
    products.value = result?.content || []
    total.value = result?.totalElements || 0
    viewKey.value += 1
  } catch (e) {
    loadError.value = e?.message || '网络异常'
    products.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

onMounted(() => Promise.all([loadCategories(), loadProducts()]))
onBeforeUnmount(() => {
  if (addedTimer) clearTimeout(addedTimer)
})

/** 切换分类：回到第一页 */
const selectCategory = (id) => {
  currentCategoryId.value = id
  page.value = 0
  loadProducts()
}

/** 搜索：回到第一页 */
const handleSearch = () => {
  page.value = 0
  loadProducts()
}

/** 清空分类与搜索条件 */
const clearFilters = () => {
  currentCategoryId.value = null
  keyword.value = ''
  page.value = 0
  loadProducts()
}

const handlePageChange = (nextPage) => {
  page.value = nextPage
  loadProducts()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  loadProducts()
}

/** 加购：未登录只提示（与原行为一致，不跳转） */
const addToCart = async (product, sourceEl) => {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    return
  }
  addingId.value = product.id
  try {
    await cartStore.add(product.id, 1)
    flyToCart(sourceEl)
    ElMessage.success('已加入购物车')
    addedId.value = product.id
    if (addedTimer) clearTimeout(addedTimer)
    addedTimer = setTimeout(() => { addedId.value = null }, 1200)
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    addingId.value = null
  }
}
</script>

<style scoped>
.home {
  padding: var(--space-12) 0 var(--space-16);
}

.hero {
  position: relative;
  display: flex;
  align-items: center;
  min-height: 440px;
  padding: var(--space-10) var(--space-12);
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface-muted);
}

.hero-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center;
}

.hero-overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    90deg,
    color-mix(in srgb, var(--color-bg) 96%, transparent) 0%,
    color-mix(in srgb, var(--color-bg) 88%, transparent) 34%,
    color-mix(in srgb, var(--color-bg) 24%, transparent) 60%,
    transparent 80%
  );
}

.hero-copy {
  position: relative;
  z-index: 1;
  max-width: 480px;
}

.eyebrow {
  margin-bottom: var(--space-3);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--color-primary-ink);
}

.title {
  font-size: clamp(2rem, 4vw, 3rem);
  font-weight: 800;
  line-height: 1.15;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.gradient-text {
  background: var(--gradient-text);
  background-size: 220% 100%;
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  animation: gradient-shift 8s ease-in-out infinite alternate;
}

.subtitle {
  margin-top: var(--space-4);
  font-size: 15px;
  color: var(--color-text-secondary);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) 0;
  border-top: 1px solid var(--color-border);
  border-bottom: 1px solid var(--color-border);
}

.category-bar {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  overflow-x: auto;
  padding: 2px;
  scroll-snap-type: x proximity;
  scrollbar-width: none;
}

.category-bar::-webkit-scrollbar {
  display: none;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: none;
  min-height: 40px;
  padding: 0 var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  scroll-snap-align: start;
  transition: background-color var(--duration-base) var(--ease-standard),
    color var(--duration-base) var(--ease-standard),
    border-color var(--duration-base) var(--ease-standard);
}

.chip:hover {
  background: var(--color-primary-soft);
  color: var(--color-primary-ink);
  border-color: var(--color-primary);
}

.chip.active {
  background: var(--color-primary);
  color: var(--color-on-primary);
  border-color: var(--color-primary);
}

.chip-icon {
  font-size: 15px;
}

.search-box {
  flex: 0 1 360px;
  min-width: 240px;
}

.search-box :deep(.el-input__wrapper) {
  transition: box-shadow var(--duration-base) var(--ease-standard);
}

.search-box:focus-within :deep(.el-input__wrapper) {
  box-shadow: 0 0 0 1px var(--color-primary),
    0 10px 30px rgba(79, 70, 229, 0.16);
}

.search-btn {
  color: var(--color-primary-ink);
  font-weight: 600;
}

.result-meta {
  margin-top: var(--space-4);
  font-size: 13px;
  color: var(--color-text-muted);
}

.loading-bar {
  height: 2px;
  margin-top: var(--space-2);
  border-radius: var(--radius-pill);
  background: linear-gradient(90deg, transparent, var(--color-primary), transparent);
  background-size: 50% 100%;
  background-repeat: no-repeat;
  animation: loading-slide 1.6s var(--ease-in-out) infinite;
}

@keyframes loading-slide {
  from {
    background-position: -50% 0;
  }
  to {
    background-position: 150% 0;
  }
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: var(--space-6);
  margin-top: var(--space-6);
}

.motion-reveal {
  min-width: 0;
}

.state-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  margin-top: var(--space-6);
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
}

.empty-state {
  margin-top: var(--space-10);
}

.empty-state :deep(.el-empty__image) {
  animation: float-soft 3s ease-in-out infinite;
}

@media (max-width: 900px) {
  .hero {
    min-height: 420px;
    align-items: flex-end;
    padding: var(--space-8) var(--space-6);
    margin-bottom: var(--space-5);
  }

  .hero-overlay {
    background: linear-gradient(
      0deg,
      color-mix(in srgb, var(--color-bg) 96%, transparent) 0%,
      color-mix(in srgb, var(--color-bg) 84%, transparent) 42%,
      color-mix(in srgb, var(--color-bg) 12%, transparent) 72%,
      transparent 100%
    );
  }

  .hero-copy {
    max-width: none;
  }
}

@media (max-width: 640px) {
  .hero {
    min-height: 380px;
    padding: var(--space-6) var(--space-5);
  }
}

@media (max-width: 768px) {
  .home {
    padding-top: var(--space-8);
  }

  .toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .search-box {
    flex: 1 1 auto;
    min-width: 0;
  }
}

@media (max-width: 640px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--space-4);
  }
}

@media (max-width: 380px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
