<template>
  <div class="admin-page">
    <PageHeader title="分类管理" description="平台公共分类；删除后关联商品会变为未分类。">
      <template #actions>
        <el-button type="primary" @click="openDialog()">
          <el-icon style="margin-right: 4px"><Plus /></el-icon>新增分类
        </el-button>
      </template>
    </PageHeader>

    <div class="admin-panel admin-panel--flush">
      <el-table :data="categories" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="90" />
        <el-table-column label="图标" width="90">
          <template #default="scope">
            <span class="cat-icon">{{ scope.row.icon || '📁' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="分类名称" min-width="200" />
        <el-table-column label="绑定商品数" width="130">
          <template #default="scope">
            <span class="admin-amount">{{ scope.row.productCount || 0 }} 件</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="scope">
            <el-button size="small" type="primary" plain @click="openDialog(scope.row)">编辑</el-button>
            <el-button size="small" type="danger" plain @click="handleDelete(scope.row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog
      :title="form.id ? '编辑分类' : '新增分类'"
      v-model="dialogVisible"
      width="440px"
      @closed="resetForm"
    >
      <el-form :model="form" label-width="90px">
        <el-form-item label="分类名称" required>
          <el-input v-model="form.name" placeholder="如：毛绒玩具" maxlength="50" />
        </el-form-item>
        <el-form-item label="图标（Emoji）">
          <el-input v-model="form.icon" placeholder="例如：🧸" maxlength="50" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 后台分类管理页。
 * 商品数量由后端 group by 聚合后随分类列表返回（productCount）。
 */
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as adminApi from '../../api/admin'
import PageHeader from '../../components/PageHeader.vue'

const categories = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const form = ref({})

const loadData = async () => {
  loading.value = true
  try {
    categories.value = (await adminApi.listCategories()) || []
  } catch (e) { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

onMounted(loadData)

const openDialog = (row) => {
  form.value = row ? { ...row } : { name: '', icon: '' }
  dialogVisible.value = true
}

const resetForm = () => { form.value = {} }

const handleSubmit = async () => {
  if (!form.value.name) {
    ElMessage.warning('请输入分类名称')
    return
  }
  saving.value = true
  try {
    const payload = { name: form.value.name, icon: form.value.icon }
    if (form.value.id) {
      await adminApi.updateCategory(form.value.id, payload)
    } else {
      await adminApi.createCategory(payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) { /* 拦截器已提示 */ } finally {
    saving.value = false
  }
}

const handleDelete = async (id) => {
  try {
    await ElMessageBox.confirm(
      '确定删除该分类吗？关联的商品将变为未分类状态。',
      '删除分类',
      { type: 'warning' }
    )
    await adminApi.deleteCategory(id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
    /* 用户取消或接口失败（拦截器已提示） */
  }
}
</script>

<style scoped>
.cat-icon {
  font-size: 20px;
}
</style>
