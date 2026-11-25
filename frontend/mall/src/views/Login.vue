<template>
  <div class="login-page">
    <div class="login-shell">
      <aside class="brand-panel">
        <div class="brand-top" v-motion="reveal(0)">
          <img src="/images/brand-logo.png" alt="KR商城" class="brand-lockup" width="176" height="146" />
        </div>

        <div class="brand-copy" v-motion="reveal(1)">
          <h1>好物，<br />触手可及。</h1>
          <p>多商户精选商品，一次结算，快速送达。</p>
        </div>

        <ul class="brand-points" v-motion="reveal(2)">
          <li>多商户精选</li>
          <li>安全支付</li>
          <li>快速入驻</li>
        </ul>
      </aside>

      <section class="form-panel">
        <header class="form-head" v-motion="reveal(1)">
          <h2>{{ isRegister ? '创建账号' : '欢迎回来' }}</h2>
          <p class="form-hint">{{ isRegister ? '注册成功后将自动登录' : '登录以继续购物' }}</p>
        </header>

        <div class="segmented" role="group" aria-label="登录或注册">
          <span class="segmented-indicator" :class="{ right: isRegister }" aria-hidden="true"></span>
          <button
            type="button"
            class="segmented-btn"
            :class="{ active: !isRegister }"
            :aria-pressed="!isRegister"
            @click="isRegister = false"
          >登录</button>
          <button
            type="button"
            class="segmented-btn"
            :class="{ active: isRegister }"
            :aria-pressed="isRegister"
            @click="isRegister = true"
          >注册</button>
        </div>

        <form class="login-form" novalidate @submit.prevent="handleSubmit">
          <div class="field">
            <label for="login-username">用户名</label>
            <el-input
              id="login-username"
              v-model="form.username"
              size="large"
              autocomplete="username"
              placeholder="请输入用户名"
            />
          </div>

          <div class="field">
            <label for="login-password">密码</label>
            <el-input
              id="login-password"
              v-model="form.password"
              type="password"
              size="large"
              show-password
              :autocomplete="isRegister ? 'new-password' : 'current-password'"
              placeholder="请输入密码"
              @keyup.enter="handleSubmit"
            />
            <p v-if="isRegister" class="field-hint">至少 8 位，需同时包含字母和数字</p>
          </div>

          <Transition name="reveal">
            <fieldset v-if="isRegister" class="role-field">
              <legend>注册身份</legend>
              <el-radio-group v-model="form.role" class="role-group">
                <el-radio-button value="USER">普通买家</el-radio-button>
                <el-radio-button value="MERCHANT">商家入驻</el-radio-button>
              </el-radio-group>
            </fieldset>
          </Transition>

          <el-button
            native-type="submit"
            type="primary"
            size="large"
            class="submit-btn"
            :loading="loading"
            :aria-busy="loading"
          >
            {{ isRegister ? '注册并登录' : '登录' }}
          </el-button>
        </form>

        <div v-if="demoAccounts.length" class="dev-accounts">
          <p>开发环境测试账号</p>
          <div class="dev-tags">
            <button
              v-for="account in demoAccounts"
              :key="account.username"
              type="button"
              class="dev-tag"
              @click="fill(account.username, account.password)"
            >{{ account.label }}</button>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
/**
 * 登录 / 注册页。
 * 业务逻辑与原实现一致：注册后统一登录，按 redirect / 角色分流。
 * 快捷填充仅开发环境可见，口令来自 .env.development.local。
 */
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useReducedMotion } from '@vueuse/motion'
import * as authApi from '../api/auth'
import { useUserStore } from '../stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const reducedMotion = useReducedMotion()

const isRegister = ref(false)
const loading = ref(false)
const form = reactive({ username: '', password: '', role: 'USER' })

/**
 * 仅开发环境：生产构建时 import.meta.env.DEV 被替换为 false，
 * 整段数组由 esbuild DCE 删除，产物中不会出现演示口令。
 */
const demoAccounts = import.meta.env.DEV
  ? [
      { label: '管理员', username: 'admin', password: import.meta.env.VITE_DEMO_ADMIN_PASSWORD },
      { label: '商家', username: 'merchant', password: import.meta.env.VITE_DEMO_MERCHANT_PASSWORD }
    ].filter((a) => a.password)
  : []

/** 入场动效：reduced-motion 下返回空 variants */
const reveal = (index = 0) => {
  if (reducedMotion.value) return {}
  return {
    initial: { opacity: 0, y: 16 },
    enter: {
      opacity: 1,
      y: 0,
      transition: { duration: 460, delay: Math.min(index, 2) * 90, ease: [0.22, 1, 0.36, 1] }
    }
  }
}

/** 测试账号一键填充 */
const fill = (username, password) => {
  form.username = username
  form.password = password
}

const handleSubmit = async () => {
  if (loading.value) return
  if (!form.username || !form.password) {
    ElMessage.warning('请填写完整信息')
    return
  }
  if (isRegister.value && !/^(?=.*[A-Za-z])(?=.*\d).{8,72}$/.test(form.password)) {
    ElMessage.warning('密码至少 8 位，且需同时包含字母和数字')
    return
  }
  loading.value = true
  try {
    // 注册模式：先调注册接口（带 role），再统一走登录
    if (isRegister.value) {
      await authApi.register({
        username: form.username,
        password: form.password,
        role: form.role
      })
      ElMessage.success(form.role === 'MERCHANT'
        ? '注册成功，店铺需等待平台审核，正在为您登录...'
        : '注册成功，正在为您登录...')
    }
    // 登录只发送账号密码，role 等字段由后端根据数据库决定
    const data = await authApi.login({
      username: form.username,
      password: form.password
    })
    userStore.setLoginInfo(data)
    ElMessage.success('登录成功，欢迎回来 ' + data.nickname)

    // 只接受站内相对路径，避免开放重定向
    const redirect = typeof route.query.redirect === 'string'
      && route.query.redirect.startsWith('/')
      && !route.query.redirect.startsWith('//')
      ? route.query.redirect
      : null

    if (redirect) {
      router.push(redirect)
    } else if (userStore.isAdmin) {
      router.push('/admin')
    } else if (userStore.isMerchant) {
      router.push('/merchant')
    } else {
      router.push('/')
    }
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: calc(100vh - var(--nav-height));
  min-height: calc(100dvh - var(--nav-height));
  display: grid;
  place-items: center;
  padding: var(--space-12) 0 var(--space-16);
}

.login-shell {
  width: min(980px, 100% - 48px);
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-lg);
}

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--space-8);
  overflow: hidden;
  padding: var(--space-10);
  background: var(--gradient-brand);
  color: #fff;
}

.brand-panel::before,
.brand-panel::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.brand-panel::before {
  width: 320px;
  height: 320px;
  right: -120px;
  top: -120px;
  background: rgba(255, 255, 255, 0.12);
  animation: float-orb 12s ease-in-out infinite;
}

.brand-panel::after {
  width: 220px;
  height: 220px;
  left: -80px;
  bottom: -80px;
  background: rgba(255, 255, 255, 0.08);
  animation: float-orb 12s ease-in-out infinite;
  animation-delay: -4s;
}

.brand-top,
.brand-copy,
.brand-points {
  position: relative;
  z-index: 1;
}

.brand-top {
  display: flex;
  align-items: center;
}

.brand-lockup {
  width: 176px;
  height: auto;
  border-radius: 16px;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.25);
}

.brand-copy h1 {
  font-size: clamp(1.8rem, 3vw, 2.6rem);
  font-weight: 800;
  line-height: 1.15;
  letter-spacing: -0.02em;
}

.brand-copy p {
  max-width: 28em;
  margin-top: var(--space-4);
  font-size: 14px;
  line-height: 1.6;
  opacity: 0.88;
}

.brand-points {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.brand-points li {
  padding: 6px 12px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  border-radius: var(--radius-pill);
  background: rgba(255, 255, 255, 0.12);
  font-size: 12px;
}

.form-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: var(--space-12);
}

.form-head h2 {
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.form-hint {
  margin-top: var(--space-2);
  font-size: 13px;
  color: var(--color-text-muted);
}

/* 登录 / 注册分段控件 */
.segmented {
  position: relative;
  display: grid;
  grid-template-columns: 1fr 1fr;
  margin: var(--space-6) 0;
  padding: 4px;
  border-radius: var(--radius-md);
  background: var(--color-surface-muted);
}

.segmented-indicator {
  position: absolute;
  top: 4px;
  left: 4px;
  width: calc(50% - 4px);
  height: calc(100% - 8px);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  box-shadow: var(--shadow-sm);
  transition: transform var(--duration-base) var(--ease-standard);
}

.segmented-indicator.right {
  transform: translateX(100%);
}

.segmented-btn {
  position: relative;
  z-index: 1;
  height: 36px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: color var(--duration-base) var(--ease-standard);
}

.segmented-btn.active {
  color: var(--color-primary-ink);
  font-weight: 600;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field label {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-secondary);
}

.field-hint {
  font-size: 12px;
  color: var(--color-text-muted);
}

.role-field {
  margin: 0;
  padding: 0;
  border: 0;
}

.role-field legend {
  margin-bottom: 6px;
  padding: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-secondary);
}

.role-group {
  display: flex;
  width: 100%;
}

.role-group :deep(.el-radio-button) {
  flex: 1;
}

.role-group :deep(.el-radio-button__inner) {
  width: 100%;
}

.reveal-enter-active,
.reveal-leave-active {
  transition: opacity var(--duration-base) var(--ease-standard),
    transform var(--duration-base) var(--ease-standard);
}

.reveal-enter-from,
.reveal-leave-to {
  opacity: 0;
  transform: translateY(6px);
}

.submit-btn {
  width: 100%;
  height: 44px;
  margin-top: var(--space-2);
  border: none;
  border-radius: var(--radius-md);
  background: var(--color-primary);
  color: var(--color-on-primary);
  font-weight: 600;
  transition: background-color var(--duration-base) var(--ease-standard),
    transform var(--duration-fast) var(--ease-standard);
}

.submit-btn:hover {
  background: var(--color-primary-hover);
}

.submit-btn:active {
  transform: translateY(1px);
}

.dev-accounts {
  margin-top: var(--space-6);
  padding-top: var(--space-4);
  border-top: 1px dashed var(--color-border);
  font-size: 12px;
  color: var(--color-text-muted);
}

.dev-tags {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-top: var(--space-2);
}

.dev-tag {
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: border-color var(--duration-base) var(--ease-standard),
    color var(--duration-base) var(--ease-standard);
}

.dev-tag:hover {
  border-color: var(--color-primary);
  color: var(--color-primary-ink);
}

@media (max-width: 900px) {
  .login-shell {
    grid-template-columns: 1fr;
    width: calc(100% - 32px);
  }

  .brand-panel {
    min-height: 150px;
    padding: var(--space-6);
    gap: var(--space-4);
  }

  .brand-copy h1 {
    font-size: 1.7rem;
  }

  .brand-points {
    display: none;
  }

  .form-panel {
    padding: var(--space-8) var(--space-6);
  }
}

@media (max-width: 480px) {
  .login-page {
    padding: var(--space-6) 0 var(--space-10);
  }

  .brand-panel {
    min-height: 130px;
  }

  .brand-lockup {
    width: 132px;
  }

  .form-panel {
    padding: var(--space-6);
  }
}
</style>
