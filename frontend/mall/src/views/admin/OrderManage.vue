<template>
  <div class="admin-page">
    <PageHeader title="订单管理" description="查看全平台订单，按状态机推进后续状态。">
      <template #actions>
        <div class="admin-chips" role="group" aria-label="按状态筛选订单">
          <button
            v-for="option in STATUS_FILTERS"
            :key="option.value"
            type="button"
            class="admin-chip"
            :class="{ 'is-active': statusFilter === option.value }"
            :aria-pressed="statusFilter === option.value"
            @click="selectStatus(option.value)"
          >{{ option.label }}</button>
        </div>
      </template>
    </PageHeader>

    <div class="admin-panel admin-panel--flush">
      <el-table :data="orders" v-loading="loading" stripe>
        <el-table-column prop="id" label="订单号" width="90" />
        <el-table-column prop="userId" label="用户 ID" width="90" />
        <el-table-column label="金额" width="120">
          <template #default="scope">
            <span class="admin-amount">¥{{ Number(scope.row.totalAmount).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="170">
          <template #default="scope">{{ formatTime(scope.row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="包含商品" min-width="240">
          <template #default="scope">
            <div v-for="item in scope.row.items" :key="item.id" class="item-line">
              {{ item.productName || '商品#' + item.productId }} × {{ item.quantity }}
              <span class="admin-muted">（¥{{ Number(item.price).toFixed(2) }}）</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态操作" width="200">
          <template #default="scope">
            <el-select
              v-if="nextStatuses(scope.row.status).length"
              :model-value="null"
              placeholder="变更状态"
              size="small"
              :loading="actingId === scope.row.id"
              @change="(value) => handleStatusChange(scope.row.id, value)"
            >
              <el-option
                v-for="status in nextStatuses(scope.row.status)"
                :key="status.value"
                :label="status.label"
                :value="status.value"
              />
            </el-select>
            <span v-else class="admin-muted">{{ statusLabel(scope.row.status) }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <PagerBar
      :page="page"
      :size="size"
      :total="total"
      :page-sizes="[10, 20, 50, 100]"
      @update:page="handlePageChange"
      @update:size="handleSizeChange"
    />
  </div>
</template>

<script setup>
/**
 * 后台订单管理页。
 * 状态筛选与分页都走服务端；状态操作只列出状态机允许的下一步。
 */
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as adminApi from '../../api/admin'
import { nextStatuses, statusLabel } from '../../constants/order'
import { formatDateTime } from '../../utils/format'
import PagerBar from '../../components/PagerBar.vue'
import PageHeader from '../../components/PageHeader.vue'

const STATUS_FILTERS = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'SHIPPED', label: '已发货' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' }
]

const orders = ref([])
const loading = ref(false)
const actingId = ref(null)
const statusFilter = ref('')
const page = ref(0)
const size = ref(20)
const total = ref(0)

const formatTime = formatDateTime

const loadOrders = async () => {
  loading.value = true
  try {
    const result = await adminApi.listOrders({
      status: statusFilter.value || undefined,
      page: page.value,
      size: size.value
    })
    orders.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}

onMounted(loadOrders)

const selectStatus = (value) => {
  if (statusFilter.value === value) return
  statusFilter.value = value
  page.value = 0
  loadOrders()
}

const handlePageChange = (nextPage) => {
  page.value = nextPage
  loadOrders()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  loadOrders()
}

const handleStatusChange = async (id, status) => {
  if (actingId.value) return
  actingId.value = id
  try {
    await adminApi.updateOrderStatus(id, status)
    ElMessage.success('状态已更新为' + statusLabel(status))
    await loadOrders()
  } catch (e) {
    /* 拦截器已提示（非法迁移会返回 409 与原因） */
  } finally {
    actingId.value = null
  }
}
</script>

<style scoped>
.item-line {
  font-size: 13px;
  line-height: 1.6;
  color: var(--color-text-secondary);
}
</style>
