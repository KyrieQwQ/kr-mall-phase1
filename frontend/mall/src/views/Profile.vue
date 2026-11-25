<template>
  <div class="profile-page container">
    <header class="page-head">
      <h1>个人中心</h1>
      <p class="page-sub">管理收货地址，领取优惠券。</p>
    </header>

    <div class="profile-layout">
      <aside class="identity" aria-label="账户信息">
        <div class="avatar" aria-hidden="true">{{ initial }}</div>
        <p class="identity-name">{{ userStore.nickname || 'KR 用户' }}</p>
        <span class="role-badge">{{ roleText }}</span>
        <dl class="identity-stats">
          <div>
            <dt>收货地址</dt>
            <dd class="tabular">{{ addresses.length }}</dd>
          </div>
          <div>
            <dt>可领券</dt>
            <dd class="tabular">{{ claimableCount }}</dd>
          </div>
        </dl>
      </aside>

      <section class="content">
        <div class="tabs" role="tablist" aria-label="个人中心分栏">
          <button
            v-for="tab in TABS"
            :key="tab.value"
            type="button"
            role="tab"
            class="tab-chip"
            :class="{ active: activeTab === tab.value }"
            :aria-selected="activeTab === tab.value"
            :aria-controls="`panel-${tab.value}`"
            @click="activeTab = tab.value"
          >{{ tab.label }}</button>
        </div>

        <div
          v-if="activeTab === 'address'"
          id="panel-address"
          class="panel"
          role="tabpanel"
          aria-labelledby="tab-address"
        >
          <div class="panel-head">
            <div>
              <h2>收货地址</h2>
              <p class="panel-hint">默认地址会优先用于结算。</p>
            </div>
            <el-button type="primary" plain @click="showAddressDialog">新增地址</el-button>
          </div>

          <p v-if="addresses.length === 0" class="empty-hint">
            还没有收货地址，新增一个就可以下单了。
          </p>
          <ul v-else class="address-list">
            <li v-for="address in addresses" :key="address.id" class="address-row">
              <div class="address-main">
                <p class="address-line">
                  <strong>{{ address.receiver }}</strong>
                  <span class="address-phone tabular">{{ maskPhone(address.phone) }}</span>
                  <span v-if="address.isDefault" class="badge">默认</span>
                </p>
                <p class="address-detail">{{ address.detail }}</p>
              </div>
            </li>
          </ul>
        </div>

        <div
          v-else
          id="panel-coupon"
          class="panel"
          role="tabpanel"
          aria-labelledby="tab-coupon"
        >
          <div class="panel-head">
            <div>
              <h2>领券中心</h2>
              <p class="panel-hint">每张券每人限领一次，领取后 30 天内有效。</p>
            </div>
          </div>

          <p v-if="coupons.length === 0" class="empty-hint">暂时没有可领取的优惠券。</p>
          <ul v-else class="ticket-list">
            <li
              v-for="(coupon, index) in coupons"
              :key="coupon.id"
              class="ticket"
              :class="{ 'is-claimed': coupon.claimed, 'is-soldout': coupon.soldOut }"
              :style="{ animationDelay: `${Math.min(index, 8) * 40}ms` }"
            >
              <div class="ticket-value">
                <span class="ticket-yen">¥</span>
                <strong class="tabular">{{ Number(coupon.discountAmount || 0).toFixed(0) }}</strong>
                <span class="ticket-threshold">满 {{ Number(coupon.minAmount || 0).toFixed(0) }} 可用</span>
              </div>
              <div class="ticket-main">
                <h3 class="ticket-name">{{ coupon.name }}</h3>
                <p class="ticket-stock tabular">剩余 {{ coupon.remainCount ?? 0 }} 张</p>
                <el-button
                  size="small"
                  :type="coupon.claimed || coupon.soldOut ? 'default' : 'primary'"
                  :disabled="coupon.claimed || coupon.soldOut"
                  :loading="claimingId === coupon.id"
                  @click="claim(coupon.id)"
                >{{ couponButtonText(coupon) }}</el-button>
              </div>
            </li>
          </ul>
        </div>
      </section>
    </div>

    <el-dialog v-model="dialogVisible" title="新增地址" width="420px">
      <el-form :model="addressForm" label-width="80px">
        <el-form-item label="收货人">
          <el-input v-model="addressForm.receiver" placeholder="姓名" maxlength="50" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="addressForm.phone" placeholder="11 位手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="详细地址">
          <el-input
            v-model="addressForm.detail"
            type="textarea"
            :rows="2"
            maxlength="500"
            placeholder="省市区 + 门牌号"
          />
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="addressForm.isDefault" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAddress">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 个人中心：身份卡 + 收货地址 + 领券中心。
 * 领券按钮状态完全来自后端 claimed / soldOut，刷新后仍然正确。
 * tab 可由 /profile?tab=coupon 指定，购物车的「去领券中心」依赖这个参数。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as userApi from '../api/user'
import { useUserStore } from '../stores/user'

const TABS = [
  { value: 'address', label: '收货地址' },
  { value: 'coupon', label: '领券中心' }
]

const route = useRoute()
const userStore = useUserStore()

const initialTab = route.query.tab === 'coupon' ? 'coupon' : 'address'
const activeTab = ref(initialTab)

const addresses = ref([])
const coupons = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const claimingId = ref(null)
const addressForm = ref({ isDefault: false })

const initial = computed(() => (userStore.nickname || 'KR').slice(0, 1).toUpperCase())
const roleText = computed(() => {
  if (userStore.isAdmin) return '平台管理员'
  if (userStore.isMerchant) return '商家'
  return '普通买家'
})
const claimableCount = computed(() =>
  coupons.value.filter((coupon) => !coupon.claimed && !coupon.soldOut).length
)

watch(
  () => route.query.tab,
  (tab) => {
    if (tab === 'coupon' || tab === 'address') activeTab.value = tab
  }
)

const loadData = async () => {
  try {
    const [loadedAddresses, loadedCoupons] = await Promise.all([
      userApi.listAddresses(),
      userApi.couponCenter()
    ])
    addresses.value = loadedAddresses || []
    coupons.value = loadedCoupons || []
  } catch (e) {
    /* 拦截器已提示 */
  }
}

onMounted(loadData)

const showAddressDialog = () => {
  addressForm.value = { receiver: '', phone: '', detail: '', isDefault: false }
  dialogVisible.value = true
}

const saveAddress = async () => {
  if (!addressForm.value.receiver || !addressForm.value.detail) {
    ElMessage.warning('请填写收货人姓名和详细地址')
    return
  }
  if (!/^1[3-9]\d{9}$/.test(addressForm.value.phone || '')) {
    ElMessage.warning('请输入正确的 11 位手机号')
    return
  }
  saving.value = true
  try {
    await userApi.addAddress(addressForm.value)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await loadData()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    saving.value = false
  }
}

const claim = async (couponId) => {
  claimingId.value = couponId
  try {
    await userApi.claimCoupon(couponId)
    ElMessage.success('领取成功')
    await loadData()
  } catch (e) {
    /* 拦截器已提示；并发场景下后端仍是唯一权威 */
  } finally {
    claimingId.value = null
  }
}

const maskPhone = (phone) => {
  const text = String(phone || '')
  return /^1\d{10}$/.test(text) ? text.replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2') : text
}

const couponButtonText = (coupon) => {
  if (coupon.claimed) return '已领取'
  if (coupon.soldOut) return '已抢光'
  return '立即领取'
}
</script>

<style scoped>
.profile-page {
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

.profile-layout {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: var(--space-6);
  align-items: start;
  margin-top: var(--space-6);
}

.identity {
  padding: var(--space-6) var(--space-5);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  text-align: center;
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: var(--gradient-brand);
  color: var(--color-on-primary);
  font-size: 1.5rem;
  font-weight: 700;
}

.identity-name {
  margin-top: var(--space-3);
  font-size: 1.05rem;
  font-weight: 700;
}

.role-badge {
  display: inline-block;
  margin-top: var(--space-2);
  padding: 2px 10px;
  border-radius: var(--radius-pill);
  background: var(--color-primary-soft);
  color: var(--color-primary-ink);
  font-size: 12px;
  font-weight: 600;
}

.identity-stats {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-3);
  margin: var(--space-5) 0 0;
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border);
}

.identity-stats dt {
  font-size: 12px;
  color: var(--color-text-muted);
}

.identity-stats dd {
  margin: 4px 0 0;
  font-size: 1.25rem;
  font-weight: 750;
}

.content {
  min-width: 0;
}

.tabs {
  display: flex;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.tab-chip {
  min-height: 38px;
  padding: 0 var(--space-5);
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

.tab-chip:hover {
  border-color: var(--color-primary);
  color: var(--color-primary-ink);
}

.tab-chip.active {
  background: var(--color-primary);
  border-color: var(--color-primary);
  color: var(--color-on-primary);
}

.panel {
  padding: var(--space-6);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  animation: rise-in var(--duration-slow) var(--ease-standard) both;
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

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
}

.panel-head h2 {
  font-size: 1.05rem;
  font-weight: 650;
}

.panel-hint {
  margin-top: var(--space-1);
  font-size: 13px;
  color: var(--color-text-muted);
}

.empty-hint {
  margin-top: var(--space-5);
  font-size: 14px;
  color: var(--color-text-muted);
}

.address-list,
.ticket-list {
  margin: var(--space-4) 0 0;
  padding: 0;
  list-style: none;
}

.address-row {
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--color-border);
}

.address-row:last-child {
  border-bottom: none;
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
  margin-top: 4px;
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

.ticket-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: var(--space-4);
}

.ticket {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr);
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  animation: rise-in var(--duration-slow) var(--ease-standard) both;
}

.ticket-value {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  padding: var(--space-4) var(--space-3);
  background: var(--color-primary-soft);
  color: var(--color-primary-ink);
  border-right: 1px dashed var(--color-border-strong);
}

.ticket-yen {
  font-size: 12px;
  font-weight: 700;
}

.ticket-value strong {
  font-size: 2rem;
  font-weight: 800;
  line-height: 1;
}

.ticket-threshold {
  font-size: 11px;
  color: var(--color-text-secondary);
}

.ticket-main {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-4);
}

.ticket-name {
  font-size: 14px;
  font-weight: 650;
}

.ticket-stock {
  font-size: 12px;
  color: var(--color-text-muted);
}

.ticket-main .el-button {
  margin-top: auto;
}

.ticket.is-claimed,
.ticket.is-soldout {
  opacity: 0.72;
}

.ticket.is-claimed .ticket-value,
.ticket.is-soldout .ticket-value {
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
}

@media (prefers-reduced-motion: reduce) {
  .panel,
  .ticket {
    animation: none;
  }
}

@media (max-width: 900px) {
  .profile-layout {
    grid-template-columns: 1fr;
  }

  .identity {
    display: flex;
    align-items: center;
    gap: var(--space-4);
    text-align: left;
  }

  .avatar {
    flex: none;
    width: 52px;
    height: 52px;
    font-size: 1.25rem;
  }

  .identity-name {
    margin: 0;
  }

  .role-badge {
    margin-left: auto;
  }

  .identity-stats {
    display: none;
  }
}

@media (max-width: 640px) {
  .profile-page {
    padding-top: var(--space-6);
  }

  .panel {
    padding: var(--space-4);
  }

  .ticket-list {
    grid-template-columns: 1fr;
  }

  .panel-head {
    flex-direction: column;
  }
}
</style>
