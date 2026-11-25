import request from './request'

// ---------------- 收货地址 ----------------
export const listAddresses = () => request.get('/user-actions/addresses')
export const addAddress = (payload) => request.post('/user-actions/addresses', payload)
export const updateAddress = (id, payload) => request.put(`/user-actions/addresses/${id}`, payload)
export const deleteAddress = (id) => request.delete(`/user-actions/addresses/${id}`)

// ---------------- 优惠券 ----------------
export const couponCenter = () => request.get('/user-actions/coupons/center')
export const myCoupons = () => request.get('/user-actions/coupons/my')
export const claimCoupon = (couponId) => request.post(`/user-actions/coupons/${couponId}/claim`)

// ---------------- 商品评价 ----------------
export const listReviews = (productId, params) =>
  request.get(`/user-actions/reviews/${productId}`, { params })
/** 当前用户对某商品可评价的订单（已支付、未评价） */
export const listReviewableOrders = (productId) =>
  request.get('/user-actions/reviews/orders', { params: { productId } })
export const addReview = (payload) => request.post('/user-actions/reviews', payload)
