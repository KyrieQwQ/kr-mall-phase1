<template>
  <div class="login container">
    <div class="login-left">
      <p class="kicker">KR 商城</p>
      <h1 class="slogan">
        一次登录<br />逛遍六个频道
      </h1>
      <p class="note faint">
        数码、家电、日用、美妆、食品、服饰，自营仓直发。
      </p>
    </div>

    <div class="login-right">
      <div class="switch" role="tablist" aria-label="登录或注册">
        <button
          type="button"
          class="switch-btn"
          :class="{ active: mode === 'login' }"
          role="tab"
          :aria-selected="mode === 'login'"
          @click="mode = 'login'"
        >
          登录
        </button>
        <button
          type="button"
          class="switch-btn"
          :class="{ active: mode === 'register' }"
          role="tab"
          :aria-selected="mode === 'register'"
          @click="mode = 'register'"
        >
          注册
        </button>
      </div>

      <form class="form" @submit.prevent="submit">
        <label class="field">
          <span class="field-label">用户名</span>
          <input
            v-model.trim="form.username"
            class="input"
            autocomplete="username"
            maxlength="50"
            required
          />
        </label>

        <label v-if="mode === 'register'" class="field">
          <span class="field-label">昵称</span>
          <input v-model.trim="form.nickname" class="input" maxlength="50" />
        </label>

        <label class="field">
          <span class="field-label">密码</span>
          <input
            v-model="form.password"
            class="input"
            type="password"
            :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
            minlength="8"
            maxlength="32"
            required
          />
          <span v-if="mode === 'register'" class="faint hint">
            8-32 位，需同时包含字母和数字
          </span>
        </label>

        <p v-if="error" class="notice">{{ error }}</p>

        <button type="submit" class="btn btn-primary btn-block" :disabled="loading">
          {{ loading ? '处理中…' : mode === 'login' ? '登录' : '注册并登录' }}
        </button>
      </form>

      <p class="faint switch-hint">
        {{ mode === 'login' ? '还没有账号？' : '已经有账号了？' }}
        <button type="button" class="btn-link" @click="mode = mode === 'login' ? 'register' : 'login'">
          {{ mode === 'login' ? '注册一个' : '去登录' }}
        </button>
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login, register } from '../api/auth'
import { useUserStore } from '../stores/user'
import { useCartStore } from '../stores/cart'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const mode = ref('login')
const loading = ref(false)
const error = ref('')
const form = reactive({ username: '', password: '', nickname: '' })

/**
 * 登录后跳转只接受站内相对路径。
 * 直接使用 query 里的 redirect 会造成开放重定向：攻击者可以构造
 * /login?redirect=//evil.com，用户登录后被带到外部站点。
 */
function safeRedirect(raw) {
  if (typeof raw !== 'string' || !raw.startsWith('/')) {
    return '/'
  }
  // 协议相对地址（//host）与反斜杠写法都能绕过「以 / 开头」的判断
  const hasBackslash = raw.split('\\').length > 1
  if (raw.startsWith('//') || hasBackslash) {
    return '/'
  }
  return raw
}

async function submit() {
  error.value = ''
  loading.value = true
  try {
    const data =
      mode.value === 'login'
        ? await login({ username: form.username, password: form.password })
        : await register({
            username: form.username,
            password: form.password,
            nickname: form.nickname || form.username,
            role: 'USER'
          })

    userStore.setLoginInfo(data)
    cartStore.clearLocal()
    await cartStore.load(true).catch(() => {})

    ElMessage.success(mode.value === 'login' ? '欢迎回来' : '注册成功')
    router.replace(safeRedirect(route.query.redirect))
  } catch (e) {
    // 请求层已经统一提示；这里额外在表单里留一行，方便回到页面后仍能看到原因
    error.value = e?.message || '操作失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 380px;
  gap: var(--space-16);
  align-items: center;
  min-height: calc(100vh - var(--nav-height) - 240px);
  padding-top: var(--space-16);
  padding-bottom: var(--space-16);
}

.kicker {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
  letter-spacing: var(--tracking-wide);
}

.slogan {
  margin-top: var(--space-4);
  font-size: var(--text-hero);
  font-weight: var(--weight-bold);
  letter-spacing: -0.04em;
  line-height: 1.05;
}

.note {
  margin-top: var(--space-5);
  max-width: 26em;
}

.login-right {
  border: var(--rule);
  padding: var(--space-6);
}

.switch {
  display: flex;
  border-bottom: 2px solid var(--color-ink);
  margin-bottom: var(--space-5);
}

.switch-btn {
  flex: 1;
  padding: var(--space-2) 0 var(--space-3);
  border: 0;
  background: none;
  color: var(--color-ink-30);
  font-size: var(--text-lg);
  font-weight: var(--weight-medium);
  cursor: pointer;
}

.switch-btn.active {
  color: var(--color-ink);
  font-weight: var(--weight-bold);
}

.form {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.hint {
  font-size: var(--text-xs);
}

.switch-hint {
  margin-top: var(--space-4);
  font-size: var(--text-sm);
}

@media (max-width: 900px) {
  .login {
    grid-template-columns: minmax(0, 1fr);
    gap: var(--space-8);
    padding-top: var(--space-10);
  }
}
</style>
