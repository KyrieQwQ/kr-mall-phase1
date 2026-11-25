<template>
  <div class="cart container">
    <header class="cart-head">
      <h1 class="cart-title">购物车</h1>
      <p class="faint">
        {{ cartStore.items.length ? `共 ${cartStore.count} 件` : '还没有加入商品' }}
      </p>
    </header>

    <div v-if="!cartStore.items.length" class="empty">
      <p class="empty-title">购物车是空的</p>
      <p>先去逛逛，选好规格再放进来。</p>
      <RouterLink to="/" class="btn">去挑商品</RouterLink>
    </div>

    <div v-else class="cart-body">
      <div class="cart-list">
        <div class="list-head">
          <span>商品</span>
          <span class="col-price">单价</span>
          <span class="col-qty">数量</span>
          <span class="col-sub">小计</span>
          <span class="col-op"></span>
        </div>

        <article
          v-for="item in cartStore.items"
          :key="item.id"
          class="row"
          :class="{ 'row-bad': !item.available }"
        >
          <div class="row-main">
            <RouterLink :to="`/product/${item.productId}`" class="row-media">
              <img :src="item.imageUrl || FALLBACK" :alt="item.name" />
            </RouterLink>
            <div class="row-info">
              <RouterLink :to="`/product/${item.productId}`" class="row-name">
                {{ item.name }}
              </RouterLink>
              <p class="row-spec faint">
                {{ item.specText || '默认规格' }}
                <span v-if="!item.available" class="row-warn">该规格已下架或售罄</span>
              </p>
              <p class="row-shop faint">{{ item.shopName }}</p>
            </div>
          </div>

          <div class="col-price">
            <PriceTag :value="item.price" size="sm" />
          </div>

          <div class="col-qty">
            <div class="qty-stepper">
              <button
                type="button"
                class="qty-btn"
                :disabled="item.quantity <= 1"
                @click="changeQuantity(item, item.quantity - 1)"
              >−</button>
              <input
                class="qty-input num"
                type="number"
                min="1"
                :value="item.quantity"
                :aria-label="`${item.name} 数量`"
                @change="onQuantityInput(item, $event)"
              />
              <button
                type="button"
                class="qty-btn"
                :disabled="item.quantity >= 99"
                @click="changeQuantity(item, item.quantity + 1)"
              >+</button>
            </div>
          </div>

          <div class="col-sub">
            <PriceTag :value="Number(item.price) * Number(item.quantity)" size="sm" />
          </div>

          <div class="col-op">
            <button type="button" class="btn-link" @click="removeItem(item)">删除</button>
          </div>
        </article>
      </div>

      <aside class="summary">
        <section class="summary-block">
          <h2 class="summary-title">收货地址</h2>
          <div v-if="!addresses.length" class="summary-empty">
            <p class="faint">还没有收货地址</p>
            <RouterLink to="/profile?tab=address" class="btn btn-sm">去添加</RouterLink>
          </div>
          <ul v-else class="address-list">
            <li v-for="address in addresses" :key="address.id">
              <button
                type="button"
                class="address"
                :class="{ selected: addressId === address.id }"
                :aria-pressed="addressId === address.id"
                @click="addressId = address.id"
              >
                <span class="address-line">
                  <strong>{{ address.receiver }}</strong>
                  <span class="faint">{{ address.phone }}</span>
                </span>
                <span class="address-detail faint">{{ address.detail }}</span>
              </button>
            </li>
          </ul>
        </section>

        <section class="summary-block">
          <h2 class="summary-title">优惠券</h2>
          <select v-model="couponId" class="input">
            <option :value="null">不使用优惠券</option>
            <option v-for="coupon in usableCoupons" :key="coupon.id" :value="coupon.id">
              {{ coupon.name }}（满 {{ coupon.minAmount }} 减 {{ coupon.discountAmount }}）
            </option>
          </select>
          <p v-if="!usableCoupons.length" class="faint summary-hint">
            当前没有可用券，可到个人中心领券。
          </p>
        </section>

        <section class="summary-block summary-total">
          <dl class="totals">
            <div class="total-row">
              <dt>商品合计</dt>
              <dd class="num">¥{{ formatMoney(subtotal) }}</dd>
            </div>
            <div class="total-row">
              <dt>优惠</dt>
              <dd class="num discount">−¥{{ formatMoney(discount) }}</dd>
            </div>
            <div class="total-row total-final">
              <dt>应付</dt>
              <dd><PriceTag :value="payable" size="md" /></dd>
            </div>
          </dl>

          <button
            type="button"
            class="btn btn-primary btn-block"
            :disabled="submitting || !addressId || cartStore.hasUnavailable"
            @click="submit"
          >
            {{ submitting ? '提交中…' : '提交订单' }}
          </button>
          <p v-if="cartStore.hasUnavailable" class="summary-hint warn">
            有不可售的商品，请先删除或调整数量。
          </p>
          <p v-else-if="!addressId" class="summary-hint">请选择收货地址。</p>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PriceTag from '../components/PriceTag.vue'
import { listAddresses, myCoupons } from '../api/user'
import { checkout } from '../api/order'
import { useCartStore } from '../stores/cart'

const router = useRouter()
const cartStore = useCartStore()

const FALLBACK = '/images/product-placeholder.svg'

const addresses = ref([])
const coupons = ref([])
const addressId = ref(null)
const couponId = ref(null)
const submitting = ref(false)

const subtotal = computed(() =>
  cartStore.items.reduce(
    (sum, item) => sum + Number(item.price || 0) * Number(item.quantity || 0),
    0
  )
)

const selectedCoupon = computed(() =>
  usableCoupons.value.find((coupon) => coupon.id === couponId.value)
)

const usableCoupons = computed(() =>
  coupons.value.filter(
    (coupon) =>
      coupon.status === 'UNUSED' &&
      subtotal.value >= Number(coupon.minAmount || 0) &&
      (!coupon.expireTime || new Date(coupon.expireTime) > new Date())
  )
)

const discount = computed(() => {
  if (!selectedCoupon.value) {
    return 0
  }
  return Math.min(Number(selectedCoupon.value.discountAmount || 0), subtotal.value)
})

const payable = computed(() => Math.max(subtotal.value - discount.value, 0))

// 金额变化后券可能不再满足门槛：直接清掉，别让页面显示一个提交时才报错的折扣
watch(usableCoupons, (list) => {
  if (couponId.value && !list.some((coupon) => coupon.id === couponId.value)) {
    couponId.value = null
  }
})

function formatMoney(value) {
  return Number(value || 0).toFixed(2)
}

async function loadMeta() {
  const [addressList, couponList] = await Promise.all([
    listAddresses().catch(() => []),
    myCoupons().catch(() => [])
  ])
  addresses.value = addressList || []
  coupons.value = couponList || []
  const preferred = addresses.value.find((address) => address.isDefault) || addresses.value[0]
  addressId.value = preferred?.id ?? null
}

async function changeQuantity(item, quantity) {
  const next = Math.min(Math.max(Number(quantity) || 1, 1), 99)
  if (next === item.quantity) {
    return
  }
  try {
    await cartStore.updateQuantity(item.id, next)
  } catch (e) {
    // store 已回滚数量，这里只提示
    ElMessage.error('数量修改失败')
  }
}

function onQuantityInput(item, event) {
  changeQuantity(item, event.target.value)
  event.target.value = item.quantity
}

async function removeItem(item) {
  try {
    await ElMessageBox.confirm(`从购物车删除「${item.name}」？`, '删除商品', {
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  await cartStore.remove(item.id)
}

async function submit() {
  if (!addressId.value || submitting.value) {
    return
  }
  submitting.value = true
  try {
    await checkout({
      addressId: addressId.value,
      userCouponId: couponId.value || null
    })
    cartStore.clearLocal()
    ElMessage.success('订单已提交，请尽快完成支付')
    router.push('/orders')
  } catch (e) {
    // 错误提示由请求层统一弹出；这里保持页面状态，用户可以重试
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  cartStore.load(true)
  loadMeta()
})
</script>

<style scoped>
.cart {
  padding-top: var(--space-10);
}

.cart-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  padding-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
}

.cart-title {
  font-size: var(--text-display);
  letter-spacing: -0.03em;
}

.cart-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: var(--space-8);
  padding-top: var(--space-6);
}

.list-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 100px 130px 110px 60px;
  gap: var(--space-3);
  padding: 0 0 var(--space-2);
  border-bottom: var(--rule);
  font-size: var(--text-xs);
  color: var(--color-ink-30);
}

.row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 100px 130px 110px 60px;
  gap: var(--space-3);
  align-items: center;
  padding: var(--space-4) 0;
  border-bottom: var(--rule);
}

.row-main {
  display: flex;
  gap: var(--space-4);
  min-width: 0;
}

.row-media {
  width: 88px;
  height: 66px;
  flex: 0 0 auto;
  background: var(--color-bone);
}

.row-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.row-info {
  min-width: 0;
}

.row-name {
  display: block;
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-name:hover {
  color: var(--color-alert);
}

.row-spec,
.row-shop {
  font-size: var(--text-xs);
  margin-top: 2px;
}

.row-warn {
  margin-left: var(--space-2);
  color: var(--color-alert);
}

.row-bad .row-media img {
  opacity: 0.5;
}

.col-op {
  text-align: right;
}

.qty-stepper {
  display: inline-flex;
  border: var(--rule-strong);
}

.qty-btn {
  width: 28px;
  height: 30px;
  border: 0;
  background: var(--color-paper);
  color: var(--color-ink);
  cursor: pointer;
}

.qty-btn:disabled {
  color: var(--color-ink-30);
  cursor: not-allowed;
}

.qty-input {
  width: 44px;
  height: 30px;
  border: 0;
  border-left: var(--rule);
  border-right: var(--rule);
  text-align: center;
  font: inherit;
  font-family: var(--font-num);
  background: var(--color-paper);
  color: var(--color-ink);
  appearance: textfield;
}

.qty-input::-webkit-outer-spin-button,
.qty-input::-webkit-inner-spin-button {
  appearance: none;
  margin: 0;
}

/* ---------- 结算栏 ---------- */

.summary {
  align-self: start;
  position: sticky;
  top: calc(var(--nav-height) + var(--space-4));
  border: var(--rule);
}

.summary-block {
  padding: var(--space-4);
  border-bottom: var(--rule);
}

.summary-block:last-child {
  border-bottom: 0;
}

.summary-title {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--color-ink-60);
  margin-bottom: var(--space-3);
}

.summary-empty {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  font-size: var(--text-sm);
}

.address-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.address {
  display: flex;
  flex-direction: column;
  gap: 2px;
  width: 100%;
  padding: var(--space-3);
  border: var(--rule);
  background: var(--color-paper);
  text-align: left;
  cursor: pointer;
}

.address.selected {
  border-color: var(--color-ink);
  background: var(--color-bone);
}

.address-line {
  display: flex;
  gap: var(--space-2);
  font-size: var(--text-sm);
}

.address-detail {
  font-size: var(--text-xs);
}

.totals {
  margin: 0 0 var(--space-4);
}

.total-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: var(--space-1) 0;
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.total-row dd {
  margin: 0;
  font-family: var(--font-num);
  color: var(--color-ink);
}

.discount {
  color: var(--color-alert) !important;
}

.total-final {
  margin-top: var(--space-2);
  padding-top: var(--space-3);
  border-top: var(--rule);
  align-items: center;
}

.total-final dt {
  color: var(--color-ink);
  font-weight: var(--weight-medium);
}

.summary-hint {
  margin-top: var(--space-2);
  font-size: var(--text-xs);
}

.summary-hint.warn {
  color: var(--color-alert);
}

@media (max-width: 1000px) {
  .cart-body {
    grid-template-columns: minmax(0, 1fr);
  }

  .summary {
    position: static;
  }
}

@media (max-width: 760px) {
  .list-head {
    display: none;
  }

  .row {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas:
      "main op"
      "qty sub";
    row-gap: var(--space-2);
  }

  .row-main {
    grid-area: main;
  }

  .col-op {
    grid-area: op;
  }

  .col-qty {
    grid-area: qty;
  }

  .col-sub {
    grid-area: sub;
    text-align: right;
  }

  .col-price {
    display: none;
  }
}
</style>
