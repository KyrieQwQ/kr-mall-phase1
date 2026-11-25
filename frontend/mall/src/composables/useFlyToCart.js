import { useReducedMotion } from '@vueuse/motion'

const CART_TARGET = '[data-cart-target]'
const FLY_DURATION = 460
const THROTTLE_MS = 260

/**
 * 加购反馈：商品封面从卡片飞向导航购物车。
 * 使用 Web Animations API 操作一个独立的 fixed 克隆节点，
 * 不修改原卡片，也不影响布局与后台的 position:fixed。
 */
export function useFlyToCart() {
  const reducedMotion = useReducedMotion()
  let lastFlyAt = 0

  const flyToCart = (sourceEl) => {
    if (reducedMotion.value || typeof document === 'undefined') return
    if (!(sourceEl instanceof HTMLElement)) return

    const now = Date.now()
    if (now - lastFlyAt < THROTTLE_MS) return

    const target = document.querySelector(CART_TARGET)
    if (!(target instanceof HTMLElement)) return

    const sourceRect = sourceEl.getBoundingClientRect()
    const targetRect = target.getBoundingClientRect()
    // 目标不可见（移动端导航折叠等）时跳过，避免飞向空白
    if (sourceRect.width === 0 || targetRect.width === 0) return

    lastFlyAt = now

    const clone = sourceEl.cloneNode(true)
    clone.setAttribute('aria-hidden', 'true')
    clone.style.cssText = [
      'position: fixed',
      `left: ${sourceRect.left}px`,
      `top: ${sourceRect.top}px`,
      `width: ${sourceRect.width}px`,
      `height: ${sourceRect.height}px`,
      'margin: 0',
      'z-index: 999',
      'pointer-events: none',
      'border-radius: var(--radius-lg)',
      'object-fit: cover'
    ].join(';')
    document.body.appendChild(clone)

    const deltaX = targetRect.left + targetRect.width / 2 - (sourceRect.left + sourceRect.width / 2)
    const deltaY = targetRect.top + targetRect.height / 2 - (sourceRect.top + sourceRect.height / 2)
    const targetScale = Math.max(0.18, Math.min(0.3, targetRect.width / sourceRect.width))

    const animation = clone.animate(
      [
        { transform: 'translate(0, 0) scale(1)', opacity: 1 },
        {
          transform: `translate(${deltaX * 0.55}px, ${deltaY * 0.55}px) scale(0.55)`,
          opacity: 0.85,
          offset: 0.55
        },
        {
          transform: `translate(${deltaX}px, ${deltaY}px) scale(${targetScale})`,
          opacity: 0.2
        }
      ],
      {
        duration: FLY_DURATION,
        easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
        fill: 'forwards'
      }
    )

    const cleanup = () => clone.remove()
    animation.onfinish = cleanup
    animation.oncancel = cleanup
  }

  return { flyToCart }
}
