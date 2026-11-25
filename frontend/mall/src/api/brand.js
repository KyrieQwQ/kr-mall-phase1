import request from './request'

/** 买家端品牌列表 */
export const listBrands = () => request.get('/brands')

/** 品牌详情 */
export const getBrand = (id) => request.get(`/brands/${id}`)
