<template>
  <aside class="filters" aria-label="筛选">
    <div class="filters-head">
      <h2 class="filters-title">筛选</h2>
      <button
        v-if="activeCount > 0"
        type="button"
        class="btn-link"
        @click="$emit('change', { ...filter, brand: [], spec: [], price: '', page: 0 })"
      >
        清空 {{ activeCount }}
      </button>
    </div>

    <section v-if="brands.length" class="group">
      <h3 class="group-title">品牌</h3>
      <ul class="options">
        <li v-for="brand in brands" :key="brand.id">
          <button
            type="button"
            class="option"
            :class="{ selected: filter.brand.includes(brand.id) }"
            :aria-pressed="filter.brand.includes(brand.id)"
            @click="$emit('change', toggleBrand(filter, brand.id))"
          >
            <span class="marker" aria-hidden="true"></span>
            <span class="option-name">{{ brand.name }}</span>
            <span class="option-count num">{{ brand.count }}</span>
          </button>
        </li>
      </ul>
    </section>

    <section class="group">
      <h3 class="group-title">价格</h3>
      <ul class="options">
        <li v-for="preset in pricePresets" :key="preset.value">
          <button
            type="button"
            class="option"
            :class="{ selected: filter.price === preset.value }"
            :aria-pressed="filter.price === preset.value"
            @click="$emit('change', { ...filter, price: filter.price === preset.value ? '' : preset.value, page: 0 })"
          >
            <span class="marker" aria-hidden="true"></span>
            <span class="option-name">{{ preset.label }}</span>
          </button>
        </li>
      </ul>

      <form class="price-custom" @submit.prevent="applyCustomPrice">
        <label class="sr-only" for="price-min">最低价</label>
        <input
          id="price-min"
          v-model="customMin"
          class="input price-input"
          type="number"
          min="0"
          inputmode="numeric"
          placeholder="¥"
        />
        <span class="price-sep" aria-hidden="true">—</span>
        <label class="sr-only" for="price-max">最高价</label>
        <input
          id="price-max"
          v-model="customMax"
          class="input price-input"
          type="number"
          min="0"
          inputmode="numeric"
          placeholder="¥"
        />
        <button type="submit" class="btn btn-sm">确定</button>
      </form>
    </section>

    <section v-for="group in specs" :key="group.id ?? group.name" class="group">
      <h3 class="group-title">
        {{ group.name }}
        <span v-if="selectedInGroup(group.name)" class="group-hint">已选</span>
      </h3>
      <ul class="options">
        <li v-for="value in group.values" :key="value.name">
          <button
            type="button"
            class="option"
            :class="{ selected: isSpecSelected(group.name, value.name) }"
            :aria-pressed="isSpecSelected(group.name, value.name)"
            @click="toggle(group.name, value.name)"
          >
            <span class="marker" aria-hidden="true"></span>
            <span class="option-name">{{ value.name }}</span>
            <span class="option-count num">{{ value.count }}</span>
          </button>
        </li>
      </ul>
    </section>
  </aside>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { activeFilterCount, toggleBrand, toggleSpec, specGroupSelected } from '../composables/useFilterQuery'

/**
 * 筛选栏：品牌、价格、规格。
 * 只负责把点击变成新的 filter 对象，URL 同步由页面统一处理。
 */
const props = defineProps({
  facets: { type: Object, default: () => ({ brands: [], specs: [], total: 0 }) },
  filter: { type: Object, required: true }
})

const emit = defineEmits(['change'])

const brands = computed(() => props.facets.brands || [])
const specs = computed(() => props.facets.specs || [])
const activeCount = computed(() => activeFilterCount(props.filter))

const pricePresets = [
  { label: '¥100 以下', value: '-100' },
  { label: '¥100 - 300', value: '100-300' },
  { label: '¥300 - 500', value: '300-500' },
  { label: '¥500 - 1000', value: '500-1000' },
  { label: '¥1000 - 3000', value: '1000-3000' },
  { label: '¥3000 以上', value: '3000-' }
]

const customMin = ref('')
const customMax = ref('')

// 外部清空或切换频道时，把自定义价格输入框也清掉
watch(
  () => props.filter.price,
  (price) => {
    if (!price || !pricePresets.some((preset) => preset.value === price)) {
      const [min, max] = price ? price.split('-') : ['', '']
      customMin.value = min || ''
      customMax.value = max || ''
    } else {
      customMin.value = ''
      customMax.value = ''
    }
  },
  { immediate: true }
)

function applyCustomPrice() {
  const min = customMin.value.trim()
  const max = customMax.value.trim()
  if (!min && !max) {
    emit('change', { ...props.filter, price: '', page: 0 })
    return
  }
  emit('change', { ...props.filter, price: `${min}-${max}`, page: 0 })
}

function isSpecSelected(groupName, valueName) {
  return props.filter.spec.includes(`${groupName}:${valueName}`)
}

function selectedInGroup(groupName) {
  return specGroupSelected(props.filter, groupName)
}

function toggle(groupName, valueName) {
  emit('change', toggleSpec(props.filter, `${groupName}:${valueName}`))
}
</script>

<style scoped>
.filters {
  width: var(--filter-width);
  flex: 0 0 var(--filter-width);
  padding-right: var(--space-6);
  border-right: var(--rule);
}

.filters-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-bottom: var(--space-3);
  border-bottom: 2px solid var(--color-ink);
}

.filters-title {
  font-size: var(--text-lg);
}

.group {
  padding: var(--space-5) 0;
  border-bottom: var(--rule);
}

.group-title {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-ink-60);
}

.group-hint {
  font-size: var(--text-xs);
  color: var(--color-alert);
}

.options {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.option {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  width: 100%;
  padding: 5px 0;
  border: 0;
  background: none;
  color: var(--color-ink-60);
  font-size: var(--text-sm);
  text-align: left;
  cursor: pointer;
  transition: color var(--duration-fast) var(--ease-standard);
}

.option:hover {
  color: var(--color-ink);
}

.marker {
  width: 10px;
  height: 10px;
  border: var(--rule-strong);
  flex: 0 0 auto;
}

.option.selected {
  color: var(--color-ink);
  font-weight: var(--weight-medium);
}

.option.selected .marker {
  background: var(--color-ink);
  border-color: var(--color-ink);
}

.option-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.option-count {
  font-size: var(--text-xs);
  color: var(--color-ink-30);
}

.price-custom {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-3);
}

.price-input {
  min-height: 32px;
  width: 68px;
  padding: 0 var(--space-2);
  font-family: var(--font-num);
}

.price-sep {
  color: var(--color-ink-30);
}

@media (max-width: 900px) {
  .filters {
    width: 100%;
    flex: 1 1 auto;
    padding-right: 0;
    border-right: 0;
    border-bottom: var(--rule);
    padding-bottom: var(--space-4);
  }

  .options {
    flex-flow: row wrap;
    gap: var(--space-2) var(--space-4);
  }
}
</style>
