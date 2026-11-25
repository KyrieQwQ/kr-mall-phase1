<template>
  <div class="admin-page">
    <PageHeader
      title="分类管理"
      description="两级结构：一级是频道（/c/slug），二级是商品挂载点；商品只能挂在二级分类下"
    >
      <template #actions>
        <el-button type="primary" @click="openCreate(null)">新增一级频道</el-button>
      </template>
    </PageHeader>

    <section class="admin-panel">
      <el-table
        :data="tree"
        v-loading="loading"
        border
        row-key="id"
        default-expand-all
        :tree-props="{ children: 'children' }"
      >
        <el-table-column prop="name" label="分类" min-width="200">
          <template #default="{ row }">
            <span class="cat-name">
              <span v-if="row.icon" class="cat-icon">{{ row.icon }}</span>
              {{ row.name }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="slug" label="slug" width="140">
          <template #default="{ row }">
            <code v-if="row.slug">/c/{{ row.slug }}</code>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="层级" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.parentId ? 'info' : 'primary'">
              {{ row.parentId ? '二级' : '一级' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" />
        <el-table-column prop="productCount" label="商品数" width="90" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="!row.parentId"
              link
              type="primary"
              @click="openCreate(row)"
            >加子分类</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px">
      <el-form label-width="80px">
        <el-form-item label="上级" v-if="!isRootLevel">
          <el-input :model-value="parentName" disabled />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="form.name" maxlength="50" />
        </el-form-item>
        <el-form-item label="slug">
          <el-input v-model="form.slug" maxlength="64" placeholder="小写字母/数字/短横线" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="form.icon" maxlength="50" placeholder="emoji，如 🎧" />
        </el-form-item>
        <el-form-item label="频道图">
          <el-input v-model="form.image" maxlength="500" placeholder="图片 URL，可留空" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="999" />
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../../components/PageHeader.vue'
import {
  createCategory,
  deleteCategory,
  listCategories,
  updateCategory
} from '../../api/admin'

const tree = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const parentId = ref(null)
const parentName = ref('')

const form = reactive({ name: '', slug: '', icon: '', image: '', sort: 0 })

const isRootLevel = computed(() => editingId.value != null || parentId.value == null)

const dialogTitle = computed(() => {
  if (editingId.value) {
    return '编辑分类'
  }
  return parentId.value ? '新增子分类' : '新增一级频道'
})

async function load() {
  loading.value = true
  try {
    tree.value = (await listCategories()) || []
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.name = ''
  form.slug = ''
  form.icon = ''
  form.image = ''
  form.sort = 0
}

function openCreate(parent) {
  editingId.value = null
  parentId.value = parent?.id ?? null
  parentName.value = parent?.name ?? ''
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  parentId.value = row.parentId ?? null
  parentName.value = row.parentId
    ? tree.value.find((root) => root.id === row.parentId)?.name || ''
    : ''
  form.name = row.name || ''
  form.slug = row.slug || ''
  form.icon = row.icon || ''
  form.image = row.image || ''
  form.sort = row.sort ?? 0
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('分类名称不能为空')
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      slug: form.slug.trim() || null,
      icon: form.icon.trim() || null,
      image: form.image.trim() || null,
      parentId: parentId.value,
      sort: form.sort
    }
    if (editingId.value) {
      await updateCategory(editingId.value, payload)
    } else {
      await createCategory(payload)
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
    await ElMessageBox.confirm(
      `删除分类「${row.name}」？有子分类或商品时无法删除。`,
      '删除分类',
      { confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  await deleteCategory(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.cat-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.cat-icon {
  font-size: 15px;
}

code {
  font-family: var(--font-mono, ui-monospace, monospace);
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
}
</style>
