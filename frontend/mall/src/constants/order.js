/**
 * 订单状态常量。
 * <p>
 * 之前 Orders / MerchantOrder / AdminOrderManage 各自维护一份中文映射，
 * 状态机一改就要改三处。这里收敛成唯一来源。
 */
export const ORDER_STATUS = {
  PENDING: { label: '待支付', type: 'warning' },
  PAID: { label: '已支付', type: 'success' },
  SHIPPED: { label: '已发货', type: 'primary' },
  COMPLETED: { label: '已完成', type: 'info' },
  CANCELLED: { label: '已取消', type: 'danger' },
  REFUNDING: { label: '退款审核中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'info' },
  RETURNING: { label: '退货审核中', type: 'warning' },
  RETURN_SHIPPED: { label: '退货已寄回', type: 'primary' }
}

/** 每个状态允许的下一步（与后端 OrderStatus.ALLOWED 一致；退款与取消走专用接口） */
export const NEXT_STATUS = {
  PENDING: ['PAID'],
  PAID: ['SHIPPED'],
  SHIPPED: ['COMPLETED'],
  COMPLETED: [],
  CANCELLED: [],
  REFUNDING: [],
  REFUNDED: [],
  RETURNING: [],
  RETURN_SHIPPED: []
}

export const statusLabel = (status) => ORDER_STATUS[status]?.label || status
export const statusType = (status) => ORDER_STATUS[status]?.type || 'info'
export const nextStatuses = (status) =>
  (NEXT_STATUS[status] || []).map((value) => ({ value, label: statusLabel(value) }))
