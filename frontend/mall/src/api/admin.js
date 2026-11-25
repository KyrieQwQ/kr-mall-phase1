import request from './request'

// ---------------- 商品 ----------------
export const listProducts = (params) => request.get('/admin/products', { params })
export const createProduct = (payload) => request.post('/admin/products', payload)
export const updateProduct = (id, payload) => request.put(`/admin/products/${id}`, payload)
export const deleteProduct = (id) => request.delete(`/admin/products/${id}`)
export const getAdminProduct = (id) => request.get(`/admin/products/${id}`)

// ---------------- 分类 ----------------
export const listCategories = () => request.get('/admin/categories')
export const createCategory = (payload) => request.post('/admin/categories', payload)
export const updateCategory = (id, payload) => request.put(`/admin/categories/${id}`, payload)
export const deleteCategory = (id) => request.delete(`/admin/categories/${id}`)

// ---------------- 品牌 ----------------
export const listAdminBrands = () => request.get('/admin/brands')
export const createBrand = (payload) => request.post('/admin/brands', payload)
export const updateBrand = (id, payload) => request.put(`/admin/brands/${id}`, payload)
export const deleteBrand = (id) => request.delete(`/admin/brands/${id}`)

// ---------------- 订单 ----------------
export const listOrders = (params) => request.get('/admin/orders', { params })
export const updateOrderStatus = (id, status) =>
  request.put(`/admin/orders/${id}/status`, null, { params: { status } })

// ---------------- 用户 ----------------
export const listUsers = (params) => request.get('/admin/users', { params })
export const updateUserStatus = (id, status) =>
  request.put(`/admin/users/${id}/status`, null, { params: { status } })

// ---------------- 店铺 ----------------
export const listShops = (params) => request.get('/admin/shops', { params })
export const updateShopStatus = (id, status) =>
  request.put(`/admin/shops/${id}/status`, null, { params: { status } })

// ---------------- 退款 ----------------
export const listRefunds = (params) => request.get('/admin/refunds', { params })
export const approveRefund = (id, note) =>
  request.put(`/admin/refunds/${id}/approve`, { note })
export const rejectRefund = (id, note) =>
  request.put(`/admin/refunds/${id}/reject`, { note })
export const receiveRefund = (id, note) =>
  request.put(`/admin/refunds/${id}/receive`, { note })
