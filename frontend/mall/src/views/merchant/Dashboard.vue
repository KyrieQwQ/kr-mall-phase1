<template>
  <div class="admin-page">
    <PageHeader title="仪表盘" description="本店累计订单与销售额，按数据库聚合统计。" />

    <div class="admin-stats">
      <article class="stat-card">
        <p class="stat-card__label">累计订单量</p>
        <p class="stat-card__value">{{ data.orderCount }}</p>
      </article>
      <article class="stat-card">
        <p class="stat-card__label">累计销售额</p>
        <p class="stat-card__value">
          <small>¥</small> {{ Number(data.revenue).toFixed(2) }}
        </p>
      </article>
    </div>
  </div>
</template>

<script setup>
/**
 * 商家仪表盘：展示本店累计订单数和销售额。
 */
import { ref, onMounted } from 'vue'
import * as merchantApi from '../../api/merchant'
import PageHeader from '../../components/PageHeader.vue'

const data = ref({ orderCount: 0, revenue: 0 })

onMounted(async () => {
  try {
    data.value = await merchantApi.getDashboard()
  } catch (e) { /* 拦截器已提示 */ }
})
</script>
