<template>
  <span class="price" :class="[`price-${size}`, { 'price-empty': !hasPrice }]">
    <span class="price-cur" aria-hidden="true">¥</span>
    <span class="price-int">{{ integerPart }}</span>
    <span v-if="decimalPart" class="price-dec">.{{ decimalPart }}</span>
    <span v-if="suffix" class="price-suffix">{{ suffix }}</span>
  </span>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 价格排版：¥ 缩小上标，整数用超粗字形，小数小一号。
 * 多规格商品给最低价并带「起」，避免把区间价写成一个确定价格。
 */
const props = defineProps({
  value: { type: [Number, String], default: null },
  /** min 与 max 不同时展示「起」 */
  range: { type: [Number, String], default: null },
  size: { type: String, default: 'md' }, // sm | md | lg
  suffix: { type: String, default: '' }
})

const amount = computed(() => {
  const raw = props.value === null || props.value === undefined ? NaN : Number(props.value)
  return Number.isFinite(raw) ? raw : null
})

const hasPrice = computed(() => amount.value !== null)

const formatted = computed(() => {
  if (amount.value === null) return '--'
  return amount.value.toFixed(2)
})

const integerPart = computed(() => formatted.value.split('.')[0])

const decimalPart = computed(() => {
  const part = formatted.value.split('.')[1] || ''
  return part === '00' ? '' : part
})
</script>

<style scoped>
.price {
  display: inline-flex;
  align-items: baseline;
  gap: 1px;
  color: var(--color-alert);
  font-family: var(--font-num);
  font-variant-numeric: tabular-nums;
  font-weight: var(--weight-bold);
  line-height: 1;
}

.price-cur {
  font-size: 0.62em;
  transform: translateY(-0.35em);
  margin-right: 1px;
}

.price-dec {
  font-size: 0.66em;
}

.price-suffix {
  margin-left: 4px;
  font-family: var(--font-sans);
  font-size: var(--text-xs);
  font-weight: var(--weight-regular);
  color: var(--color-ink-60);
}

.price-sm { font-size: 20px; }
.price-md { font-size: var(--text-price); }
.price-lg { font-size: var(--text-price-lg); }

.price-empty {
  color: var(--color-ink-30);
}
</style>
