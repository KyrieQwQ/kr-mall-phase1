<template>
  <div class="admin-page">
    <PageHeader title="商品管理" description="维护平台商品的价格、库存与上架状态。">
      <template #actions>
        <el-button type="primary" @click="openDialog()">
          <el-icon style="margin-right: 4px"><Plus /></el-icon>新增商品
        </el-button>
      </template>
    </PageHeader>

    <div class="admin-panel admin-panel--flush">
      <el-table :data="products" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="封面" width="86">
          <template #default="scope">
            <img :src="scope.row.imageUrl" class="admin-thumb" :alt="scope.row.name" @error="onImgError" />
          </template>
        </el-table-column>
        <el-table-column prop="name" label="商品名称" min-width="180" />
        <el-table-column label="所属商家" width="150">
          <template #default="scope">
            <el-tag :type="scope.row.shopName === '平台自营' ? 'primary' : 'info'" size="small">
              {{ scope.row.shopName || '平台自营' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="所属分类" width="130">
          <template #default="scope">
            <span class="admin-muted">{{ categoryName(scope.row.categoryId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="价格" width="110">
          <template #default="scope">
            <span class="admin-amount">¥{{ Number(scope.row.price).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="stock" label="库存" width="90" />
        <el-table-column label="状态" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.active ? 'success' : 'info'" size="small">
              {{ scope.row.active ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="scope">
            <el-button size="small" type="primary" plain @click="openDialog(scope.row)">编辑</el-button>
            <el-button size="small" type="danger" plain @click="handleDelete(scope.row.id)">删除</el-button>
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

    <el-dialog
      :title="form.id ? '编辑商品' : '新增商品'"
      v-model="dialogVisible"
      width="560px"
      @closed="resetForm"
    >
      <el-form :model="form" label-width="90px">
        <el-form-item v-if="form.id" label="所属商家">
          <span class="admin-muted">{{ form.shopName || '平台自营' }}</span>
        </el-form-item>
        <el-form-item label="商品名称" required>
          <el-input v-model="form.name" placeholder="如：毛绒玩偶" maxlength="100" />
        </el-form-item>
        <el-form-item label="所属分类">
          <el-select v-model="form.categoryId" placeholder="选择分类" style="width: 100%">
            <el-option
              v-for="cat in categories"
              :key="cat.id"
              :label="(cat.icon || '') + ' ' + cat.name"
              :value="cat.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="商品描述">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="价格">
          <el-input-number v-model="form.price" :precision="2" :min="0.01" :step="1" />
        </el-form-item>
        <el-form-item label="库存">
          <el-input-number v-model="form.stock" :min="0" />
        </el-form-item>
        <el-form-item label="图片 URL">
          <el-input v-model="form.imageUrl" placeholder="/images/product-placeholder.svg 或外网图片地址" maxlength="500" />
        </el-form-item>
        <el-form-item label="是否上架">
          <el-switch v-model="form.active" active-text="上架" inactive-text="下架" />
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
 * 后台商品管理页。
 * 列表为服务端分页；新增/修改只提交白名单字段，
 * 不把展示字段（shopName、version 等）原样回传。
 */
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as adminApi from '../../api/admin'
import { onImageError } from '../../utils/format'
import PagerBar from '../../components/PagerBar.vue'
import PageHeader from '../../components/PageHeader.vue'

const products = ref([])
const categories = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const form = ref({})
const page = ref(0)
const size = ref(20)
const total = ref(0)

const onImgError = onImageError

const loadProducts = async () => {
  loading.value = true
  try {
    const result = await adminApi.listProducts({ page: page.value, size: size.value })
    products.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (e) { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const loadCategories = async () => {
  try {
    categories.value = (await adminApi.listCategories()) || []
  } catch (e) { /* 拦截器已提示 */ }
}

onMounted(() => Promise.all([loadProducts(), loadCategories()]))

const handlePageChange = (nextPage) => {
  page.value = nextPage
  loadProducts()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  loadProducts()
}

const categoryName = (id) => {
  const category = categories.value.find((entry) => entry.id === id)
  return category ? category.name : '未分类'
}

const toPayload = () => ({
  name: form.value.name,
  description: form.value.description,
  price: form.value.price,
  stock: form.value.stock,
  imageUrl: form.value.imageUrl,
  categoryId: form.value.categoryId,
  active: form.value.active
})

const openDialog = (row) => {
  if (row) {
    form.value = { ...row }
  } else {
    form.value = {
      name: '',
      description: '',
      price: 0.01,
      stock: 100,
      categoryId: categories.value[0]?.id,
      imageUrl: '',
      active: true
    }
  }
  dialogVisible.value = true
}

const resetForm = () => { form.value = {} }

const handleSubmit = async () => {
  if (!form.value.name) {
    ElMessage.warning('请填写商品名称')
    return
  }
  saving.value = true
  try {
    if (form.value.id) {
      await adminApi.updateProduct(form.value.id, toPayload())
    } else {
      await adminApi.createProduct(toPayload())
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadProducts()
  } catch (e) { /* 拦截器已提示 */ } finally {
    saving.value = false
  }
}

const handleDelete = async (id) => {
  try {
    await ElMessageBox.confirm('确定删除该商品吗？此操作不可恢复。', '删除商品', { type: 'warning' })
    await adminApi.deleteProduct(id)
    ElMessage.success('删除成功')
    loadProducts()
  } catch (e) {
    /* 用户取消或接口失败（拦截器已提示） */
  }
}
</script>
