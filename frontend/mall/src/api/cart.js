import request from './request'

/** 购物车列表：每条已经带商品与规格快照，不需要再逐条请求商品详情 */
export const listCart = () => request.get('/cart')

/** 加入购物车 */
export const addToCart = (payload) => request.post('/cart', payload)

/** 修改数量 */
export const updateCartQuantity = (id, quantity) => request.put(`/cart/${id}`, { quantity })

/** 删除条目 */
export const removeCartItem = (id) => request.delete(`/cart/${id}`)

/** 清空购物车 */
export const clearCart = () => request.delete('/cart')
