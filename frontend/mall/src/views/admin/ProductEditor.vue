<template>
  <div class="editor">
    <el-form label-width="88px" label-position="right">
      <el-form-item label="商品名称" required>
        <el-input v-model="form.name" maxlength="100" show-word-limit />
      </el-form-item>
      <el-form-item label="卖点">
        <el-input v-model="form.subTitle" maxlength="100" placeholder="一句话说清最大的卖点" />
      </el-form-item>
      <el-form-item label="描述">
        <el-input v-model="form.description" type="textarea" rows="2" maxlength="500" />
      </el-form-item>
      <el-form-item label="主图">
        <el-input v-model="form.imageUrl" maxlength="500" placeholder="/images/products/xxx.jpg" />
      </el-form-item>
      <el-form-item label="品牌">
        <el-select v-model="form.brandId" clearable placeholder="不挂品牌" class="w-full">
          <el-option
            v-for="brand in brands"
            :key="brand.id"
            :label="brand.name"
            :value="brand.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="分类" required>
        <el-select v-model="form.categoryId" placeholder="只能选二级分类" class="w-full">
          <el-option-group
            v-for="group in categories"
            :key="group.id"
            :label="group.name"
          >
            <el-option
              v-for="child in group.children"
              :key="child.id"
              :label="child.name"
              :value="child.id"
            />
          </el-option-group>
        </el-select>
      </el-form-item>
      <el-form-item label="上架">
        <el-switch v-model="form.active" active-text="上架" inactive-text="下架" />
      </el-form-item>
    </el-form>

    <section class="block">
      <div class="block-head">
        <h3>规格</h3>
        <el-button size="small" @click="addSpec">新增规格组</el-button>
      </div>
      <p class="tip">
        每个规格组的多个值用英文逗号分隔，例如「黑,白」。下面的 SKU 组合由这些值自动生成。
      </p>
      <div v-for="(spec, index) in specs" :key="spec.key" class="spec-row">
        <el-input v-model="spec.name" class="spec-name" maxlength="30" placeholder="规格名，如 颜色" />
        <el-input
          v-model="spec.valuesText"
          class="spec-values"
          placeholder="规格值，如 黑,白"
        />
        <el-button link type="danger" @click="removeSpec(index)">删除</el-button>
      </div>
      <p v-if="!specs.length" class="tip">还没有规格组，商品至少需要一个。</p>
    </section>

    <section class="block">
      <div class="block-head">
        <h3>SKU 组合（{{ combos.length }} 个）</h3>
      </div>
      <el-table :data="combos" border size="small" max-height="360">
        <el-table-column label="规格组合" min-width="180">
          <template #default="{ row }">{{ row.text }}</template>
        </el-table-column>
        <el-table-column label="价格" width="150">
          <template #default="{ row }">
            <el-input-number
              v-model="skuState[row.key].price"
              :min="0.01"
              :precision="2"
              :step="10"
              size="small"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="库存" width="140">
          <template #default="{ row }">
            <el-input-number
              v-model="skuState[row.key].stock"
              :min="0"
              :step="1"
              size="small"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="SKU 图" min-width="160">
          <template #default="{ row }">
            <el-input v-model="skuState[row.key].imageUrl" size="small" placeholder="可留空" />
          </template>
        </el-table-column>
        <el-table-column label="可售" width="80">
          <template #default="{ row }">
            <el-switch v-model="skuState[row.key].active" size="small" />
          </template>
        </el-table-column>
      </el-table>
    </section>

    <section class="block">
      <div class="block-head">
        <h3>参数</h3>
        <el-button size="small" @click="addParam">新增参数</el-button>
      </div>
      <div v-for="(param, index) in params" :key="index" class="param-row">
        <el-input v-model="param.name" placeholder="参数名，如 屏幕尺寸" maxlength="50" />
        <el-input v-model="param.value" placeholder="参数值，如 6.7 英寸" maxlength="255" />
        <el-checkbox v-model="param.comparable">参与对比</el-checkbox>
        <el-button link type="danger" @click="params.splice(index, 1)">删除</el-button>
      </div>
      <p v-if="!params.length" class="tip">参数只用于详情页展示与对比，不影响价格库存。</p>
    </section>

    <div class="actions">
      <el-button @click="$emit('cancel')">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">保存商品</el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

/**
 * 商品编辑器：规格组 -> 组合 -> 逐 SKU 价格库存 -> 参数。
 *
 * 组合由规格值自动生成，管理员只填价格与库存；
 * 编辑已有商品时，用详情接口返回的 specValueIds 还原每个 SKU 归属的组合。
 */
const props = defineProps({
  product: { type: Object, default: null },
  categories: { type: Array, default: () => [] },
  brands: { type: Array, default: () => [] },
  submitting: { type: Boolean, default: false }
})

const emit = defineEmits(['save', 'cancel'])

let uid = 0
const nextKey = () => `s${++uid}`

const form = reactive({
  name: '',
  subTitle: '',
  description: '',
  imageUrl: '',
  brandId: null,
  categoryId: null,
  active: true
})

const specs = ref([])
const params = ref([])
const skuState = reactive({})

/** 解析「黑,白」这样的输入 */
function valuesOf(spec) {
  return String(spec.valuesText || '')
    .split(/[,，]/)
    .map((value) => value.trim())
    .filter(Boolean)
}

const validSpecs = computed(() =>
  specs.value
    .map((spec) => ({ name: String(spec.name || '').trim(), values: valuesOf(spec) }))
    .filter((spec) => spec.name && spec.values.length)
)

/** 规格值的笛卡尔积 */
const combos = computed(() => {
  if (!validSpecs.value.length) {
    return []
  }
  let acc = [[]]
  for (const spec of validSpecs.value) {
    const next = []
    for (const prefix of acc) {
      for (const value of spec.values) {
        next.push([...prefix, value])
      }
    }
    acc = next
  }
  return acc.map((values) => ({
    key: values.join('\u0001'),
    values,
    text: values.join(' / ')
  }))
})

/** 组合变化时补齐缺失的价格库存，已有值保留 */
watch(
  combos,
  (list) => {
    const keep = new Set()
    for (const combo of list) {
      keep.add(combo.key)
      if (!skuState[combo.key]) {
        skuState[combo.key] = { price: 0, stock: 0, imageUrl: '', active: true }
      }
    }
    for (const key of Object.keys(skuState)) {
      if (!keep.has(key)) {
        delete skuState[key]
      }
    }
  },
  { immediate: true }
)

/** 编辑已有商品：把详情还原成表单 */
watch(
  () => props.product,
  (product) => {
    reset()
    if (!product) {
      return
    }
    form.name = product.name || ''
    form.subTitle = product.subTitle || ''
    form.description = product.description || ''
    form.imageUrl = product.imageUrl || ''
    form.brandId = product.brand?.id ?? null
    form.categoryId = product.categoryId ?? null
    form.active = product.active !== false

    const groups = product.specs || []
    specs.value = groups.map((group) => ({
      key: nextKey(),
      name: group.name,
      valuesText: group.values.map((value) => value.value).join(',')
    }))
    params.value = (product.params || []).map((param) => ({
      name: param.name,
      value: param.value,
      comparable: param.comparable !== false
    }))

    // 用 specValueIds 的顺序还原组合，再按组合键写回价格库存
    for (const sku of product.skus || []) {
      const values = (sku.specValueIds || []).map((valueId, index) => {
        const group = groups[index]
        return group?.values.find((value) => value.id === valueId)?.value
      })
      if (values.some((value) => value == null)) {
        continue
      }
      const key = values.join('\u0001')
      skuState[key] = {
        price: Number(sku.price) || 0,
        stock: Number(sku.stock) || 0,
        imageUrl: sku.imageUrl || '',
        active: sku.active !== false
      }
    }
  },
  { immediate: true }
)

function reset() {
  form.name = ''
  form.subTitle = ''
  form.description = ''
  form.imageUrl = ''
  form.brandId = null
  form.categoryId = null
  form.active = true
  specs.value = []
  params.value = []
  for (const key of Object.keys(skuState)) {
    delete skuState[key]
  }
}

function addSpec() {
  specs.value.push({ key: nextKey(), name: '', valuesText: '' })
}

function removeSpec(index) {
  specs.value.splice(index, 1)
}

function addParam() {
  params.value.push({ name: '', value: '', comparable: true })
}

function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写商品名称')
    return
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择二级分类')
    return
  }
  if (!validSpecs.value.length) {
    ElMessage.warning('至少需要一个填好的规格组')
    return
  }
  const skus = combos.value.map((combo) => {
    const state = skuState[combo.key] || {}
    return {
      specValues: combo.values,
      price: Number(state.price) || 0,
      stock: Number(state.stock) || 0,
      imageUrl: state.imageUrl || null,
      active: state.active !== false
    }
  })
  const invalid = skus.find((sku) => !(sku.price > 0))
  if (invalid) {
    ElMessage.warning('每个 SKU 的价格都必须大于 0')
    return
  }

  emit('save', {
    name: form.name.trim(),
    subTitle: form.subTitle.trim() || null,
    description: form.description,
    imageUrl: form.imageUrl.trim() || null,
    brandId: form.brandId || null,
    categoryId: form.categoryId,
    active: form.active,
    specs: validSpecs.value,
    skus,
    params: params.value
      .filter((param) => param.name.trim() && param.value.trim())
      .map((param) => ({
        name: param.name.trim(),
        value: param.value.trim(),
        comparable: param.comparable
      }))
  })
}
</script>

<style scoped>
.editor {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.w-full {
  width: 100%;
}

.block {
  border-top: var(--rule, 1px solid #e4e2dd);
  padding-top: var(--space-4);
}

.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--space-2);
}

.block-head h3 {
  font-size: 15px;
  font-weight: 600;
}

.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
  margin-bottom: 8px;
}

.spec-row,
.param-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.spec-name {
  width: 180px;
  flex: 0 0 auto;
}

.spec-values {
  flex: 1;
}

.param-row :deep(.el-input) {
  flex: 1;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: var(--space-4);
  border-top: 1px solid var(--el-border-color-lighter, #ebeef5);
}
</style>
