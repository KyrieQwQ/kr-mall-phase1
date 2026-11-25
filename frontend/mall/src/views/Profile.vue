<template>
  <div class="profile container">
    <header class="profile-head">
      <div>
        <p class="faint">个人中心</p>
        <h1 class="profile-name">{{ userStore.nickname || 'KR 用户' }}</h1>
      </div>
      <nav class="tabs" aria-label="个人中心分区">
        <button
          v-for="tab in tabs"
          :key="tab.value"
          type="button"
          class="tab"
          :class="{ active: currentTab === tab.value }"
          :aria-pressed="currentTab === tab.value"
          @click="switchTab(tab.value)"
        >
          {{ tab.label }}
        </button>
      </nav>
    </header>

    <!-- 地址 -->
    <section v-if="currentTab === 'address'" class="panel">
      <div class="panel-head">
        <h2 class="panel-title">收货地址</h2>
        <button type="button" class="btn btn-sm" @click="startCreate">
          {{ editing ? '取消新增' : '新增地址' }}
        </button>
      </div>

      <form v-if="editing" class="address-form" @submit.prevent="saveAddress">
        <div class="form-row">
          <label class="field">
            <span class="field-label">收货人</span>
            <input v-model="form.receiver" class="input" maxlength="50" required />
          </label>
          <label class="field">
            <span class="field-label">手机号</span>
            <input
              v-model="form.phone"
              class="input"
              maxlength="11"
              inputmode="numeric"
              pattern="1[3-9]\d{9}"
              required
            />
          </label>
        </div>
        <label class="field">
          <span class="field-label">详细地址</span>
          <input v-model="form.detail" class="input" maxlength="500" required />
        </label>
        <label class="checkline">
          <input v-model="form.isDefault" type="checkbox" />
          <span>设为默认地址</span>
        </label>
        <div class="form-actions">
          <button type="submit" class="btn btn-primary btn-sm" :disabled="saving">
            {{ saving ? '保存中…' : '保存' }}
          </button>
          <button type="button" class="btn btn-sm" @click="cancelEdit">取消</button>
        </div>
      </form>

      <ul v-if="addresses.length" class="address-grid">
        <li v-for="address in addresses" :key="address.id" class="address-card">
          <p class="address-top">
            <strong>{{ address.receiver }}</strong>
            <span class="faint">{{ address.phone }}</span>
            <span v-if="address.isDefault" class="chip chip-tag">默认</span>
          </p>
          <p class="address-detail">{{ address.detail }}</p>
          <div class="address-ops">
            <button type="button" class="btn-link" @click="startEdit(address)">编辑</button>
            <button type="button" class="btn-link" @click="removeAddress(address)">删除</button>
          </div>
        </li>
      </ul>
      <p v-else class="faint panel-empty">还没有收货地址，先添加一个。</p>
    </section>

    <!-- 优惠券 -->
    <section v-else-if="currentTab === 'coupon'" class="panel">
      <div class="panel-head">
        <h2 class="panel-title">我的优惠券</h2>
      </div>
      <ul v-if="myCouponList.length" class="coupon-grid">
        <li v-for="coupon in myCouponList" :key="coupon.id" class="coupon">
          <div class="coupon-amount num">
            <span class="coupon-cur">¥</span>{{ formatMoney(coupon.discountAmount) }}
          </div>
          <p class="coupon-name">{{ coupon.couponName || '优惠券' }}</p>
          <p class="coupon-rule faint">满 {{ formatMoney(coupon.minAmount) }} 可用</p>
          <p class="coupon-state faint">
            {{ coupon.status === 'USED' ? '已使用' : coupon.status === 'EXPIRED' ? '已过期' : '未使用' }}
            <span v-if="coupon.expireTime"> · 至 {{ formatDate(coupon.expireTime) }}</span>
          </p>
        </li>
      </ul>
      <p v-else class="faint panel-empty">还没有优惠券，去领券中心看看。</p>

      <div class="panel-head panel-head-sub">
        <h2 class="panel-title">领券中心</h2>
      </div>
      <ul v-if="centerList.length" class="coupon-grid">
        <li
          v-for="coupon in centerList"
          :key="coupon.id"
          class="coupon"
          :class="{ 'coupon-out': coupon.claimed || coupon.soldOut }"
        >
          <div class="coupon-amount num">
            <span class="coupon-cur">¥</span>{{ formatMoney(coupon.discountAmount) }}
          </div>
          <p class="coupon-name">{{ coupon.name }}</p>
          <p class="coupon-rule faint">满 {{ formatMoney(coupon.minAmount) }} 可用</p>
          <button
            type="button"
            class="btn btn-sm claim"
            :disabled="coupon.claimed || coupon.soldOut"
            @click="claim(coupon)"
          >
            {{ coupon.claimed ? '已领取' : coupon.soldOut ? '已抢光' : '领取' }}
          </button>
        </li>
      </ul>
      <p v-else class="faint panel-empty">暂时没有可领的券。</p>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addAddress,
  claimCoupon,
  couponCenter,
  deleteAddress,
  listAddresses,
  myCoupons,
  updateAddress
} from '../api/user'
import { useUserStore } from '../stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const tabs = [
  { value: 'address', label: '收货地址' },
  { value: 'coupon', label: '优惠券' }
]

const currentTab = ref(route.query.tab === 'coupon' ? 'coupon' : 'address')

const addresses = ref([])
const myCouponList = ref([])
const centerList = ref([])

const editing = ref(false)
const saving = ref(false)
const editingId = ref(null)
const form = ref({ receiver: '', phone: '', detail: '', isDefault: false })

const emptyForm = () => ({ receiver: '', phone: '', detail: '', isDefault: false })

function switchTab(value) {
  currentTab.value = value
  router.replace({ query: value === 'address' ? {} : { tab: value } })
}

async function loadAddresses() {
  addresses.value = (await listAddresses().catch(() => [])) || []
}

async function loadCoupons() {
  const [mine, center] = await Promise.all([
    myCoupons().catch(() => []),
    couponCenter().catch(() => [])
  ])
  myCouponList.value = mine || []
  centerList.value = center || []
}

function startCreate() {
  editing.value = !editing.value
  editingId.value = null
  form.value = emptyForm()
}

function startEdit(address) {
  editing.value = true
  editingId.value = address.id
  form.value = {
    receiver: address.receiver || '',
    phone: address.phone || '',
    detail: address.detail || '',
    isDefault: Boolean(address.isDefault)
  }
}

function cancelEdit() {
  editing.value = false
  editingId.value = null
  form.value = emptyForm()
}

async function saveAddress() {
  saving.value = true
  try {
    const payload = { ...form.value }
    if (editingId.value) {
      await updateAddress(editingId.value, payload)
    } else {
      await addAddress(payload)
    }
    ElMessage.success('地址已保存')
    cancelEdit()
    await loadAddresses()
  } finally {
    saving.value = false
  }
}

async function removeAddress(address) {
  try {
    await ElMessageBox.confirm(`删除「${address.receiver}」的地址？`, '删除地址', {
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  await deleteAddress(address.id)
  ElMessage.success('地址已删除')
  await loadAddresses()
}

async function claim(coupon) {
  await claimCoupon(coupon.id)
  ElMessage.success('领取成功')
  await loadCoupons()
}

function formatMoney(value) {
  return Number(value || 0).toFixed(0)
}

function formatDate(raw) {
  if (!raw) {
    return ''
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return String(raw)
  }
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

onMounted(() => {
  loadAddresses()
  loadCoupons()
})
</script>

<style scoped>
.profile {
  padding-top: var(--space-10);
}

.profile-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-6);
  padding-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
  flex-wrap: wrap;
}

.profile-name {
  font-size: var(--text-display);
  letter-spacing: -0.03em;
}

.tabs {
  display: flex;
  gap: var(--space-5);
}

.tab {
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-ink-60);
  font-size: var(--text-sm);
  cursor: pointer;
}

.tab.active {
  color: var(--color-ink);
  font-weight: var(--weight-bold);
}

.panel {
  padding-top: var(--space-6);
  max-width: 900px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: var(--space-3);
  border-bottom: var(--rule);
  margin-bottom: var(--space-4);
}

.panel-head-sub {
  margin-top: var(--space-10);
}

.panel-title {
  font-size: var(--text-lg);
}

.panel-empty {
  padding: var(--space-6) 0;
  font-size: var(--text-sm);
}

.address-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  padding: var(--space-5);
  border: var(--rule);
  background: var(--color-bone);
  margin-bottom: var(--space-5);
}

.form-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
}

.checkline {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--text-sm);
}

.form-actions {
  display: flex;
  gap: var(--space-2);
}

.address-grid {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
}

.address-card {
  padding: var(--space-4);
  border: var(--rule);
}

.address-top {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--text-sm);
}

.address-detail {
  margin-top: var(--space-2);
  font-size: var(--text-sm);
  color: var(--color-ink-60);
}

.address-ops {
  display: flex;
  gap: var(--space-4);
  margin-top: var(--space-3);
  font-size: var(--text-xs);
}

.coupon-grid {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1px;
  background: var(--color-rule);
  border: var(--rule);
}

.coupon {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-4);
  background: var(--color-paper);
}

.coupon-out {
  color: var(--color-ink-30);
}

.coupon-amount {
  font-size: 30px;
  font-weight: var(--weight-bold);
  color: var(--color-alert);
  line-height: 1.1;
}

.coupon-out .coupon-amount {
  color: var(--color-ink-30);
}

.coupon-cur {
  font-size: 15px;
  margin-right: 2px;
}

.coupon-name {
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
}

.coupon-rule,
.coupon-state {
  font-size: var(--text-xs);
}

.claim {
  margin-top: var(--space-3);
  align-self: flex-start;
}

@media (max-width: 860px) {
  .address-grid,
  .coupon-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .address-grid,
  .coupon-grid,
  .form-row {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
