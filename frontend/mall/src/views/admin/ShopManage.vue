<template>
  <div class="admin-page">
    <PageHeader
      title="商家管理"
      description="新入驻商家处于待审核；通过后才能使用商家后台，关停后不再对外营业。"
    />

    <div class="admin-panel admin-panel--flush">
      <el-table :data="shops" v-loading="loading" stripe>
        <el-table-column prop="id" label="店铺 ID" width="100" />
        <el-table-column prop="name" label="店铺名称" width="200" />
        <el-table-column prop="description" label="店铺公告" min-width="220" />
        <el-table-column label="状态" width="110">
          <template #default="scope">
            <el-tag :type="statusType(scope.row.status)" size="small">
              {{ statusText(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240">
          <template #default="scope">
            <div class="shop-actions">
              <el-button
                v-if="scope.row.status === 'PENDING' || scope.row.status === 'REJECTED'"
                size="small"
                type="success"
                plain
                @click="updateStatus(scope.row, 'ACTIVE')"
              >通过审核</el-button>
              <el-button
                v-if="scope.row.status === 'PENDING'"
                size="small"
                type="danger"
                plain
                @click="updateStatus(scope.row, 'REJECTED')"
              >拒绝</el-button>
              <el-button
                v-if="scope.row.status === 'ACTIVE'"
                size="small"
                type="danger"
                plain
                @click="updateStatus(scope.row, 'CLOSED')"
              >关停店铺</el-button>
              <el-button
                v-if="scope.row.status === 'CLOSED'"
                size="small"
                type="success"
                plain
                @click="updateStatus(scope.row, 'ACTIVE')"
              >恢复营业</el-button>
            </div>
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
 * 商家管理：服务端分页 + 入驻审核 / 关停 / 恢复。
 */
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as adminApi from '../../api/admin'
import PagerBar from '../../components/PagerBar.vue'
import PageHeader from '../../components/PageHeader.vue'

const shops = ref([])
const loading = ref(false)
const page = ref(0)
const size = ref(20)
const total = ref(0)

const statusText = (status) => {
  if (status === 'PENDING') return '待审核'
  if (status === 'REJECTED') return '已拒绝'
  if (status === 'CLOSED') return '已关停'
  if (status === 'ACTIVE') return '营业中'
  return status || '未知'
}

const statusType = (status) => {
  if (status === 'PENDING') return 'warning'
  if (status === 'REJECTED') return 'danger'
  if (status === 'CLOSED') return 'info'
  return 'success'
}

const load = async () => {
  loading.value = true
  try {
    const result = await adminApi.listShops({ page: page.value, size: size.value })
    shops.value = result?.content || []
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

const updateStatus = async (row, status) => {
  if (status === 'CLOSED' || status === 'REJECTED') {
    const action = status === 'CLOSED' ? '关停' : '拒绝'
    try {
      await ElMessageBox.confirm(
        `确定${action}店铺「${row.name}」吗？`,
        `${action}店铺`,
        { type: 'warning' }
      )
    } catch (e) {
      return
    }
  }
  try {
    await adminApi.updateShopStatus(row.id, status)
    ElMessage.success('状态已更新')
    load()
  } catch (e) { /* 拦截器已提示 */ }
}
</script>

<style scoped>
.shop-actions {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
}
</style>
