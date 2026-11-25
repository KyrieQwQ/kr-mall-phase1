import { onBeforeUnmount, ref, watch } from 'vue'

/**
 * 数字滚动：把数值变化平滑过渡到新值。
 * 使用 requestAnimationFrame，避免为一次简单计数引入依赖。
 *
 * @param source 数值来源（ref / computed）
 * @param options.duration 动画时长（毫秒）
 * @param options.reducedMotion useReducedMotion() 返回的 ref；为真时直接显示目标值
 */
export function useCountUp(source, { duration = 450, reducedMotion = null } = {}) {
  const displayed = ref(0)
  let frame = null
  let startTime = null
  let from = 0
  let to = 0

  const stop = () => {
    if (frame !== null) {
      cancelAnimationFrame(frame)
      frame = null
    }
  }

  const tick = (timestamp) => {
    if (startTime === null) startTime = timestamp
    const progress = Math.min(1, (timestamp - startTime) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    displayed.value = Math.round(from + (to - from) * eased)
    if (progress < 1) {
      frame = requestAnimationFrame(tick)
    } else {
      frame = null
    }
  }

  watch(source, (value) => {
    const next = Number(value) || 0
    if (next === to) return

    from = displayed.value
    to = next

    if (reducedMotion?.value) {
      stop()
      displayed.value = next
      return
    }

    startTime = null
    stop()
    frame = requestAnimationFrame(tick)
  }, { immediate: true })

  onBeforeUnmount(stop)

  return { displayed }
}
