<template>
  <div class="admin-page">
    <PageHeader
      title="退款审核"
      description="全平台退款与退货申请；同意退货后等待买家寄回，确认收货后退款。"
    >
      <template #actions>
        <div class="admin-chips" role="group" aria-label="按售后状态筛选">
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
      <el-table :data="refunds" v-loading="loading" stripe>
        <el-table-column prop="id" label="售后 ID" width="90" />
        <el-table-column prop="orderId" label="订单号" width="100" />
        <el-table-column prop="shopId" label="店铺 ID" width="90" />
        <el-table-column label="类型" width="110">
          <template #default="scope">{{ typeText(scope.row.type) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="110">
          <template #default="scope">
            <span class="admin-amount">¥{{ money(scope.row.orderAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="申请原因" min-width="160" />
        <el-table-column label="申请时间" width="170">
          <template #default="scope">{{ formatTime(scope.row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="scope">
            <el-tag :type="statusType(scope.row.status)" size="small">
              {{ statusText(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="scope">
            <div v-if="scope.row.status === 'PENDING'" class="refund-actions">
              <el-button size="small" type="success" plain @click="approve(scope.row)">同意</el-button>
              <el-button size="small" type="danger" plain @click="reject(scope.row)">拒绝</el-button>
            </div>
            <el-button
              v-else-if="scope.row.status === 'SHIPPED'"
              size="small"
              type="primary"
              plain
              @click="receive(scope.row)"
            >确认收货</el-button>
            <span v-else class="admin-muted">
              {{ scope.row.status === 'APPROVED' ? '等待买家寄回' : (scope.row.handleNote || '—') }}
            </span>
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
 * 平台售后审核：可以处理所有店铺的退款与退货申请。
 */
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as adminApi from '../../api/admin'
import { formatDateTime, money } from '../../utils/format'
import PagerBar from '../../components/PagerBar.vue'
import PageHeader from '../../components/PageHeader.vue'

const STATUS_FILTERS = [
  { value: 'PENDING', label: '待处理' },
  { value: 'APPROVED', label: '待寄回' },
  { value: 'SHIPPED', label: '待收货' },
  { value: 'REFUNDED', label: '已完成' },
  { value: 'REJECTED', label: '已拒绝' },
  { value: '', label: '全部' }
]

const refunds = ref([])
const loading = ref(false)
const statusFilter = ref('PENDING')
const page = ref(0)
const size = ref(20)
const total = ref(0)

const formatTime = formatDateTime

const typeText = (type) => (type === 'RETURN' ? '退货退款' : '仅退款')

const statusText = (status) => {
  if (status === 'PENDING') return '待处理'
  if (status === 'APPROVED') return '待寄回'
  if (status === 'SHIPPED') return '待收货'
  if (status === 'REFUNDED') return '已完成'
  if (status === 'REJECTED') return '已拒绝'
  return status
}

const statusType = (status) => {
  if (status === 'PENDING') return 'warning'
  if (status === 'APPROVED' || status === 'SHIPPED') return 'primary'
  if (status === 'REFUNDED') return 'success'
  return 'info'
}

const load = async () => {
  loading.value = true
  try {
    const result = await adminApi.listRefunds({
      status: statusFilter.value || undefined,
      page: page.value,
      size: size.value
    })
    refunds.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}

onMounted(load)

const selectStatus = (value) => {
  if (statusFilter.value === value) return
  statusFilter.value = value
  page.value = 0
  load()
}

const handlePageChange = (nextPage) => {
  page.value = nextPage
  load()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  load()
}

const approve = async (row) => {
  const isReturn = row.type === 'RETURN'
  try {
    await ElMessageBox.confirm(
      isReturn
        ? `同意订单 #${row.orderId} 的退货？买家寄回并填写单号后，需要再次确认收货。`
        : `同意订单 #${row.orderId} 的退款？库存与优惠券会自动退回。`,
      isReturn ? '同意退货' : '同意退款',
      { type: 'warning', confirmButtonText: '同意', cancelButtonText: '再想想' }
    )
  } catch (e) {
    return
  }
  try {
    await adminApi.approveRefund(row.id, isReturn ? '平台同意退货' : '平台同意退款')
    ElMessage.success(isReturn ? '已同意退货，等待买家寄回' : '退款已完成')
    load()
  } catch (e) {
    /* 拦截器已提示 */
  }
}

const reject = async (row) => {
  let note = ''
  try {
    const result = await ElMessageBox.prompt(
      '拒绝售后需要填写说明（可留空），订单会恢复申请前的状态。',
      '拒绝售后',
      { type: 'warning', inputPlaceholder: '拒绝原因', confirmButtonText: '确认拒绝', cancelButtonText: '取消' }
    )
    note = result.value || ''
  } catch (e) {
    return
  }
  try {
    await adminApi.rejectRefund(row.id, note)
    ElMessage.success('已拒绝售后申请')
    load()
  } catch (e) {
    /* 拦截器已提示 */
  }
}

const receive = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确认已收到订单 #${row.orderId} 的退货？确认后将完成退款并回补库存。`,
      '确认收货',
      { type: 'warning', confirmButtonText: '确认收货', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await adminApi.receiveRefund(row.id, '平台确认收到退货')
    ElMessage.success('退款已完成')
    load()
  } catch (e) {
    /* 拦截器已提示 */
  }
}
</script>

<style scoped>
.refund-actions {
  display: flex;
  gap: var(--space-2);
}
</style>
