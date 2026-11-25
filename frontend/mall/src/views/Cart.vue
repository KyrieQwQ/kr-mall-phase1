<template>
  <div class="cart-page container">
    <header class="page-head">
      <div>
        <h1>购物车</h1>
        <p class="page-sub">{{ cartList.length }} 种商品，共 {{ cartStore.count }} 件</p>
      </div>
    </header>

    <el-alert v-if="loadError" type="error" :closable="false" class="load-error">
      <template #title>购物车加载失败：{{ loadError }}</template>
      <el-button size="small" type="primary" plain @click="loadCart">重新加载</el-button>
    </el-alert>

    <el-alert v-if="hasUnavailable" type="warning" :closable="false" class="load-error">
      <template #title>有商品已下架或库存不足，请调整数量或删除后再提交订单</template>
    </el-alert>

    <div v-if="!loading && !loadError && cartList.length === 0" class="empty">
      <p class="empty-title">购物车还是空的</p>
      <p class="empty-hint">挑几件喜欢的商品，结算时会自动按店铺拆单。</p>
      <el-button type="primary" @click="$router.push('/')">去逛逛</el-button>
    </div>

    <div v-else-if="cartList.length > 0" class="cart-layout">
      <div class="cart-main">
        <section class="panel">
          <h2 class="panel-title">商品</h2>
          <ul class="cart-list">
            <li
              v-for="item in cartList"
              :key="item.id"
              class="cart-row"
              :class="{ 'is-invalid': isInvalid(item) }"
            >
              <img
                :src="item.product.imageUrl"
                :alt="item.product.name"
                class="item-img"
                @error="onImgError"
              />
              <div class="item-main">
                <RouterLink :to="`/product/${item.productId}`" class="item-name">
                  {{ item.product.name }}
                </RouterLink>
                <p class="item-shop">{{ item.product.shopName || '平台自营' }}</p>
                <p class="item-unit tabular">¥{{ money(item.product.price) }} / 件</p>
                <p v-if="isInvalid(item)" class="item-invalid">已失效或库存不足，无法结算</p>
              </div>
              <div class="item-qty">
                <el-input-number
                  v-model="item.quantity"
                  :min="1"
                  :max="Math.max(1, Number(item.product.stock || 1))"
                  size="small"
                  :aria-label="`${item.product.name} 数量`"
                  @change="(value) => handleQuantityChange(item, value)"
                />
              </div>
              <div class="item-subtotal tabular">
                ¥{{ money(Number(item.product.price) * Number(item.quantity)) }}
              </div>
              <button
                type="button"
                class="item-remove"
                :aria-label="`删除 ${item.product.name}`"
                @click="handleRemove(item.id)"
              >删除</button>
            </li>
          </ul>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h2 class="panel-title">收货地址</h2>
            <el-button text type="primary" @click="$router.push('/profile')">新增地址</el-button>
          </div>

          <p v-if="addresses.length === 0" class="panel-hint">
            还没有收货地址，先去个人中心添加一个。
          </p>
          <div v-else class="address-list" role="radiogroup" aria-label="选择收货地址">
            <label
              v-for="address in addresses"
              :key="address.id"
              class="address-option"
              :class="{ 'is-selected': selectedAddressId === address.id }"
            >
              <input
                v-model="selectedAddressId"
                type="radio"
                name="cart-address"
                :value="address.id"
                class="address-radio"
              />
              <span class="address-body">
                <span class="address-line">
                  <strong>{{ address.receiver }}</strong>
                  <span class="address-phone tabular">{{ maskPhone(address.phone) }}</span>
                  <span v-if="address.isDefault" class="badge">默认</span>
                </span>
                <span class="address-detail">{{ address.detail }}</span>
              </span>
            </label>
          </div>
        </section>

        <section class="panel">
          <h2 class="panel-title">优惠券</h2>
          <el-select
            v-model="selectedCouponId"
            class="coupon-select"
            placeholder="不使用优惠券"
            clearable
            aria-label="选择优惠券"
          >
            <el-option
              v-for="coupon in myCoupons"
              :key="coupon.id"
              :value="coupon.id"
              :disabled="Number(totalPrice) < Number(coupon.minAmount)"
              :label="couponLabel(coupon)"
            />
          </el-select>
          <p v-if="myCoupons.length === 0" class="panel-hint">
            暂无可用优惠券，
            <RouterLink to="/profile?tab=coupon" class="inline-link">去领券中心看看</RouterLink>
          </p>
          <p v-else-if="currentCoupon && discountAmount <= 0" class="panel-hint">
            当前金额还未达到门槛，暂不能使用这张券。
          </p>
        </section>
      </div>

      <aside class="summary" aria-label="结算摘要">
        <h2 class="summary-title">结算</h2>
        <div class="summary-details">
          <div class="sum-row">
            <span>商品总价</span>
            <span class="tabular">¥{{ totalPrice }}</span>
          </div>
          <div v-if="discountAmount > 0" class="sum-row is-discount">
            <span>优惠</span>
            <span class="tabular">- ¥{{ discountAmount.toFixed(2) }}</span>
          </div>
          <div class="sum-total">
            <span>应付</span>
            <strong class="tabular"><span class="currency">¥</span>{{ finalPrice }}</strong>
          </div>
        </div>
        <el-button
          type="primary"
          size="large"
          class="checkout-btn"
          :loading="checkingOut"
          :disabled="hasUnavailable || !selectedAddressId"
          @click="handleCheckout"
        >提交订单</el-button>
        <p class="summary-hint">提交后按店铺拆单，库存立即预占。</p>
      </aside>
    </div>
  </div>
</template>

<script setup>
/**
 * 购物车页（收银台布局）。
 * 商品行展示店铺名，左侧明细与地址/优惠券，右侧固定结算摘要；
 * 业务逻辑与结算接口保持不变，金额以服务端重算为准。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useCartStore } from '../stores/cart'
import * as orderApi from '../api/order'
import * as userApi from '../api/user'
import { money, onImageError } from '../utils/format'

const router = useRouter()
const cartStore = useCartStore()

const cartList = computed(() => cartStore.items)
const loading = computed(() => cartStore.loading)
const hasUnavailable = computed(() => cartStore.hasUnavailable)

const checkingOut = ref(false)
const loadError = ref('')

const addresses = ref([])
const myCoupons = ref([])
const selectedAddressId = ref(null)
const selectedCouponId = ref(null)

const onImgError = onImageError

const loadCart = async () => {
  loadError.value = ''
  try {
    await cartStore.load(true)
  } catch (e) {
    loadError.value = e?.message || '网络异常'
  }
}

const loadCheckoutOptions = async () => {
  try {
    const [loadedAddresses, loadedCoupons] = await Promise.all([
      userApi.listAddresses(),
      userApi.myCoupons()
    ])
    addresses.value = loadedAddresses || []
    myCoupons.value = loadedCoupons || []
    if (addresses.value.length > 0 && !selectedAddressId.value) {
      selectedAddressId.value = addresses.value[0].id
    }
  } catch (e) {
    /* 拦截器已提示 */
  }
}

onMounted(() => Promise.all([loadCart(), loadCheckoutOptions()]))

const totalPrice = computed(() => cartStore.totalPrice.toFixed(2))

const currentCoupon = computed(() => {
  if (!selectedCouponId.value) return null
  return myCoupons.value.find((coupon) => coupon.id === selectedCouponId.value)
})

const discountAmount = computed(() => {
  if (!currentCoupon.value) return 0
  const total = Number(totalPrice.value)
  if (total >= Number(currentCoupon.value.minAmount || 0)) {
    return Number(currentCoupon.value.discountAmount || 0)
  }
  return 0
})

const finalPrice = computed(() =>
  Math.max(0, Number(totalPrice.value) - discountAmount.value).toFixed(2)
)

const isInvalid = (item) =>
  !item.product?.available || Number(item.quantity) > Number(item.product?.stock || 0)

const maskPhone = (phone) => {
  const text = String(phone || '')
  return /^1\d{10}$/.test(text) ? text.replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2') : text
}

const couponLabel = (coupon) => {
  const threshold = Number(coupon.minAmount || 0).toFixed(0)
  const discount = Number(coupon.discountAmount || 0).toFixed(0)
  const name = coupon.couponName || '优惠券'
  return `满 ${threshold} 减 ${discount} · ${name}`
}

const handleRemove = async (id) => {
  try {
    await cartStore.remove(id)
    ElMessage.success('已删除')
  } catch (e) {
    /* 拦截器已提示 */
  }
}

const handleQuantityChange = async (item, value) => {
  const quantity = Number(value)
  if (!Number.isInteger(quantity) || quantity < 1) return
  try {
    await cartStore.updateQuantity(item.id, quantity)
  } catch (e) {
    await loadCart()
  }
}

const handleCheckout = async () => {
  if (!selectedAddressId.value) {
    ElMessage.warning('请先选择收货地址')
    return
  }
  if (hasUnavailable.value) {
    ElMessage.warning('请先处理失效商品')
    return
  }
  checkingOut.value = true
  try {
    const result = await orderApi.checkout({
      addressId: selectedAddressId.value,
      userCouponId: selectedCouponId.value
    })
    const orderCount = result?.orders?.length || 1
    ElMessage.success(`下单成功，共生成 ${orderCount} 笔订单，请在订单页完成支付`)
    cartStore.clearLocal()
    router.push('/orders')
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    checkingOut.value = false
  }
}
</script>

<style scoped>
.cart-page {
  padding: var(--space-10) 0 var(--space-16);
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-6);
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

.load-error {
  margin-bottom: var(--space-5);
}

.cart-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: var(--space-6);
  align-items: start;
}

.cart-main {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
  min-width: 0;
}

.panel {
  padding: var(--space-5) var(--space-6);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.panel-title {
  font-size: 1rem;
  font-weight: 650;
}

.panel-hint {
  margin-top: var(--space-3);
  font-size: 13px;
  color: var(--color-text-muted);
}

.inline-link {
  color: var(--color-primary-ink);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.cart-list {
  margin: var(--space-3) 0 0;
  padding: 0;
  list-style: none;
}

.cart-row {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr) auto auto auto;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--color-border);
}

.cart-row:last-child {
  border-bottom: none;
}

.cart-row.is-invalid {
  background: var(--color-warning-soft);
  border-radius: var(--radius-sm);
  padding-inline: var(--space-3);
  margin-inline: calc(var(--space-3) * -1);
}

.item-img {
  width: 76px;
  height: 76px;
  border-radius: var(--radius-sm);
  object-fit: cover;
  background: var(--color-surface-muted);
}

.item-main {
  min-width: 0;
}

.item-name {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text);
}

.item-name:hover {
  color: var(--color-primary-ink);
}

.item-shop {
  margin-top: 4px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.item-unit {
  margin-top: 4px;
  font-size: 13px;
  color: var(--color-text-secondary);
}

.item-invalid {
  margin-top: 4px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-warning);
}

.item-qty {
  justify-self: end;
}

.item-subtotal {
  min-width: 88px;
  text-align: right;
  font-size: 15px;
  font-weight: 650;
}

.item-remove {
  padding: 4px 0;
  border: none;
  background: transparent;
  color: var(--color-text-muted);
  font-size: 13px;
  cursor: pointer;
  transition: color var(--duration-base) var(--ease-standard);
}

.item-remove:hover {
  color: var(--color-danger);
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.address-option {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: border-color var(--duration-base) var(--ease-standard),
    background-color var(--duration-base) var(--ease-standard);
}

.address-option:hover {
  border-color: var(--color-border-strong);
}

.address-option.is-selected {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}

.address-radio {
  margin-top: 3px;
  accent-color: var(--color-primary);
}

.address-body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.address-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-2);
  font-size: 14px;
}

.address-phone {
  color: var(--color-text-secondary);
}

.address-detail {
  font-size: 13px;
  color: var(--color-text-muted);
  line-height: 1.5;
}

.badge {
  padding: 1px 8px;
  border-radius: var(--radius-pill);
  background: var(--color-success-soft);
  color: var(--color-success);
  font-size: 11px;
  font-weight: 600;
}

.coupon-select {
  width: 100%;
  margin-top: var(--space-4);
}

.summary {
  position: sticky;
  top: calc(var(--nav-height) + var(--space-5));
  padding: var(--space-5) var(--space-5) var(--space-6);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.summary-title {
  font-size: 1rem;
  font-weight: 650;
}

.summary-details {
  margin-top: var(--space-4);
}

.sum-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-2) 0;
  font-size: 14px;
  color: var(--color-text-secondary);
}

.sum-row.is-discount {
  color: var(--color-success);
}

.sum-total {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-4);
  margin-top: var(--space-3);
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border);
  font-size: 14px;
  color: var(--color-text-secondary);
}

.sum-total strong {
  font-size: 1.75rem;
  font-weight: 800;
  color: var(--color-text);
}

.sum-total .currency {
  margin-right: 2px;
  font-size: 0.9rem;
  color: var(--color-primary-ink);
}

.checkout-btn {
  width: 100%;
  margin-top: var(--space-5);
  min-height: 44px;
}

.summary-hint {
  margin-top: var(--space-3);
  font-size: 12px;
  color: var(--color-text-muted);
  line-height: 1.5;
}

.empty {
  padding: var(--space-16) var(--space-6);
  text-align: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
}

.empty-title {
  font-size: 1.15rem;
  font-weight: 700;
}

.empty-hint {
  margin: var(--space-2) 0 var(--space-5);
  font-size: 14px;
  color: var(--color-text-muted);
}

@media (max-width: 900px) {
  .cart-layout {
    grid-template-columns: 1fr;
  }

  .summary {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    top: auto;
    z-index: 50;
    display: flex;
    align-items: center;
    gap: var(--space-4);
    padding: var(--space-3) var(--space-4) calc(var(--space-3) + env(safe-area-inset-bottom));
    border-radius: 0;
    border-left: none;
    border-right: none;
    border-bottom: none;
    background: color-mix(in srgb, var(--color-surface) 92%, transparent);
    backdrop-filter: blur(12px);
    -webkit-backdrop-filter: blur(12px);
    box-shadow: 0 -8px 24px rgba(16, 24, 40, 0.08);
  }

  .summary-title,
  .summary-hint {
    display: none;
  }

  .summary-details {
    margin: 0;
    flex: 1;
    min-width: 0;
  }

  .sum-row {
    display: none;
  }

  .sum-total {
    margin: 0;
    padding: 0;
    border: none;
  }

  .sum-total strong {
    font-size: 1.35rem;
  }

  .checkout-btn {
    width: auto;
    min-width: 140px;
    margin-top: 0;
  }

  .cart-page {
    padding-bottom: calc(var(--space-10) + 88px);
  }
}

@media (max-width: 640px) {
  .cart-page {
    padding-top: var(--space-6);
  }

  .panel {
    padding: var(--space-4);
    border-radius: var(--radius-md);
  }

  .cart-row {
    grid-template-columns: 64px minmax(0, 1fr) auto;
    grid-template-areas:
      'img main remove'
      'img qty subtotal';
    row-gap: var(--space-2);
  }

  .item-img {
    grid-area: img;
    width: 64px;
    height: 64px;
  }

  .item-main {
    grid-area: main;
  }

  .item-qty {
    grid-area: qty;
    justify-self: start;
  }

  .item-subtotal {
    grid-area: subtotal;
    min-width: 0;
  }

  .item-remove {
    grid-area: remove;
    justify-self: end;
    align-self: start;
  }
}
</style>
