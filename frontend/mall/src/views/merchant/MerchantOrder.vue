<template>
  <div class="admin-page">
    <PageHeader title="订单发货" description="已支付订单可以发货；发货后由管理员确认完成。" />

    <div class="admin-panel admin-panel--flush">
      <el-table :data="orders" v-loading="loading" stripe>
        <el-table-column prop="id" label="订单号" width="100" />
        <el-table-column prop="receiverName" label="收货人" width="120" />
        <el-table-column prop="receiverPhone" label="电话" width="140" />
        <el-table-column label="金额" width="120">
          <template #default="scope">
            <span class="admin-amount">¥{{ Number(scope.row.totalAmount).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="scope">
            <el-tag :type="statusType(scope.row.status)" size="small">
              {{ statusText(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="scope">
            <el-button
              v-if="scope.row.status === 'PAID'"
              type="primary"
              size="small"
              @click="ship(scope.row.id)"
            >去发货</el-button>
            <span v-else class="admin-muted">—</span>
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
 * 商家订单管理：服务端分页 + 发货。
 * 状态流转：PAID 待发货 -> SHIPPED 已发货。
 */
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as merchantApi from '../../api/merchant'
import { statusLabel, statusType } from '../../constants/order'
import PagerBar from '../../components/PagerBar.vue'
import PageHeader from '../../components/PageHeader.vue'

const orders = ref([])
const loading = ref(false)
const page = ref(0)
const size = ref(20)
const total = ref(0)

const statusText = statusLabel

const load = async () => {
  loading.value = true
  try {
    const result = await merchantApi.listOrders({ page: page.value, size: size.value })
    orders.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (e) { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

onMounted(load)

const handlePageChange = (nextPage) => {
  page.value = nextPage
  load()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  load()
}

const ship = async (id) => {
  try {
    await merchantApi.shipOrder(id)
    ElMessage.success('发货成功')
    load()
  } catch (e) { /* 拦截器已提示 */ }
}
</script>
