import request from './request'

/**
 * 商品分页列表。
 * @param {{
 *   category?: string, categoryId?: number, brand?: number[],
 *   price?: string, spec?: string[], q?: string,
 *   sort?: string, page?: number, size?: number
 * }} params
 */
export const listProducts = (params) => request.get('/products', { params })

/** 筛选面板：当前结果集里的品牌、规格值与价格区间 */
export const listFacets = (params) => request.get('/products/facets', { params })

/** 商品详情：含规格矩阵、SKU、参数与评价摘要 */
export const getProduct = (id) => request.get(`/products/${id}`)

/** 参数对比：最多 4 个商品 */
export const compareProducts = (ids) =>
  request.get('/products/compare', { params: { ids: ids.join(',') } })

/** 两级分类树 */
export const listCategories = () => request.get('/categories')
