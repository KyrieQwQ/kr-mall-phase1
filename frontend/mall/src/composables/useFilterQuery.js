/**
 * 筛选条件 <-> URL query 的双向转换。
 *
 * 约定：
 * - brand   逗号分隔的品牌 ID，同维度是「或」；
 * - price   形如 1000-3000，两端可省略；
 * - spec    重复参数，形如 颜色:黑；不同规格组之间是「且」；
 * - sort    default / price_asc / price_desc / sales_desc / new。
 *
 * 所有筛选都写在 URL 里：可分享、可前进后退、刷新不丢。
 */

const SORTS = ['default', 'price_asc', 'price_desc', 'sales_desc', 'new']

/** 从 route.query 解析出筛选对象 */
export function parseFilter(query = {}) {
  return {
    brand: parseIds(query.brand),
    price: typeof query.price === 'string' && query.price !== '' ? query.price : '',
    spec: parseSpecs(query.spec),
    sort: SORTS.includes(query.sort) ? query.sort : 'default',
    page: Number(query.page) > 0 ? Number(query.page) : 0
  }
}

/** 把筛选对象写回 query（丢弃空值，保持 URL 干净） */
export function toQuery(filter, extra = {}) {
  const query = { ...extra }
  if (filter.brand?.length) {
    query.brand = filter.brand.join(',')
  }
  if (filter.price) {
    query.price = filter.price
  }
  if (filter.spec?.length) {
    query.spec = [...filter.spec]
  }
  if (filter.sort && filter.sort !== 'default') {
    query.sort = filter.sort
  }
  if (filter.page > 0) {
    query.page = String(filter.page)
  }
  return query
}

/** 把筛选对象转成后端接口参数 */
export function toParams(filter, extra = {}) {
  const params = { ...extra }
  if (filter.brand?.length) {
    params.brand = filter.brand.join(',')
  }
  if (filter.price) {
    params.price = filter.price
  }
  if (filter.spec?.length) {
    params.spec = filter.spec.join(',')
  }
  if (filter.sort && filter.sort !== 'default') {
    params.sort = filter.sort
  }
  params.page = filter.page || 0
  return params
}

/** 切换某个品牌 */
export function toggleBrand(filter, brandId) {
  const id = Number(brandId)
  const brand = filter.brand.includes(id)
    ? filter.brand.filter((item) => item !== id)
    : [...filter.brand, id]
  return { ...filter, brand, page: 0 }
}

/** 切换某个规格值，value 形如「颜色:黑」 */
export function toggleSpec(filter, value) {
  const spec = filter.spec.includes(value)
    ? filter.spec.filter((item) => item !== value)
    : [...filter.spec, value]
  return { ...filter, spec, page: 0 }
}

/** 设置的规格组是否已选中某个值 */
export function specGroupSelected(filter, groupName) {
  return filter.spec.some((item) => item.startsWith(`${groupName}:`))
}

/** 已选筛选条件的数量，用于「清空筛选」按钮 */
export function activeFilterCount(filter) {
  return (filter.brand?.length || 0) + (filter.spec?.length || 0) + (filter.price ? 1 : 0)
}

function parseIds(raw) {
  if (!raw) {
    return []
  }
  const list = Array.isArray(raw) ? raw : String(raw).split(',')
  return list.map((item) => Number(item)).filter((n) => Number.isFinite(n) && n > 0)
}

function parseSpecs(raw) {
  if (!raw) {
    return []
  }
  return (Array.isArray(raw) ? raw : [raw]).filter(
    (item) => typeof item === 'string' && item.includes(':')
  )
}
