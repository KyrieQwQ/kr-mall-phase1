<template>
  <div class="admin-page">
    <PageHeader title="分类管理" description="平台公共分类只读；可以新建和删除本店私有分类。">
      <template #actions>
        <el-button type="primary" @click="openDialog()">
          <el-icon style="margin-right: 4px"><Plus /></el-icon>新增分类
        </el-button>
      </template>
    </PageHeader>

    <div class="admin-panel admin-panel--flush">
      <el-table :data="categories" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="图标" width="80">
          <template #default="scope">{{ scope.row.icon || '📁' }}</template>
        </el-table-column>
        <el-table-column prop="name" label="分类名称" min-width="200" />
        <el-table-column label="归属" width="140">
          <template #default="scope">
            <el-tag v-if="!scope.row.shopId" type="info" size="small">平台公共</el-tag>
            <el-tag v-else type="warning" size="small">我的店铺</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="scope">
            <el-button
              v-if="scope.row.shopId"
              size="small"
              type="danger"
              plain
              @click="handleDelete(scope.row.id)"
            >删除</el-button>
            <span v-else class="admin-muted">公共分类不可删</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog title="新增分类" v-model="dialogVisible" width="440px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="分类名称">
          <el-input v-model="form.name" placeholder="如：限定周边" maxlength="50" />
        </el-form-item>
        <el-form-item label="图标（Emoji）">
          <el-input v-model="form.icon" placeholder="例如：🐉" maxlength="50" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 商家分类管理：查看平台公共分类 + 自己店铺的私有分类。
 * 只能新建和删除自己店铺的分类，公共分类只读。
 */
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as merchantApi from '../../api/merchant'
import PageHeader from '../../components/PageHeader.vue'

const categories = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const form = ref({})

const loadCategories = async () => {
  loading.value = true
  try {
    categories.value = (await merchantApi.listCategories()) || []
  } catch (e) { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

onMounted(loadCategories)

const openDialog = () => {
  form.value = { name: '', icon: '' }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  if (!form.value.name) {
    ElMessage.warning('请输入分类名称')
    return
  }
  try {
    await merchantApi.createCategory({ name: form.value.name, icon: form.value.icon })
    ElMessage.success('添加成功')
    dialogVisible.value = false
    loadCategories()
  } catch (e) { /* 拦截器已提示 */ }
}

const handleDelete = async (id) => {
  try {
    await ElMessageBox.confirm('确定删除该分类吗？', '删除分类', { type: 'warning' })
    await merchantApi.deleteCategory(id)
    ElMessage.success('删除成功')
    loadCategories()
  } catch (e) {
    /* 用户取消或接口失败（拦截器已提示） */
  }
}
</script>
