<template>
  <div class="orders-page container">
    <header class="page-head">
      <div>
        <h1>我的订单</h1>
        <p class="page-sub">按状态查看订单进度，未支付订单超时会自动关闭。</p>
      </div>
    </header>

    <div class="status-filter" role="group" aria-label="按状态筛选订单">
      <button
        v-for="option in STATUS_FILTERS"
        :key="option.value"
        type="button"
        class="filter-chip"
        :class="{ active: statusFilter === option.value }"
        :aria-pressed="statusFilter === option.value"
        @click="handleStatusChange(option.value)"
      >{{ option.label }}</button>
    </div>

    <el-alert v-if="loadError" type="error" :closable="false" class="load-error">
      <template #title>订单加载失败：{{ loadError }}</template>
      <el-button size="small" type="primary" plain @click="loadOrders">重新加载</el-button>
    </el-alert>

    <div v-if="!loading && !loadError && orders.length === 0" class="empty">
      <p class="empty-title">没有符合条件的订单</p>
      <p class="empty-hint">{{ statusFilter ? '换个状态看看，或者去首页逛逛。' : '下单后可以在这里跟踪进度。' }}</p>
      <el-button type="primary" @click="$router.push('/')">去逛逛</el-button>
    </div>

    <div v-else class="order-list">
      <article
        v-for="(order, index) in orders"
        :key="order.id"
        class="order-card"
        :class="[
          `is-${String(order.status).toLowerCase()}`,
          { 'is-highlighted': highlightId === order.id }
        ]"
        :style="{ animationDelay: `${Math.min(index, 8) * 40}ms` }"
      >
        <header class="order-head">
          <div class="order-ident">
            <span class="order-no tabular">#{{ order.id }}</span>
            <span class="order-time">{{ formatTime(order.createdAt) }}</span>
          </div>
          <span class="status-badge" :class="`badge-${String(order.status).toLowerCase()}`">
            {{ getStatusText(order.status) }}
          </span>
        </header>

        <ol v-if="showProgress(order.status)" class="steps" aria-label="订单进度">
          <li
            v-for="(step, stepIndex) in STEPS"
            :key="step.status"
            :class="{ done: stepIndex <= currentStep(order.status), current: stepIndex === currentStep(order.status) }"
            :aria-current="stepIndex === currentStep(order.status) ? 'step' : undefined"
          >
            <span class="dot" aria-hidden="true"></span>
            <span class="step-label">{{ step.label }}</span>
          </li>
        </ol>
        <p v-else-if="order.status === 'CANCELLED'" class="state-note">
          订单已取消，库存与优惠券已退回。
        </p>
        <p v-else-if="order.status === 'REFUNDING'" class="state-note">
          退款申请已提交，等待商家或平台审核。
        </p>
        <p v-else-if="order.status === 'REFUNDED'" class="state-note">
          退款已完成，库存与优惠券已退回。
        </p>
        <p v-else-if="order.status === 'RETURNING'" class="state-note">
          {{ order.refund?.status === 'APPROVED'
            ? '商家已同意退货，请填写退货物流单号。'
            : '退货申请已提交，等待商家审核。' }}
        </p>
        <p v-else-if="order.status === 'RETURN_SHIPPED'" class="state-note">
          已寄回（单号 {{ order.refund?.trackingNo || '—' }}），等待商家确认收货。
        </p>

        <ul class="order-items">
          <li v-for="item in order.items" :key="item.id" class="order-item">
            <img
              :src="item.productImage || fallback"
              :alt="item.productName || '已删除商品'"
              class="item-img"
              @error="onImgError"
            />
            <span class="item-name">{{ item.productName || '已删除商品' }}</span>
            <span class="item-qty tabular">× {{ Number(item.quantity || 0) }}</span>
            <span class="item-price tabular">¥{{ money(item.price) }}</span>
          </li>
        </ul>

        <footer class="order-foot">
          <span class="foot-meta">共 {{ getTotalQty(order.items) }} 件</span>
          <span v-if="Number(order.discountAmount) > 0" class="foot-meta is-discount">
            已优惠 ¥{{ Number(order.discountAmount).toFixed(2) }}
          </span>
          <span class="foot-total">
            实付
            <strong class="tabular"><span class="currency">¥</span>{{ money(order.totalAmount) }}</strong>
          </span>
          <div v-if="order.status === 'PENDING'" class="foot-actions">
            <el-button
              type="primary"
              size="small"
              :loading="actingId === order.id"
              @click="pay(order)"
            >去支付</el-button>
            <el-button
              size="small"
              :loading="actingId === order.id"
              @click="cancel(order)"
            >取消订单</el-button>
          </div>
          <div v-else-if="order.status === 'PAID'" class="foot-actions">
            <el-button size="small" @click="openAfterSale(order, 'REFUND')">申请退款</el-button>
          </div>
          <div
            v-else-if="order.status === 'SHIPPED' || order.status === 'COMPLETED'"
            class="foot-actions"
          >
            <el-button size="small" @click="openAfterSale(order, 'RETURN')">申请退货</el-button>
          </div>
          <div
            v-else-if="order.status === 'RETURNING' && order.refund?.status === 'APPROVED'"
            class="foot-actions"
          >
            <el-button size="small" type="primary" @click="openShip(order)">填写退货单号</el-button>
          </div>
        </footer>

        <p v-if="order.status === 'PENDING'" class="pending-hint">
          未支付订单超时后会自动关闭，库存与优惠券将自动退回。
        </p>
      </article>
    </div>

    <PagerBar
      v-if="total > 0"
      :page="page"
      :size="size"
      :total="total"
      :page-sizes="PAGE_SIZE_OPTIONS"
      @update:page="handlePageChange"
      @update:size="handleSizeChange"
    />

    <el-dialog
      v-model="refundVisible"
      :title="refundMode === 'RETURN' ? '申请退货' : '申请退款'"
      width="460px"
    >
      <p class="refund-hint">
        订单 #{{ refundOrderId }}。{{ refundMode === 'RETURN'
          ? '商家同意后请寄回商品并填写物流单号，商家确认收货后退款。'
          : '提交后等待商家或平台审核；仅未发货订单可退款。' }}
      </p>
      <label class="field-label" for="refund-reason">申请原因</label>
      <el-input
        id="refund-reason"
        v-model="refundReason"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
        placeholder="请说明退款或退货原因"
      />
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="primary" :loading="refunding" @click="submitRefund">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="shipVisible" title="填写退货物流单号" width="420px">
      <p class="refund-hint">订单 #{{ shipOrderId }}。填写后等待商家确认收货。</p>
      <label class="field-label" for="return-tracking">物流单号</label>
      <el-input
        id="return-tracking"
        v-model="trackingNo"
        maxlength="64"
        placeholder="如：SF1234567890"
      />
      <template #footer>
        <el-button @click="shipVisible = false">取消</el-button>
        <el-button type="primary" :loading="shipping" @click="submitShip">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 我的订单页。
 * 状态进度让用户不用读状态文字也能知道订单走到哪一步；
 * 支付/取消仍调用原接口，成功后刷新列表，仅当订单仍在列表中时高亮一次。
 */
import { onBeforeUnmount, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as orderApi from '../api/order'
import { statusLabel } from '../constants/order'
import { FALLBACK_IMAGE, formatDateTime, money, int, onImageError } from '../utils/format'
import PagerBar from '../components/PagerBar.vue'

const PAGE_SIZE_OPTIONS = [10, 20, 50]

const STATUS_FILTERS = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'SHIPPED', label: '已发货' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'REFUNDING', label: '退款中' },
  { value: 'REFUNDED', label: '已退款' },
  { value: 'RETURNING', label: '退货中' },
  { value: 'RETURN_SHIPPED', label: '已寄回' }
]

const STEPS = [
  { status: 'PENDING', label: '待支付' },
  { status: 'PAID', label: '已支付' },
  { status: 'SHIPPED', label: '已发货' },
  { status: 'COMPLETED', label: '已完成' }
]

const STEP_INDEX = { PENDING: 0, PAID: 1, SHIPPED: 2, COMPLETED: 3 }

const orders = ref([])
const loading = ref(true)
const loadError = ref('')
const actingId = ref(null)
const highlightId = ref(null)
const refundVisible = ref(false)
const refundOrderId = ref(null)
const refundMode = ref('REFUND')
const refundReason = ref('')
const refunding = ref(false)
const shipVisible = ref(false)
const shipOrderId = ref(null)
const trackingNo = ref('')
const shipping = ref(false)
const statusFilter = ref('')
const page = ref(0)
const size = ref(10)
const total = ref(0)

const fallback = FALLBACK_IMAGE
const onImgError = onImageError
const formatTime = formatDateTime
const getStatusText = statusLabel
const getTotalQty = (items) =>
  (items || []).reduce((sum, item) => sum + int(item.quantity), 0)
const currentStep = (status) => STEP_INDEX[status] ?? 0
const showProgress = (status) => status in STEP_INDEX

let highlightTimer = null

onBeforeUnmount(() => {
  if (highlightTimer) clearTimeout(highlightTimer)
})

const loadOrders = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const result = await orderApi.listOrders({
      status: statusFilter.value || undefined,
      page: page.value,
      size: size.value
    })
    orders.value = result?.content || []
    total.value = result?.totalElements || 0
  } catch (e) {
    loadError.value = e?.message || '网络异常'
  } finally {
    loading.value = false
  }
}

onMounted(loadOrders)

const handleStatusChange = (value) => {
  if (statusFilter.value === value) return
  statusFilter.value = value
  page.value = 0
  loadOrders()
}

const handlePageChange = (nextPage) => {
  page.value = nextPage
  loadOrders()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  loadOrders()
}

/** 刷新后若该订单仍在列表，高亮一次；不在列表（例如待支付筛选下已支付）就不做延迟 */
const flashIfPresent = (orderId) => {
  if (highlightTimer) clearTimeout(highlightTimer)
  highlightId.value = orderId
  highlightTimer = setTimeout(() => {
    highlightId.value = null
  }, 600)
}

const doAction = async (order, action) => {
  if (actingId.value) return
  actingId.value = order.id
  try {
    await action()
    await loadOrders()
    if (orders.value.some((entry) => entry.id === order.id)) {
      flashIfPresent(order.id)
    }
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    actingId.value = null
  }
}

const pay = (order) => doAction(order, async () => {
  await orderApi.payOrder(order.id)
  ElMessage.success('支付成功')
})

const openAfterSale = (order, mode) => {
  refundOrderId.value = order.id
  refundMode.value = mode
  refundReason.value = ''
  refundVisible.value = true
}

const submitRefund = async () => {
  if (!refundReason.value.trim()) {
    ElMessage.warning('请填写申请原因')
    return
  }
  refunding.value = true
  try {
    await orderApi.applyRefund(refundOrderId.value, refundReason.value.trim())
    ElMessage.success(refundMode.value === 'RETURN'
      ? '退货申请已提交，请等待商家审核'
      : '退款申请已提交，请等待审核')
    refundVisible.value = false
    await loadOrders()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    refunding.value = false
  }
}

const openShip = (order) => {
  shipOrderId.value = order.id
  trackingNo.value = ''
  shipVisible.value = true
}

const submitShip = async () => {
  if (!trackingNo.value.trim()) {
    ElMessage.warning('请填写退货物流单号')
    return
  }
  shipping.value = true
  try {
    await orderApi.shipReturn(shipOrderId.value, trackingNo.value.trim())
    ElMessage.success('已提交物流单号，等待商家确认收货')
    shipVisible.value = false
    await loadOrders()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    shipping.value = false
  }
}

const cancel = async (order) => {
  try {
    await ElMessageBox.confirm(
      '取消后库存与优惠券会退回，确定取消该订单吗？', '取消订单',
      { type: 'warning', confirmButtonText: '确定取消', cancelButtonText: '再想想' }
    )
  } catch (e) {
    return
  }
  await doAction(order, async () => {
    await orderApi.cancelOrder(order.id)
    ElMessage.success('订单已取消，库存与优惠券已退回')
  })
}
</script>

<style scoped>
.orders-page {
  padding: var(--space-10) 0 var(--space-16);
}

.page-head h1 {
  font-size: clamp(1.6rem, 3vw, 2rem);
  font-weight: 750;
  letter-spacing: -0.01em;
}

.page-sub {
  margin-top: var(--space-1);
  font-size: 13px;
  color: var(--color-text-muted);
}

.status-filter {
  display: flex;
  gap: var(--space-2);
  margin: var(--space-5) 0 var(--space-6);
  overflow-x: auto;
  padding-bottom: 2px;
  scrollbar-width: none;
}

.status-filter::-webkit-scrollbar {
  display: none;
}

.filter-chip {
  flex: none;
  min-height: 36px;
  padding: 0 var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background-color var(--duration-base) var(--ease-standard),
    color var(--duration-base) var(--ease-standard),
    border-color var(--duration-base) var(--ease-standard);
}

.filter-chip:hover {
  border-color: var(--color-primary);
  color: var(--color-primary-ink);
}

.filter-chip.active {
  background: var(--color-primary);
  border-color: var(--color-primary);
  color: var(--color-on-primary);
}

.load-error {
  margin-bottom: var(--space-5);
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
}

.order-card {
  padding: var(--space-5) var(--space-6) var(--space-4);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  animation: rise-in var(--duration-slow) var(--ease-standard) both;
  transition: border-color var(--duration-slow) var(--ease-standard),
    box-shadow var(--duration-slow) var(--ease-standard);
}

.order-card.is-highlighted {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px var(--color-primary-soft);
}

@keyframes rise-in {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
}

.order-ident {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  min-width: 0;
}

.order-no {
  font-size: 14px;
  font-weight: 700;
}

.order-time {
  font-size: 12px;
  color: var(--color-text-muted);
}

.status-badge {
  flex: none;
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 600;
}

.badge-pending {
  background: var(--color-warning-soft);
  color: var(--color-warning);
}

.badge-paid {
  background: var(--color-primary-soft);
  color: var(--color-primary-ink);
}

.badge-shipped {
  background: var(--color-info-soft);
  color: var(--color-info);
}

.badge-completed {
  background: var(--color-success-soft);
  color: var(--color-success);
}

.badge-cancelled {
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
}

.badge-refunding {
  background: var(--color-warning-soft);
  color: var(--color-warning);
}

.badge-refunded {
  background: var(--color-info-soft);
  color: var(--color-info);
}

.badge-returning {
  background: var(--color-warning-soft);
  color: var(--color-warning);
}

.badge-return_shipped {
  background: var(--color-primary-soft);
  color: var(--color-primary-ink);
}

.steps {
  display: flex;
  margin: var(--space-5) 0 var(--space-4);
  padding: 0;
  list-style: none;
}

.steps li {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.steps li::before {
  content: '';
  position: absolute;
  top: 5px;
  left: -50%;
  width: 100%;
  height: 2px;
  background: var(--color-border);
  z-index: 0;
}

.steps li:first-child::before {
  display: none;
}

.steps li.done::before {
  background: var(--color-primary);
}

.dot {
  position: relative;
  z-index: 1;
  width: 12px;
  height: 12px;
  border: 2px solid var(--color-border-strong);
  border-radius: 50%;
  background: var(--color-surface);
}

.steps li.done .dot {
  border-color: var(--color-primary);
  background: var(--color-primary);
}

.steps li.current .dot {
  box-shadow: 0 0 0 4px var(--color-primary-soft);
}

.order-card.is-pending .steps li.current .dot {
  animation: step-pulse 2.4s var(--ease-in-out) infinite;
}

@keyframes step-pulse {
  0%, 100% {
    box-shadow: 0 0 0 4px var(--color-primary-soft);
  }
  50% {
    box-shadow: 0 0 0 7px var(--color-primary-soft);
  }
}

.steps li.done {
  color: var(--color-text-secondary);
}

.steps li.current {
  color: var(--color-primary-ink);
  font-weight: 600;
}

.state-note {
  margin: var(--space-4) 0;
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius-sm);
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
  font-size: 13px;
}

.refund-hint {
  margin-bottom: var(--space-4);
  font-size: 13px;
  color: var(--color-text-muted);
  line-height: 1.6;
}

.field-label {
  display: block;
  margin-bottom: var(--space-2);
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-secondary);
}

.order-items {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--color-border);
}

.order-item {
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3) 0;
  border-bottom: 1px solid var(--color-border);
}

.item-img {
  width: 48px;
  height: 48px;
  border-radius: var(--radius-xs);
  object-fit: cover;
  background: var(--color-surface-muted);
}

.item-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  color: var(--color-text);
}

.item-qty {
  font-size: 13px;
  color: var(--color-text-muted);
}

.item-price {
  font-size: 13px;
  color: var(--color-text-secondary);
}

.order-foot {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--space-4);
  padding-top: var(--space-4);
  font-size: 13px;
  color: var(--color-text-muted);
}

.foot-meta.is-discount {
  color: var(--color-success);
}

.foot-total {
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  color: var(--color-text-secondary);
}

.foot-total strong {
  font-size: 1.3rem;
  font-weight: 800;
  color: var(--color-text);
}

.foot-total .currency {
  margin-right: 2px;
  font-size: 0.8rem;
  color: var(--color-primary-ink);
}

.foot-actions {
  display: flex;
  gap: var(--space-2);
}

.pending-hint {
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: 1px dashed var(--color-border);
  text-align: right;
  font-size: 12px;
  color: var(--color-text-muted);
}

.empty {
  padding: var(--space-16) var(--space-6);
  text-align: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
}

.empty-title {
  font-size: 1.1rem;
  font-weight: 700;
}

.empty-hint {
  margin: var(--space-2) 0 var(--space-5);
  font-size: 14px;
  color: var(--color-text-muted);
}

@media (prefers-reduced-motion: reduce) {
  .order-card {
    animation: none;
  }

  .order-card.is-pending .steps li.current .dot {
    animation: none;
  }
}

@media (max-width: 640px) {
  .orders-page {
    padding-top: var(--space-6);
  }

  .order-card {
    padding: var(--space-4);
  }

  .order-head {
    align-items: flex-start;
  }

  .order-ident {
    flex-direction: column;
    gap: 2px;
  }

  .steps {
    margin-top: var(--space-4);
  }

  .step-label {
    font-size: 11px;
  }

  .order-foot {
    justify-content: space-between;
    gap: var(--space-2);
  }

  .foot-meta {
    order: 3;
  }

  .foot-total {
    order: 1;
  }

  .foot-actions {
    order: 2;
  }

  .pending-hint {
    text-align: left;
  }
}
</style>
