import request, { newRequestId } from './request'

/**
 * 结算下单。
 * @param {{addressId: number, userCouponId?: number|null}} payload
 * @param {string} [requestId] 幂等标识；不传则自动生成
 * @returns {Promise<{orders: Array}>} 按店铺拆出的全部订单
 */
export const checkout = (payload, requestId = newRequestId()) =>
  request.post('/orders/checkout', payload, { headers: { 'X-Request-Id': requestId } })

/** 模拟支付 */
export const payOrder = (orderId) => request.post(`/orders/pay/${orderId}`)

/** 取消订单 */
export const cancelOrder = (orderId) => request.post(`/orders/${orderId}/cancel`)

/** 申请退款：仅已支付且未发货的订单 */
export const applyRefund = (orderId, reason) =>
  request.post(`/orders/${orderId}/refund`, { reason })

/** 退货：商家同意后填写物流单号 */
export const shipReturn = (orderId, trackingNo) =>
  request.put(`/orders/${orderId}/return-ship`, { trackingNo })

/**
 * 我的订单分页列表。
 * @param {{status?: string, page?: number, size?: number}} params
 */
export const listOrders = (params) => request.get('/orders', { params })
