<template>
  <div class="sku">
    <div v-for="group in specs" :key="group.id" class="sku-group">
      <p class="sku-label">
        {{ group.name }}
        <span class="sku-chosen">{{ chosenLabel(group) }}</span>
      </p>
      <div class="sku-values" role="group" :aria-label="group.name">
        <button
          v-for="value in group.values"
          :key="value.id"
          type="button"
          class="sku-value"
          :class="{
            selected: selection[group.id] === value.id,
            disabled: !selectable(group.id, value.id)
          }"
          :aria-pressed="selection[group.id] === value.id"
          :disabled="!selectable(group.id, value.id)"
          @click="choose(group.id, value.id)"
        >
          {{ value.value }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { buildMatrix, isValueSelectable } from '../composables/useSkuMatrix'

/**
 * 内联规格选择器（不做弹层）：规格组逐行展开，值按钮三态——选中 / 可选 / 不可选。
 * 不可选 = 当前其它组的选择下，这个值没有任何有货组合。
 */
const props = defineProps({
  specs: { type: Array, default: () => [] },
  skus: { type: Array, default: () => [] },
  selection: { type: Object, default: () => ({}) },
  /** 整件商品都没货：允许把规格选完整看价格，只是不能加购 */
  allSoldOut: { type: Boolean, default: false }
})

const emit = defineEmits(['update:selection'])

const matrix = computed(() => buildMatrix(props.specs, props.skus))

function selectable(groupId, valueId) {
  return isValueSelectable(matrix.value, props.specs, props.selection, groupId, valueId, {
    ignoreStock: props.allSoldOut
  })
}

function chosenLabel(group) {
  const chosen = group.values.find((value) => value.id === props.selection[group.id])
  return chosen ? chosen.value : `请选择${group.name}`
}

function choose(groupId, valueId) {
  if (!selectable(groupId, valueId)) {
    return
  }
  emit('update:selection', { ...props.selection, [groupId]: valueId })
}
</script>

<style scoped>
.sku {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
}

.sku-label {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  margin-bottom: var(--space-2);
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.sku-chosen {
  color: var(--color-ink);
  font-weight: var(--weight-medium);
}

.sku-values {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.sku-value {
  min-width: 64px;
  padding: 7px var(--space-3);
  border: var(--rule-strong);
  background: var(--color-paper);
  color: var(--color-ink);
  font-size: var(--text-sm);
  cursor: pointer;
  transition: background var(--duration-fast) var(--ease-standard),
    border-color var(--duration-fast) var(--ease-standard),
    color var(--duration-fast) var(--ease-standard);
}

.sku-value:hover:not(.disabled):not(.selected) {
  background: var(--color-bone);
}

.sku-value.selected {
  background: var(--color-ink);
  border-color: var(--color-ink);
  color: var(--color-on-ink);
  font-weight: var(--weight-medium);
}

.sku-value.disabled {
  color: var(--color-ink-30);
  border-color: var(--color-rule);
  border-style: dashed;
  cursor: not-allowed;
  background: var(--color-paper);
}
</style>
