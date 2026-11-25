<template>
  <div class="theme-toggle" role="group" aria-label="外观主题">
    <button
      v-for="option in options"
      :key="option.value"
      type="button"
      class="theme-btn"
      :class="{ active: mode === option.value }"
      :aria-pressed="mode === option.value"
      @click="setMode(option.value)"
    >
      {{ option.label }}
    </button>
  </div>
</template>

<script setup>
import { useTheme } from '../composables/useTheme'

const { mode, setMode } = useTheme()

const options = [
  { value: 'system', label: '自动' },
  { value: 'light', label: '浅色' },
  { value: 'dark', label: '深色' }
]
</script>

<style scoped>
.theme-toggle {
  display: inline-flex;
  border: var(--rule);
}

.theme-btn {
  padding: 4px 8px;
  border: 0;
  border-left: var(--rule);
  background: transparent;
  color: var(--color-ink-60);
  font-size: var(--text-xs);
  cursor: pointer;
  transition: background var(--duration-fast) var(--ease-standard),
    color var(--duration-fast) var(--ease-standard);
}

.theme-btn:first-child {
  border-left: 0;
}

.theme-btn:hover {
  color: var(--color-ink);
  background: var(--color-bone);
}

.theme-btn.active {
  background: var(--color-ink);
  color: var(--color-on-ink);
  font-weight: var(--weight-medium);
}
</style>
