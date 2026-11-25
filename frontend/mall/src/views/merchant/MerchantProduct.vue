<template>
  <div class="admin-page">
    <PageHeader title="本店商品" description="商品的价格与库存由规格组合出的 SKU 决定">
      <template #actions>
        <el-button type="primary" @click="openCreate">新增商品</el-button>
      </template>
    </PageHeader>

    <section class="admin-panel">
      <el-table :data="products" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="商品" min-width="220">
          <template #default="{ row }">
            <div class="cell-product">
              <img :src="row.imageUrl || FALLBACK" :alt="row.name" />
              <div>
                <p class="cell-name">{{ row.name }}</p>
                <p class="cell-sub">{{ row.brandName || '无品牌' }}</p>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="价格区间" width="150">
          <template #default="{ row }">
            <span class="num">
              ¥{{ money(row.minPrice) }}
              <template v-if="Number(row.maxPrice) > Number(row.minPrice)">
                - ¥{{ money(row.maxPrice) }}
              </template>
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="totalStock" label="库存" width="90" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.active ? 'success' : 'info'" size="small">
              {{ row.active ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <PagerBar v-model:page="page" :size="size" :total="total" @update:page="load" />
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑商品' : '新增商品'"
      width="920px"
      top="4vh"
      destroy-on-close
    >
      <ProductEditor
        :product="editingProduct"
        :categories="categories"
        :brands="brands"
        :submitting="saving"
        @save="save"
        @cancel="dialogVisible = false"
      />
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../../components/PageHeader.vue'
import PagerBar from '../../components/PagerBar.vue'
import ProductEditor from '../admin/ProductEditor.vue'
import { createProduct, deleteProduct, getProduct, listProducts, updateProduct } from '../../api/merchant'
import { listCategories } from '../../api/product'
import { listBrands } from '../../api/brand'

const FALLBACK = '/images/product-placeholder.svg'

const products = ref([])
const categories = ref([])
const brands = ref([])
const loading = ref(false)
const page = ref(0)
const size = ref(10)
const total = ref(0)

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const editingProduct = ref(null)

function money(value) {
  return Number(value || 0).toFixed(2)
}

async function load() {
  loading.value = true
  try {
    const result = await listProducts({ page: page.value, size: size.value })
    products.value = result.content || []
    total.value = result.totalElements || 0
  } finally {
    loading.value = false
  }
}

async function loadMeta() {
  const [tree, brandList] = await Promise.all([
    listCategories().catch(() => []),
    listBrands().catch(() => [])
  ])
  categories.value = tree || []
  brands.value = brandList || []
}

function openCreate() {
  editingId.value = null
  editingProduct.value = null
  dialogVisible.value = true
}

async function openEdit(row) {
  const id = row.id
  editingId.value = id
  editingProduct.value = null
  const detail = await getProduct(id)
  // 等待期间用户可能又点了另一个商品：晚到的响应不能覆盖当前编辑对象
  if (editingId.value !== id) {
    return
  }
  editingProduct.value = detail
  dialogVisible.value = true
}

async function save(payload) {
  saving.value = true
  try {
    if (editingId.value) {
      await updateProduct(editingId.value, payload)
    } else {
      await createProduct(payload)
    }
    ElMessage.success('商品已保存')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`删除商品「${row.name}」？`, '删除商品', {
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  await deleteProduct(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(() => {
  loadMeta()
  load()
})
</script>

<style scoped>
.cell-product {
  display: flex;
  align-items: center;
  gap: 10px;
}

.cell-product img {
  width: 48px;
  height: 36px;
  object-fit: cover;
  background: var(--color-bone);
}

.cell-name {
  font-weight: 600;
}

.cell-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
}
</style>
