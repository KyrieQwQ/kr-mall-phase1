<template>
  <div class="compare container">
    <header class="compare-head">
      <h1 class="compare-title">参数对比</h1>
      <div class="compare-actions">
        <button v-if="ids.length" type="button" class="btn btn-sm" @click="clearAll">
          清空对比
        </button>
        <RouterLink to="/" class="btn btn-sm">继续挑选</RouterLink>
      </div>
    </header>

    <div v-if="!ids.length" class="empty">
      <p class="empty-title">还没有加入对比的商品</p>
      <p>在商品详情页点「加入对比」，最多同时对比 4 件。</p>
    </div>

    <div v-else-if="loading" class="skeleton table-skeleton"></div>

    <div v-else-if="data" class="table-wrap">
      <table class="compare-table">
        <thead>
          <tr>
            <th scope="col" class="param-col">商品</th>
            <th v-for="column in data.columns" :key="column.productId" scope="col">
              <div class="head-cell">
                <RouterLink :to="`/product/${column.productId}`">
                  <img :src="column.imageUrl || FALLBACK" :alt="column.name" />
                  <p class="head-name">{{ column.name }}</p>
                </RouterLink>
                <PriceTag :value="column.minPrice" size="sm" />
                <button
                  type="button"
                  class="btn-link remove"
                  @click="remove(column.productId)"
                >移出对比</button>
              </div>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in data.rows" :key="row.name">
            <th scope="row" class="param-col">{{ row.name }}</th>
            <td v-for="(value, index) in row.values" :key="index">
              {{ value || '—' }}
            </td>
          </tr>
          <tr v-if="!data.rows.length">
            <th scope="row" class="param-col">参数</th>
            <td :colspan="data.columns.length" class="faint">
              这些商品还没有可对比的参数
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PriceTag from '../components/PriceTag.vue'
import { compareProducts } from '../api/product'
import { clearCompare, listCompare, removeCompare } from '../composables/useCompare'

/** 对比页：ids 优先取 URL（可分享），否则取本地对比清单 */
const route = useRoute()
const router = useRouter()

const FALLBACK = '/images/product-placeholder.svg'

const ids = ref([])
const data = ref(null)
const loading = ref(false)

const urlIds = computed(() => {
  const raw = route.query.ids
  if (typeof raw !== 'string' || !raw) {
    return []
  }
  return raw
    .split(',')
    .map((item) => Number(item))
    .filter((n) => Number.isFinite(n) && n > 0)
})

async function load() {
  ids.value = urlIds.value.length ? urlIds.value : listCompare()
  if (!ids.value.length) {
    data.value = null
    return
  }
  loading.value = true
  try {
    data.value = await compareProducts(ids.value)
  } catch (e) {
    data.value = null
  } finally {
    loading.value = false
  }
}

function remove(productId) {
  removeCompare(productId)
  refreshAfterChange()
}

function clearAll() {
  clearCompare()
  refreshAfterChange()
}

function refreshAfterChange() {
  const next = listCompare()
  if (urlIds.value.length) {
    router.replace({ query: next.length ? { ids: next.join(',') } : {} })
  } else {
    ids.value = next
    load()
  }
}

onMounted(load)
</script>

<style scoped>
.compare {
  padding-top: var(--space-10);
}

.compare-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  padding-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
  margin-bottom: var(--space-6);
}

.compare-title {
  font-size: var(--text-display);
  letter-spacing: -0.03em;
}

.compare-actions {
  display: flex;
  gap: var(--space-2);
}

.table-wrap {
  overflow-x: auto;
  border: var(--rule);
}

.compare-table {
  width: 100%;
  min-width: 640px;
  border-collapse: collapse;
  font-size: var(--text-sm);
}

.compare-table th,
.compare-table td {
  padding: var(--space-3) var(--space-4);
  border-bottom: var(--rule);
  border-right: var(--rule);
  text-align: left;
  vertical-align: top;
}

.compare-table td:last-child,
.compare-table th:last-child {
  border-right: 0;
}

.param-col {
  width: 160px;
  background: var(--color-bone);
  font-weight: var(--weight-regular);
  color: var(--color-ink-60);
}

.head-cell {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  max-width: 200px;
}

.head-cell img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  background: var(--color-bone);
}

.head-name {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-ink);
}

.remove {
  align-self: flex-start;
  font-size: var(--text-xs);
}

.table-skeleton {
  height: 240px;
}
</style>
