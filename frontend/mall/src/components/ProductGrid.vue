<template>
  <div class="grid-wrap">
    <div v-if="loading" class="grid" :style="gridStyle">
      <ProductCardSkeleton v-for="n in skeletonCount" :key="n" />
    </div>

    <div v-else-if="!products.length" class="empty">
      <p class="empty-title">没有符合条件的商品</p>
      <p>试试减少筛选条件，或者换个关键词。</p>
      <button v-if="showClear" type="button" class="btn btn-sm clear" @click="$emit('clear')">
        清空筛选
      </button>
    </div>

    <div v-else class="grid" :style="gridStyle">
      <ProductCard v-for="product in products" :key="product.id" :product="product" />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import ProductCard from './ProductCard.vue'
import ProductCardSkeleton from './ProductCardSkeleton.vue'

/**
 * 商品网格：用 1px 细线而不是卡片分隔。
 * 做法是把网格背景设成线色，格子之间留 1px 间隙，格子自身铺纸白——不需要给每个格子写边框。
 */
const props = defineProps({
  products: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  columns: { type: Number, default: 4 },
  showClear: { type: Boolean, default: false }
})

defineEmits(['clear'])

const skeletonCount = computed(() => Math.max(props.columns * 2, 4))

const gridStyle = computed(() => ({
  '--cols': String(props.columns)
}))
</script>

<style scoped>
.grid-wrap {
  background: var(--color-rule);
  /* 外框一条线，格与格之间的 1px 间隙露出背景色，就是分隔线 */
  border: var(--rule);
}

.grid {
  display: grid;
  grid-template-columns: repeat(var(--cols), minmax(0, 1fr));
  gap: 1px;
}

@media (max-width: 1100px) {
  .grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 820px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 520px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.empty {
  background: var(--color-paper);
}

.clear {
  margin-top: var(--space-4);
}
</style>
