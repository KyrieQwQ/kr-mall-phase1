/**
 * 购物车 Store。
 * <p>
 * 为什么要抽出来：
 * - 顶部导航、首页、详情页、购物车页都要知道「购物车几件商品」；
 * - 如果每个组件各拉一次 /cart，就会出现重复请求和数量不一致；
 * - 统一由 Store 持有 items，新增/修改/删除后局部更新，导航角标自动同步。
 */
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as cartApi from '../api/cart'
import { useUserStore } from './user'

export const useCartStore = defineStore('cart', () => {
  const items = ref([])
  const loading = ref(false)
  const loaded = ref(false)
  // 同一时刻只允许一个 /cart 请求：App 挂载和购物车页挂载可能同时触发加载
  let inFlight = null

  /** 商品总件数（按数量累加，用于导航角标） */
  const count = computed(() =>
    items.value.reduce((sum, item) => sum + Number(item.quantity || 0), 0)
  )

  /** 商品总价（仅用于展示，真正结算金额由后端重算） */
  const totalPrice = computed(() =>
    items.value.reduce(
      (sum, item) => sum + Number(item.product?.price || 0) * Number(item.quantity || 0),
      0
    )
  )

  /** 是否存在失效条目（下架/库存不足/超过库存） */
  const hasUnavailable = computed(() =>
    items.value.some((item) => {
      const product = item.product
      if (!product || !product.available) return true
      return Number(item.quantity) > Number(product.stock || 0)
    })
  )

  /**
   * 拉取购物车。
   * @param {boolean} force 为 true 时忽略缓存强制刷新
   */
  const load = async (force = false) => {
    const user = useUserStore()
    if (!user.isLoggedIn) {
      items.value = []
      loaded.value = false
      return
    }
    if (loaded.value && !force) return
    if (inFlight) return inFlight

    loading.value = true
    inFlight = (async () => {
      try {
        items.value = (await cartApi.listCart()) || []
        loaded.value = true
      } finally {
        loading.value = false
        inFlight = null
      }
    })()
    return inFlight
  }

  /** 加入购物车：已存在的条目本地累加，新商品重新拉一次带快照的列表 */
  const add = async (productId, quantity = 1) => {
    // 若首次加载还在进行，先等它结束，避免加购后立刻刷新时被旧请求覆盖
    if (inFlight) {
      try { await inFlight } catch (e) { /* 首次加载失败不阻塞加购 */ }
    }
    await cartApi.addToCart({ productId, quantity })
    const existing = items.value.find((item) => item.productId === productId)
    if (existing) {
      existing.quantity = Number(existing.quantity || 0) + Number(quantity)
    } else {
      await load(true)
    }
  }

  /** 修改数量：先乐观更新，失败时回滚并提示 */
  const updateQuantity = async (id, quantity) => {
    const item = items.value.find((entry) => entry.id === id)
    const previous = item?.quantity
    if (item) item.quantity = quantity
    try {
      await cartApi.updateCartQuantity(id, quantity)
    } catch (error) {
      if (item && previous != null) item.quantity = previous
      throw error
    }
  }

  /** 删除条目 */
  const remove = async (id) => {
    await cartApi.removeCartItem(id)
    items.value = items.value.filter((item) => item.id !== id)
  }

  /** 退出登录/下单成功后清空本地状态 */
  const clearLocal = () => {
    items.value = []
    loaded.value = false
  }

  return {
    items, loading, loaded,
    count, totalPrice, hasUnavailable,
    load, add, updateQuantity, remove, clearLocal
  }
})
