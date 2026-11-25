<template>
  <div class="orders container">
    <header class="orders-head">
      <h1 class="orders-title">我的订单</h1>
      <nav class="tabs" aria-label="订单状态">
        <button
          v-for="tab in tabs"
          :key="tab.value"
          type="button"
          class="tab"
          :class="{ active: status === tab.value }"
          :aria-pressed="status === tab.value"
          @click="changeTab(tab.value)"
        >
          {{ tab.label }}
        </button>
      </nav>
    </header>

    <div v-if="loading" class="skeleton list-skeleton"></div>

    <div v-else-if="!orders.length" class="empty">
      <p class="empty-title">这里还没有订单</p>
      <p>下单后可以在这里查看进度、支付与售后。</p>
      <RouterLink to="/" class="btn">去逛逛</RouterLink>
    </div>

    <template v-else>
      <article v-for="order in orders" :key="order.id" class="order">
        <header class="order-head">
          <div class="order-meta">
            <span class="order-no num">#{{ order.id }}</span>
            <span class="faint">{{ formatTime(order.createdAt) }}</span>
            <span class="faint">{{ order.receiverName }} · {{ order.receiverPhone }}</span>
          </div>
          <span class="order-status" :class="`status-${order.status}`">
            {{ order.statusLabel || statusLabel(order.status) }}
          </span>
        </header>

        <ul class="order-items">
          <li v-for="item in order.items" :key="item.id" class="order-item">
            <RouterLink :to="`/product/${item.productId}`" class="item-media">
              <img :src="item.productImage || FALLBACK" :alt="item.productName" />
            </RouterLink>
            <div class="item-main">
              <RouterLink :to="`/product/${item.productId}`" class="item-name">
                {{ item.productName }}
              </RouterLink>
              <p class="faint item-spec">{{ item.skuSpecText || '默认规格' }}</p>
            </div>
            <span class="item-price num">¥{{ formatMoney(item.price) }}</span>
            <span class="item-qty num faint">× {{ item.quantity }}</span>
          </li>
        </ul>

        <footer class="order-foot">
          <div class="order-sum">
            <span class="faint">商品 {{ totalQuantity(order) }} 件</span>
            <span class="faint" v-if="Number(order.discountAmount) > 0">
              优惠 −¥{{ formatMoney(order.discountAmount) }}
            </span>
            <span class="order-amount">
              实付 <PriceTag :value="order.totalAmount" size="sm" />
            </span>
          </div>

          <div class="order-actions">
            <template v-if="order.status === 'PENDING'">
              <button type="button" class="btn btn-sm btn-primary" @click="pay(order)">去支付</button>
              <button type="button" class="btn btn-sm" @click="cancel(order)">取消订单</button>
            </template>

            <template v-else-if="order.status === 'PAID'">
              <button type="button" class="btn btn-sm" @click="refund(order)">申请退款</button>
            </template>

            <template v-else-if="order.status === 'SHIPPED' || order.status === 'COMPLETED'">
              <button type="button" class="btn btn-sm" @click="refund(order, true)">
                退货退款
              </button>
            </template>

            <template v-else-if="order.status === 'RETURNING'">
              <button type="button" class="btn btn-sm" @click="shipReturn(order)">
                填写退货单号
              </button>
            </template>

            <RouterLink :to="`/product/${order.items[0]?.productId}`" class="btn btn-sm">
              再次购买
            </RouterLink>
          </div>
        </footer>
      </article>

      <Pager
        :page="page"
        :total-pages="totalPages"
        :total-elements="total"
        @change="goPage"
      />
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PriceTag from '../components/PriceTag.vue'
import Pager from '../components/Pager.vue'
import { applyRefund, cancelOrder, listOrders, payOrder, shipReturn as shipReturnApi } from '../api/order'
import { statusLabel } from '../constants/order'

const FALLBACK = '/images/product-placeholder.svg'

const tabs = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'SHIPPED', label: '已发货' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'REFUNDING', label: '退款中' }
]

const orders = ref([])
const status = ref('')
const page = ref(0)
const totalPages = ref(0)
const total = ref(0)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const result = await listOrders({
      status: status.value || undefined,
      page: page.value,
      size: 10
    })
    orders.value = result.content || []
    total.value = result.totalElements || 0
    totalPages.value = result.totalPages || 0
  } catch (e) {
    orders.value = []
  } finally {
    loading.value = false
  }
}

function changeTab(value) {
  status.value = value
  page.value = 0
  load()
}

function goPage(next) {
  page.value = next
  load()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function totalQuantity(order) {
  return (order.items || []).reduce((sum, item) => sum + Number(item.quantity || 0), 0)
}

function formatMoney(value) {
  return Number(value || 0).toFixed(2)
}

function formatTime(raw) {
  if (!raw) {
    return ''
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return String(raw)
  }
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}`
}

async function pay(order) {
  await payOrder(order.id)
  ElMessage.success('支付成功')
  await load()
}

async function cancel(order) {
  try {
    await ElMessageBox.confirm('取消后库存与优惠券会退回，确认取消这笔订单？', '取消订单', {
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想'
    })
  } catch (e) {
    return
  }
  await cancelOrder(order.id)
  ElMessage.success('订单已取消')
  await load()
}

async function refund(order, isReturn = false) {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt(
      isReturn ? '说明退货原因，商家审核通过后需要寄回商品。' : '说明退款原因。',
      isReturn ? '申请退货退款' : '申请退款',
      {
        confirmButtonText: '提交申请',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：不想要了',
        inputValidator: (value) => (value && value.trim() ? true : '请填写原因')
      }
    )
    reason = result.value.trim()
  } catch (e) {
    return
  }
  await applyRefund(order.id, reason)
  ElMessage.success('售后申请已提交')
  await load()
}

async function shipReturn(order) {
  let trackingNo = ''
  try {
    const result = await ElMessageBox.prompt('填写寄回的快递单号，商家收到后处理退款。', '退货单号', {
      confirmButtonText: '提交',
      cancelButtonText: '取消',
      inputValidator: (value) => (value && value.trim() ? true : '请填写快递单号')
    })
    trackingNo = result.value.trim()
  } catch (e) {
    return
  }
  await shipReturnApi(order.id, trackingNo)
  ElMessage.success('退货单号已提交')
  await load()
}

onMounted(load)
</script>

<style scoped>
.orders {
  padding-top: var(--space-10);
}

.orders-head {
  padding-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
}

.orders-title {
  font-size: var(--text-display);
  letter-spacing: -0.03em;
}

.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-5);
  margin-top: var(--space-4);
}

.tab {
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-ink-60);
  font-size: var(--text-sm);
  cursor: pointer;
}

.tab:hover {
  color: var(--color-ink);
}

.tab.active {
  color: var(--color-ink);
  font-weight: var(--weight-bold);
}

.order {
  border: var(--rule);
  margin-top: var(--space-4);
}

.order-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-3) var(--space-4);
  background: var(--color-bone);
  border-bottom: var(--rule);
  font-size: var(--text-xs);
}

.order-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-4);
}

.order-no {
  font-weight: var(--weight-medium);
  color: var(--color-ink);
}

.order-status {
  font-weight: var(--weight-medium);
  color: var(--color-ink);
}

.status-PENDING { color: var(--color-alert); }
.status-CANCELLED { color: var(--color-ink-30); }
.status-REFUNDING,
.status-RETURNING { color: var(--color-warning); }

.order-items {
  list-style: none;
  margin: 0;
  padding: 0;
}

.order-item {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr) 90px 60px;
  gap: var(--space-3);
  align-items: center;
  padding: var(--space-3) var(--space-4);
  border-bottom: var(--rule);
}

.order-item:last-child {
  border-bottom: 0;
}

.item-media {
  width: 72px;
  height: 54px;
  background: var(--color-bone);
}

.item-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.item-name {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
}

.item-name:hover {
  color: var(--color-alert);
}

.item-spec {
  font-size: var(--text-xs);
  margin-top: 2px;
}

.item-price {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.item-qty {
  font-size: var(--text-xs);
  text-align: right;
}

.order-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-3) var(--space-4);
  border-top: var(--rule);
}

.order-sum {
  display: flex;
  align-items: baseline;
  gap: var(--space-4);
  font-size: var(--text-xs);
}

.order-amount {
  display: inline-flex;
  align-items: baseline;
  gap: var(--space-2);
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.order-actions {
  display: flex;
  gap: var(--space-2);
}

.list-skeleton {
  height: 220px;
  margin-top: var(--space-4);
}

@media (max-width: 640px) {
  .order-item {
    grid-template-columns: 64px minmax(0, 1fr);
    grid-template-areas:
      "media main"
      "price qty";
    row-gap: var(--space-2);
  }

  .item-media { grid-area: media; }
  .item-main { grid-area: main; }
  .item-price { grid-area: price; }
  .item-qty { grid-area: qty; text-align: right; }
}
</style>
