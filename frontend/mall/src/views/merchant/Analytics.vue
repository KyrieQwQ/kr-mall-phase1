<template>
  <div class="admin-page">
    <PageHeader title="经营看板" description="本店销售额趋势、分类占比、订单状态与热销排行，全部取自订单库实时聚合。" />

    <div class="toolbar">
      <el-radio-group v-model="days" size="small" @change="load">
        <el-radio-button :label="7">近 7 天</el-radio-button>
        <el-radio-button :label="30">近 30 天</el-radio-button>
        <el-radio-button :label="90">近 90 天</el-radio-button>
      </el-radio-group>
      <span class="toolbar__hint">
        数据更新时间：{{ data.generatedAt || '—' }} 统计口径：已支付及之后状态，金额为实付
      </span>
    </div>

    <div class="stat-grid">
      <article class="stat-card">
        <p class="stat-card__label">订单量（笔）</p>
        <p class="stat-card__value">{{ data.summary?.orderCount ?? 0 }}</p>
      </article>
      <article class="stat-card">
        <p class="stat-card__label">销售额（元）</p>
        <p class="stat-card__value"><small>¥</small> {{ money(data.summary?.revenue) }}</p>
      </article>
      <article class="stat-card">
        <p class="stat-card__label">客单价（元）</p>
        <p class="stat-card__value"><small>¥</small> {{ money(data.summary?.avgOrderAmount) }}</p>
      </article>
      <article class="stat-card">
        <p class="stat-card__label">售后单（笔）</p>
        <p class="stat-card__value">{{ data.summary?.refundCount ?? 0 }}</p>
      </article>
    </div>

    <div class="chart-grid">
      <section class="panel panel--wide">
        <h3 class="panel__title">销售额趋势（元）</h3>
        <div ref="trendEl" class="chart"></div>
      </section>
      <section class="panel">
        <h3 class="panel__title">分类销售额（元）</h3>
        <div ref="categoryEl" class="chart"></div>
      </section>
      <section class="panel">
        <h3 class="panel__title">订单状态占比（笔）</h3>
        <div ref="statusEl" class="chart"></div>
      </section>
    </div>

    <section class="panel">
      <h3 class="panel__title">热销商品 Top 5（按销售额，元）</h3>
      <el-table :data="data.topProducts" stripe size="small" empty-text="所选时间范围内暂无已支付订单">
        <el-table-column type="index" label="排名" width="70" align="center" />
        <el-table-column prop="name" label="商品" min-width="220" />
        <el-table-column prop="quantity" label="销量（件）" width="120" align="right" />
        <el-table-column label="销售额（元）" width="140" align="right">
          <template #default="{ row }">{{ money(row.revenue) }}</template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>

<script setup>
/**
 * 商家经营看板。
 * 数据来自 /api/merchant/analytics，按 days 参数筛选；四类图表均使用真实订单数据。
 */
import { onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import * as merchantApi from '../../api/merchant'
import PageHeader from '../../components/PageHeader.vue'

const days = ref(30)
const data = ref({ summary: {}, trend: [], categories: [], statusShare: [], topProducts: [], generatedAt: '' })

const trendEl = ref(null)
const categoryEl = ref(null)
const statusEl = ref(null)
let trendChart = null
let categoryChart = null
let statusChart = null

const money = (v) => Number(v || 0).toFixed(2)

const STATUS_LABEL = {
  PENDING: '待支付',
  PAID: '已支付',
  SHIPPED: '已发货',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  REFUNDING: '退款审核中',
  REFUNDED: '已退款',
  RETURNING: '退货审核中',
  RETURN_SHIPPED: '退货已寄回'
}

const render = () => {
  const trend = data.value.trend || []
  trendChart?.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['销售额'], bottom: 0 },
    grid: { left: 56, right: 24, top: 24, bottom: 48 },
    xAxis: { type: 'category', data: trend.map((p) => p.date), boundaryGap: false },
    yAxis: { type: 'value', name: '元' },
    series: [{
      name: '销售额',
      type: 'line',
      smooth: true,
      areaStyle: { opacity: 0.15 },
      data: trend.map((p) => Number(p.revenue || 0))
    }]
  }, true)

  const categories = data.value.categories || []
  categoryChart?.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['销售额'], bottom: 0 },
    grid: { left: 56, right: 24, top: 24, bottom: 48 },
    xAxis: { type: 'category', data: categories.map((c) => c.name) },
    yAxis: { type: 'value', name: '元' },
    series: [{
      name: '销售额',
      type: 'bar',
      barMaxWidth: 36,
      data: categories.map((c) => Number(c.revenue || 0))
    }]
  }, true)

  const shares = data.value.statusShare || []
  statusChart?.setOption({
    tooltip: { trigger: 'item', formatter: '{b}：{c} 笔（{d}%）' },
    legend: { bottom: 0 },
    series: [{
      name: '订单状态',
      type: 'pie',
      radius: ['38%', '64%'],
      center: ['50%', '44%'],
      label: { formatter: '{b}\n{d}%' },
      data: shares.map((s) => ({ name: STATUS_LABEL[s.status] || s.status, value: s.count }))
    }]
  }, true)
}

const resizeAll = () => {
  trendChart?.resize()
  categoryChart?.resize()
  statusChart?.resize()
}

const load = async () => {
  try {
    data.value = await merchantApi.getAnalytics({ days: days.value })
    render()
  } catch (e) {
    /* 拦截器已提示 */
  }
}

onMounted(() => {
  trendChart = echarts.init(trendEl.value)
  categoryChart = echarts.init(categoryEl.value)
  statusChart = echarts.init(statusEl.value)
  window.addEventListener('resize', resizeAll)
  load()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeAll)
  trendChart?.dispose()
  categoryChart?.dispose()
  statusChart?.dispose()
})
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.toolbar__hint {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 16px 20px;
}

.stat-card__label {
  margin: 0 0 8px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.stat-card__value {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
}

.stat-card__value small {
  font-size: 14px;
  font-weight: 400;
  margin-right: 2px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.panel {
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 16px 20px;
}

.panel--wide {
  grid-column: 1 / -1;
}

.panel__title {
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
}

.chart {
  width: 100%;
  height: 300px;
}

.panel--wide .chart {
  height: 320px;
}

@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .chart-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
