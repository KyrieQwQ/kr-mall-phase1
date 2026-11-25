<template>
  <div class="admin-page">
    <PageHeader title="用户管理" description="查看平台账号；管理员账号不可被封禁。" />

    <div class="admin-panel admin-panel--flush">
      <el-table :data="users" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="username" label="账号" width="160" />
        <el-table-column prop="nickname" label="昵称" width="160" />
        <el-table-column label="角色" width="120">
          <template #default="scope">
            <el-tag :type="roleType(scope.row.role)" size="small">
              {{ roleLabel(scope.row.role) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="scope">
            <el-tag :type="scope.row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ scope.row.status === 'ACTIVE' ? '正常' : '已封禁' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="scope">
            <el-button
              v-if="scope.row.role !== 'ADMIN'"
              size="small"
              :type="scope.row.status === 'ACTIVE' ? 'danger' : 'success'"
              plain
              @click="toggleStatus(scope.row)"
            >
              {{ scope.row.status === 'ACTIVE' ? '封禁账号' : '解封账号' }}
            </el-button>
            <span v-else class="admin-muted">不可操作</span>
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
 * 用户管理：服务端分页 + 封禁/解封。
 * ADMIN 账号不可被封禁（前端隐藏按钮，后端也会拒绝）。
 */
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as adminApi from '../../api/admin'
import PagerBar from '../../components/PagerBar.vue'
import PageHeader from '../../components/PageHeader.vue'

const users = ref([])
const loading = ref(false)
const page = ref(0)
const size = ref(20)
const total = ref(0)

const roleLabel = (role) => {
  if (role === 'ADMIN') return '平台管理员'
  if (role === 'MERCHANT') return '商家'
  return '买家'
}

const roleType = (role) => {
  if (role === 'ADMIN') return 'danger'
  if (role === 'MERCHANT') return 'warning'
  return 'success'
}

const load = async () => {
  loading.value = true
  try {
    const result = await adminApi.listUsers({ page: page.value, size: size.value })
    users.value = result?.content || []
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

const toggleStatus = async (row) => {
  const newStatus = row.status === 'ACTIVE' ? 'BANNED' : 'ACTIVE'
  try {
    await adminApi.updateUserStatus(row.id, newStatus)
    ElMessage.success('状态已更新')
    load()
  } catch (e) { /* 拦截器已提示 */ }
}
</script>
