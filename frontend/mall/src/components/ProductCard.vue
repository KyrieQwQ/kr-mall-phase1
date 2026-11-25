<template>
  <article class="cell" :class="{ 'cell-out': !hasStock }">
    <RouterLink :to="`/product/${product.id}`" class="cell-link">
      <div class="cell-media">
        <img
          :src="imageSrc"
          :alt="product.name"
          loading="lazy"
          decoding="async"
          @error="onImageError"
        />
        <span v-if="selfOperated" class="cell-badge">自营</span>
        <span v-if="!hasStock" class="cell-stock">暂时缺货</span>
      </div>

      <div class="cell-body">
        <p class="cell-meta">
          <span>{{ product.brandName || '无品牌' }}</span>
          <span class="cell-dot" aria-hidden="true">·</span>
          <span>{{ product.shopName }}</span>
        </p>
        <h3 class="cell-name">{{ product.name }}</h3>
        <p v-if="product.subTitle" class="cell-sub">{{ product.subTitle }}</p>
      </div>
    </RouterLink>

    <div class="cell-foot">
      <PriceTag :value="product.minPrice" size="md" :suffix="isRange ? '起' : ''" />
      <RouterLink :to="`/product/${product.id}`" class="cell-cta">
        {{ hasOptions ? '选规格' : '查看' }}
      </RouterLink>
    </div>
  </article>
</template>

<script setup>
import { computed, ref } from 'vue'
import PriceTag from './PriceTag.vue'

const props = defineProps({
  product: { type: Object, required: true }
})

const FALLBACK = '/images/product-placeholder.svg'

const failed = ref(false)

const imageSrc = computed(() =>
  failed.value || !props.product.imageUrl ? FALLBACK : props.product.imageUrl
)

const hasStock = computed(() => props.product.hasStock !== false)

const isRange = computed(
  () => Number(props.product.maxPrice) > Number(props.product.minPrice)
)

/** 一期只有一个自营店铺，店铺名带「自营」即视为平台自营货 */
const selfOperated = computed(() => String(props.product.shopName || '').includes('自营'))

/** 用价格区间粗略判断是否多规格：有区间就说明规格不止一个 */
const hasOptions = computed(() => isRange.value)

function onImageError() {
  failed.value = true
}
</script>

<style scoped>
.cell {
  display: flex;
  flex-direction: column;
  background: var(--color-paper);
  padding: var(--space-4);
  transition: background var(--duration-fast) var(--ease-standard);
}

.cell:hover {
  background: var(--color-bone);
}

.cell-link {
  display: block;
  color: inherit;
}

.cell-media {
  position: relative;
  aspect-ratio: 4 / 3;
  background: var(--color-bone);
  overflow: hidden;
}

.cell-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform var(--duration-slow) var(--ease-standard);
}

.cell:hover .cell-media img {
  transform: scale(1.03);
}

.cell-badge {
  position: absolute;
  left: 0;
  top: 0;
  padding: 2px var(--space-2);
  background: var(--color-tag);
  color: var(--color-tag-ink);
  font-size: var(--text-xs);
  font-weight: var(--weight-bold);
}

.cell-stock {
  position: absolute;
  right: 0;
  bottom: 0;
  padding: 2px var(--space-2);
  background: var(--color-ink);
  color: var(--color-on-ink);
  font-size: var(--text-xs);
}

.cell-body {
  padding-top: var(--space-3);
}

.cell-meta {
  display: flex;
  gap: 4px;
  font-size: var(--text-xs);
  color: var(--color-ink-30);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cell-dot {
  color: var(--color-rule-strong);
}

.cell-name {
  margin-top: var(--space-1);
  font-size: var(--text-base);
  font-weight: var(--weight-medium);
  line-height: 1.35;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.cell-sub {
  margin-top: 2px;
  font-size: var(--text-xs);
  color: var(--color-ink-60);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cell-foot {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-2);
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: var(--rule);
}

.cell-cta {
  font-size: var(--text-xs);
  color: var(--color-ink-60);
  border-bottom: 1px solid var(--color-rule-strong);
  padding-bottom: 1px;
  white-space: nowrap;
}

.cell-cta:hover {
  color: var(--color-ink);
  border-color: var(--color-ink);
}

.cell-out .cell-media img {
  opacity: 0.55;
}
</style>
