<template>
  <div class="admin-page">
    <PageHeader title="品牌管理" description="品牌用于买家端品牌馆与筛选面板，停用的品牌不出现在买家端">
      <template #actions>
        <el-button type="primary" @click="openCreate">新增品牌</el-button>
      </template>
    </PageHeader>

    <section class="admin-panel">
      <el-table :data="brands" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="品牌名" min-width="160" />
        <el-table-column prop="description" label="简介" min-width="240" show-overflow-tooltip />
        <el-table-column prop="sort" label="排序" width="90" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ row.status === 'ACTIVE' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑品牌' : '新增品牌'" width="460px">
      <el-form label-width="72px">
        <el-form-item label="品牌名">
          <el-input v-model="form.name" maxlength="50" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" rows="2" maxlength="500" />
        </el-form-item>
        <el-form-item label="Logo">
          <el-input v-model="form.logo" placeholder="图片 URL，可留空" maxlength="500" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="INACTIVE">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../../components/PageHeader.vue'
import { listAdminBrands, createBrand, updateBrand, deleteBrand } from '../../api/admin'

const brands = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)

const form = reactive({
  name: '',
  description: '',
  logo: '',
  sort: 0,
  status: 'ACTIVE'
})

async function load() {
  loading.value = true
  try {
    brands.value = (await listAdminBrands()) || []
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.name = ''
  form.description = ''
  form.logo = ''
  form.sort = 0
  form.status = 'ACTIVE'
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  form.name = row.name || ''
  form.description = row.description || ''
  form.logo = row.logo || ''
  form.sort = row.sort ?? 0
  form.status = row.status || 'ACTIVE'
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('品牌名不能为空')
    return
  }
  saving.value = true
  try {
    const payload = { ...form, name: form.name.trim() }
    if (editingId.value) {
      await updateBrand(editingId.value, payload)
    } else {
      await createBrand(payload)
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`删除品牌「${row.name}」？`, '删除品牌', {
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  await deleteBrand(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>
