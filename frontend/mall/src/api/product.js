import request from './request'

/**
 * 商品分页列表。
 * @param {{ categoryId?: number, keyword?: string, page?: number, size?: number }} params
 * @returns {Promise<{content: Array, page: number, size: number, totalElements: number, totalPages: number}>}
 */
export const listProducts = (params) => request.get('/products', { params })

/** 商品详情 */
export const getProduct = (id) => request.get(`/products/${id}`)

/** 平台公共分类（商家的私有分类不会出现在这里） */
export const listCategories = () => request.get('/categories')
