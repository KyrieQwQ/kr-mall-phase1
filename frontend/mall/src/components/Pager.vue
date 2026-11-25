<template>
  <nav v-if="totalPages > 1" class="pager" aria-label="分页">
    <button type="button" class="pager-btn" :disabled="page <= 0" @click="go(page - 1)">
      上一页
    </button>

    <button
      v-for="item in pages"
      :key="item.key"
      type="button"
      class="pager-btn pager-num"
      :class="{ active: item.page === page }"
      :disabled="item.page === null"
      :aria-current="item.page === page ? 'page' : undefined"
      @click="item.page !== null && go(item.page)"
    >
      {{ item.label }}
    </button>

    <button
      type="button"
      class="pager-btn"
      :disabled="page >= totalPages - 1"
      @click="go(page + 1)"
    >
      下一页
    </button>

    <span class="pager-total">共 {{ totalElements }} 件</span>
  </nav>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 买家端分页条：方角线框，当前页墨底。
 * 页码对外统一 0 基，与后端 PageResult.page 一致，避免来回换算出错。
 *
 * 后台页面仍用 Element Plus 的 PagerBar（带每页条数选择），两者分开互不影响。
 */
const props = defineProps({
  page: { type: Number, default: 0 },
  totalPages: { type: Number, default: 0 },
  totalElements: { type: Number, default: 0 }
})

const emit = defineEmits(['change'])

const pages = computed(() => {
  const total = props.totalPages
  const current = props.page
  if (total <= 7) {
    return Array.from({ length: total }, (_, i) => ({ key: `p${i}`, page: i, label: String(i + 1) }))
  }
  const result = []
  const add = (index) => result.push({ key: `p${index}`, page: index, label: String(index + 1) })
  const gap = (key) => result.push({ key, page: null, label: '…' })

  add(0)
  if (current > 2) gap('gap-start')
  for (let i = Math.max(1, current - 1); i <= Math.min(total - 2, current + 1); i += 1) {
    add(i)
  }
  if (current < total - 3) gap('gap-end')
  add(total - 1)
  return result
})

function go(next) {
  if (next < 0 || next >= props.totalPages || next === props.page) {
    return
  }
  emit('change', next)
}
</script>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-6);
  flex-wrap: wrap;
}

.pager-btn {
  min-width: 36px;
  height: 36px;
  padding: 0 var(--space-3);
  border: var(--rule);
  background: var(--color-paper);
  color: var(--color-ink);
  font-size: var(--text-sm);
  cursor: pointer;
  transition: background var(--duration-fast) var(--ease-standard);
}

.pager-btn:hover:not(:disabled):not(.active) {
  background: var(--color-bone);
}

.pager-btn:disabled {
  color: var(--color-ink-30);
  cursor: not-allowed;
}

.pager-num {
  min-width: 36px;
  padding: 0 var(--space-2);
  font-family: var(--font-num);
  font-variant-numeric: tabular-nums;
}

.pager-num.active {
  background: var(--color-ink);
  border-color: var(--color-ink);
  color: var(--color-on-ink);
}

.pager-total {
  margin-left: auto;
  font-size: var(--text-xs);
  color: var(--color-ink-30);
}
</style>
