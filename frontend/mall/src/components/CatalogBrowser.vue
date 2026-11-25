<template>
  <section class="browser container">
    <header class="browser-head">
      <div>
        <h1 class="browser-title">{{ title }}</h1>
        <p v-if="description" class="browser-desc faint">{{ description }}</p>
      </div>
      <p class="browser-total num">{{ total }} 件商品</p>
    </header>

    <div class="browser-body">
      <FilterBar
        v-if="!hideFilters"
        :facets="facets"
        :filter="filter"
        @change="applyFilter"
      />

      <div class="browser-main">
        <div class="sortbar">
          <button
            v-for="option in sortOptions"
            :key="option.value"
            type="button"
            class="sort"
            :class="{ active: filter.sort === option.value }"
            @click="applyFilter({ ...filter, sort: option.value, page: 0 })"
          >
            {{ option.label }}
          </button>
          <span v-if="activeCount > 0" class="sort-active-count faint">
            已筛 {{ activeCount }} 项
          </span>
        </div>

        <ProductGrid
          :products="products"
          :loading="loading"
          :columns="4"
          :show-clear="activeCount > 0"
          @clear="clearFilters"
        />

        <Pager
          :page="page"
          :total-pages="totalPages"
          :total-elements="total"
          @change="goPage"
        />
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import FilterBar from './FilterBar.vue'
import ProductGrid from './ProductGrid.vue'
import Pager from './Pager.vue'
import { listFacets, listProducts } from '../api/product'
import {
  activeFilterCount,
  parseFilter,
  toParams,
  toQuery
} from '../composables/useFilterQuery'

/**
 * 目录浏览：频道页、搜索页、品牌馆共用。
 * 筛选状态全部在 URL 上，页面只负责「把 URL 变成请求」和「把点击变成 URL」。
 */
const props = defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  /** 固定传给后端的参数，例如 { category: 'digital' } 或 { q: '耳机' } 或 { brand: 1 } */
  baseParams: { type: Object, default: () => ({}) },
  hideFilters: { type: Boolean, default: false },
  hideBrandFacet: { type: Boolean, default: false }
})

const route = useRoute()
const router = useRouter()

const sortOptions = [
  { value: 'default', label: '综合' },
  { value: 'sales_desc', label: '销量' },
  { value: 'price_asc', label: '价格升序' },
  { value: 'price_desc', label: '价格降序' },
  { value: 'new', label: '最新' }
]

const filter = ref(parseFilter(route.query))
const products = ref([])
const facets = ref({ brands: [], specs: [], total: 0 })
const total = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const page = computed(() => filter.value.page)

const activeCount = computed(() => activeFilterCount(filter.value))

let requestId = 0

async function fetchAll() {
  const current = ++requestId
  loading.value = true
  try {
    const params = toParams(filter.value, props.baseParams)
    const [list, facet] = await Promise.all([
      listProducts(params),
      listFacets({ ...params, page: 0, size: 1 }).catch(() => null)
    ])
    if (current !== requestId) {
      return
    }
    products.value = list.content || []
    total.value = list.totalElements || 0
    totalPages.value = list.totalPages || 0
    if (facet) {
      facets.value = props.hideBrandFacet
        ? { ...facet, brands: [] }
        : facet
    }
  } catch (e) {
    if (current === requestId) {
      products.value = []
      total.value = 0
      totalPages.value = 0
    }
  } finally {
    if (current === requestId) {
      loading.value = false
    }
  }
}

/** 点击筛选：先把状态写进 URL，再由 watch 统一触发请求，避免两处各请求一次 */
function applyFilter(next) {
  router.replace({ query: toQuery(next, route.query.q ? { q: route.query.q } : {}) })
}

function clearFilters() {
  applyFilter({ ...filter.value, brand: [], spec: [], price: '', page: 0 })
}

function goPage(next) {
  applyFilter({ ...filter.value, page: next })
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

watch(
  () => route.query,
  () => {
    filter.value = parseFilter(route.query)
    fetchAll()
  },
  { immediate: true }
)
</script>

<style scoped>
.browser {
  padding-top: var(--space-8);
}

.browser-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  padding-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
}

.browser-title {
  font-size: var(--text-display);
  letter-spacing: -0.03em;
}

.browser-desc {
  margin-top: var(--space-2);
  font-size: var(--text-sm);
}

.browser-total {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
  white-space: nowrap;
}

.browser-body {
  display: flex;
  gap: var(--space-6);
  padding-top: var(--space-6);
}

.browser-main {
  flex: 1;
  min-width: 0;
}

.sortbar {
  display: flex;
  align-items: center;
  gap: var(--space-5);
  padding-bottom: var(--space-3);
  margin-bottom: var(--space-4);
  border-bottom: var(--rule);
}

.sort {
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-ink-60);
  font-size: var(--text-sm);
  cursor: pointer;
  transition: color var(--duration-fast) var(--ease-standard);
}

.sort:hover {
  color: var(--color-ink);
}

.sort.active {
  color: var(--color-ink);
  font-weight: var(--weight-bold);
}

.sort-active-count {
  margin-left: auto;
  font-size: var(--text-xs);
}

@media (max-width: 900px) {
  .browser-body {
    flex-direction: column;
  }
}
</style>
