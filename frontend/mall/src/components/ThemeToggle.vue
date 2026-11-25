<template>
  <div class="theme-toggle" role="group" aria-label="外观主题">
    <button
      v-for="option in options"
      :key="option.value"
      type="button"
      class="theme-btn"
      :class="{ active: mode === option.value }"
      :aria-pressed="mode === option.value"
      :title="option.label"
      @click="setMode(option.value)"
    >
      <el-icon
        :key="`${option.value}-${mode}`"
        :size="16"
        :class="{ 'icon-pop': mode === option.value }"
        aria-hidden="true"
      >
        <component :is="option.icon" />
      </el-icon>
      <span class="sr-only">{{ option.label }}</span>
    </button>
  </div>
</template>

<script setup>
import { Monitor, Moon, Sunny } from '@element-plus/icons-vue'
import { useTheme } from '../composables/useTheme'

const { mode, setMode } = useTheme()

const options = [
  { value: 'system', label: '跟随系统', icon: Monitor },
  { value: 'light', label: '浅色', icon: Sunny },
  { value: 'dark', label: '深色', icon: Moon }
]
</script>

<style scoped>
.theme-toggle {
  display: inline-flex;
  gap: 2px;
  padding: 3px;
  border-radius: var(--radius-pill);
  background: var(--color-surface-muted);
  border: 1px solid var(--color-border);
}

.theme-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  transition: background-color var(--duration-base) var(--ease-standard),
    color var(--duration-base) var(--ease-standard);
}

.theme-btn:hover {
  color: var(--color-text);
}

.theme-btn.active {
  background: var(--color-surface);
  color: var(--color-primary-ink);
  box-shadow: var(--shadow-sm);
}
</style>
