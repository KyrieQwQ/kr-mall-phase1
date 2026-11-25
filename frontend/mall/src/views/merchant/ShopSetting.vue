<template>
  <div class="admin-page">
    <PageHeader title="店铺设置" description="修改店铺名称、Logo 与公告；店铺状态由平台管理员控制。" />

    <div class="admin-panel">
      <el-form :model="shop" label-width="100px" class="admin-form">
        <el-form-item label="店铺名称">
          <el-input v-model="shop.name" maxlength="255" />
        </el-form-item>
        <el-form-item label="店铺 Logo">
          <el-input v-model="shop.logo" placeholder="图片 URL" maxlength="255" />
        </el-form-item>
        <el-form-item label="店铺公告">
          <el-input v-model="shop.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="save">保存修改</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
/**
 * 店铺设置：编辑本店名称、Logo 和公告。
 */
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as merchantApi from '../../api/merchant'
import PageHeader from '../../components/PageHeader.vue'

const shop = ref({})
const saving = ref(false)

onMounted(async () => {
  try {
    shop.value = await merchantApi.getShop()
  } catch (e) { /* 拦截器已提示 */ }
})

const save = async () => {
  if (!shop.value.name) {
    ElMessage.warning('店铺名称不能为空')
    return
  }
  saving.value = true
  try {
    shop.value = await merchantApi.updateShop({
      name: shop.value.name,
      logo: shop.value.logo,
      description: shop.value.description
    })
    ElMessage.success('店铺信息已更新')
  } catch (e) { /* 拦截器已提示 */ } finally {
    saving.value = false
  }
}
</script>
