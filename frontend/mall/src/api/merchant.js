import request from './request'

// ---------------- 仪表盘 ----------------
export const getDashboard = () => request.get('/merchant/dashboard')
export const getAnalytics = (params) => request.get('/merchant/analytics', { params })

// ---------------- 商品 ----------------
export const listProducts = (params) => request.get('/merchant/products', { params })
export const createProduct = (payload) => request.post('/merchant/products', payload)
export const updateProduct = (id, payload) => request.put(`/merchant/products/${id}`, payload)
export const deleteProduct = (id) => request.delete(`/merchant/products/${id}`)

// ---------------- 分类 ----------------
export const listCategories = () => request.get('/merchant/categories')
export const createCategory = (payload) => request.post('/merchant/categories', payload)
export const deleteCategory = (id) => request.delete(`/merchant/categories/${id}`)

// ---------------- 订单 ----------------
export const listOrders = (params) => request.get('/merchant/orders', { params })
export const shipOrder = (id) => request.put(`/merchant/orders/${id}/ship`)

// ---------------- 店铺 ----------------
export const getShop = () => request.get('/merchant/shop')
export const updateShop = (payload) => request.put('/merchant/shop', payload)

// ---------------- 退款 ----------------
export const listRefunds = (params) => request.get('/merchant/refunds', { params })
export const approveRefund = (id, note) =>
  request.put(`/merchant/refunds/${id}/approve`, { note })
export const rejectRefund = (id, note) =>
  request.put(`/merchant/refunds/${id}/reject`, { note })
export const receiveRefund = (id, note) =>
  request.put(`/merchant/refunds/${id}/receive`, { note })
