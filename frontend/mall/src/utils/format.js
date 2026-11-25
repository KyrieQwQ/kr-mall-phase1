/** 统一的展示格式化工具：金额、时间、图片兜底 */

export const FALLBACK_IMAGE = '/images/product-placeholder.svg'

/** 金额：null/undefined/NaN 一律显示 0.00，避免页面出现 "¥NaN" */
export const money = (value) => {
  const num = Number(value)
  return Number.isFinite(num) ? num.toFixed(2) : '0.00'
}

/** 数字：用于数量、库存等 */
export const int = (value) => {
  const num = Number(value)
  return Number.isFinite(num) ? Math.trunc(num) : 0
}

/** 日期时间：把 ISO 字符串截成 yyyy-MM-dd HH:mm（withSeconds 时显示到秒） */
export const formatDateTime = (value, withSeconds = false) => {
  if (!value) return ''
  const text = String(value).replace('T', ' ')
  return text.substring(0, withSeconds ? 19 : 16)
}

/** 图片加载失败回退占位图 */
export const onImageError = (event) => {
  if (event?.target) event.target.src = FALLBACK_IMAGE
}
