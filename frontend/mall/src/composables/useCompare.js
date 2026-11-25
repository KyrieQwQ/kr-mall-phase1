/**
 * 商品对比清单：存在 localStorage，最多 4 个。
 *
 * 用 localStorage 而不是 Pinia：对比清单是「跨刷新还要留着」的一次性状态，
 * 不需要服务端同步，也不影响其它页面。
 */
const KEY = 'kr-compare'
const LIMIT = 4

function read() {
  try {
    const raw = JSON.parse(localStorage.getItem(KEY) || '[]')
    return Array.isArray(raw) ? raw.filter((id) => Number.isFinite(Number(id))).map(Number) : []
  } catch (e) {
    return []
  }
}

function write(ids) {
  try {
    localStorage.setItem(KEY, JSON.stringify(ids))
  } catch (e) {
    /* 隐私模式下写不进去也不影响当前页使用 */
  }
  return ids
}

export function listCompare() {
  return read()
}

/** 加入对比；已满或已存在时返回 { ok, reason } 供页面提示 */
export function addCompare(productId) {
  const id = Number(productId)
  const ids = read()
  if (ids.includes(id)) {
    return { ok: false, reason: '已在对比清单里' }
  }
  if (ids.length >= LIMIT) {
    return { ok: false, reason: `最多对比 ${LIMIT} 个商品` }
  }
  write([...ids, id])
  return { ok: true }
}

export function removeCompare(productId) {
  const id = Number(productId)
  write(read().filter((item) => item !== id))
}

export function clearCompare() {
  write([])
}

export { LIMIT as COMPARE_LIMIT }
