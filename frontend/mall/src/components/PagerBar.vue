<template>
  <div v-if="total > 0" class="pager-bar">
    <el-pagination
      :current-page="page + 1"
      :page-size="size"
      :page-sizes="pageSizes"
      :total="total"
      :layout="layout"
      background
      @current-change="handlePageChange"
      @size-change="handleSizeChange"
    />
  </div>
</template>

<script setup>
/**
 * 统一分页条。
 * 后端页码从 0 开始，Element Plus 从 1 开始，这里做一次转换，
 * 页面只关心 0 基页码，避免每个列表各写一套 +1/-1。
 */
defineProps({
  page: { type: Number, default: 0 },
  size: { type: Number, default: 20 },
  total: { type: Number, default: 0 },
  pageSizes: { type: Array, default: () => [10, 20, 50, 100] },
  layout: { type: String, default: 'total, sizes, prev, pager, next' }
})

const emit = defineEmits(['update:page', 'update:size'])

const handlePageChange = (currentPage) => {
  emit('update:page', Math.max(0, currentPage - 1))
}

const handleSizeChange = (newSize) => {
  // 只通知每页条数；页码归零由父组件在重新查询时统一处理，避免触发两次请求
  emit('update:size', newSize)
}
</script>

<style scoped>
.pager-bar {
  display: flex;
  justify-content: center;
  margin-top: var(--space-5);
  padding: var(--space-2) 0;
}

.pager-bar :deep(.el-pagination) {
  --el-pagination-bg-color: var(--color-surface);
  --el-pagination-text-color: var(--color-text-secondary);
  --el-pagination-button-disabled-bg-color: transparent;
}

.pager-bar :deep(.el-pagination .el-pager li) {
  border-radius: var(--radius-sm);
}

.pager-bar :deep(.el-pagination .el-pager li.is-active) {
  background: var(--color-primary);
  color: var(--color-on-primary);
}
</style>
