/**
 * 主题系统：三态（system / light / dark）。
 *
 * - data-theme 控制设计 token 与 Element Plus 变量；
 * - 状态写入 <html>，因为 Dialog / Message / Select 下拉会 teleport 到 body；
 * - 所有页面（含后台）共享同一套主题，不再区分 surface。
 */
import { computed, ref } from 'vue'

const THEME_KEY = 'kr-theme'
const MODES = ['system', 'light', 'dark']

function readStoredMode() {
  try {
    const value = localStorage.getItem(THEME_KEY)
    return MODES.includes(value) ? value : 'system'
  } catch (e) {
    return 'system'
  }
}

const mode = ref(readStoredMode())
const systemDark = ref(false)
let mediaQuery = null
let initialized = false

const resolvedTheme = computed(() => {
  if (mode.value === 'system') return systemDark.value ? 'dark' : 'light'
  return mode.value
})

const isDark = computed(() => resolvedTheme.value === 'dark')

function applyTheme() {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  const theme = resolvedTheme.value
  const previous = root.dataset.theme

  root.dataset.theme = theme
  root.classList.toggle('dark', theme === 'dark')
  root.style.colorScheme = theme

  const meta = document.querySelector('meta[name="theme-color"]')
  if (meta) {
    meta.setAttribute('content', theme === 'dark' ? '#111315' : '#ffffff')
  }

  if (previous && previous !== theme) {
    root.classList.add('theme-transitioning')
    window.setTimeout(() => root.classList.remove('theme-transitioning'), 280)
  }
}

/** 设置三态主题并持久化 */
function setMode(next) {
  if (!MODES.includes(next)) return
  mode.value = next
  try {
    localStorage.setItem(THEME_KEY, next)
  } catch (e) {
    /* 隐私模式写入失败时仍允许本次切换 */
  }
  applyTheme()
}

/** 应用启动时初始化：监听系统偏好与跨标签页变化 */
function initTheme() {
  if (typeof window === 'undefined' || initialized) return
  initialized = true

  mediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
  systemDark.value = mediaQuery.matches
  mediaQuery.addEventListener?.('change', (event) => {
    systemDark.value = event.matches
    applyTheme()
  })

  window.addEventListener('storage', (event) => {
    if (event.key !== THEME_KEY) return
    mode.value = MODES.includes(event.newValue) ? event.newValue : 'system'
    applyTheme()
  })

  applyTheme()
}

export function useTheme() {
  return {
    mode,
    resolvedTheme,
    isDark,
    setMode,
    initTheme
  }
}
