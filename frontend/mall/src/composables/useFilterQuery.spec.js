import { describe, expect, it } from 'vitest'
import {
  activeFilterCount,
  parseFilter,
  specGroupSelected,
  toParams,
  toQuery,
  toggleBrand,
  toggleSpec
} from './useFilterQuery'

describe('useFilterQuery', () => {
  it('把 URL query 解析成筛选对象，并丢弃非法值', () => {
    const filter = parseFilter({
      brand: '1,2,abc,-3',
      price: '100-300',
      spec: ['颜色:黑', '坏数据', '容量:128GB'],
      sort: 'price_asc',
      page: '2'
    })
    expect(filter.brand).toEqual([1, 2])
    expect(filter.price).toBe('100-300')
    expect(filter.spec).toEqual(['颜色:黑', '容量:128GB'])
    expect(filter.sort).toBe('price_asc')
    expect(filter.page).toBe(2)
  })

  it('未知排序回落到 default，页码为负归零', () => {
    const filter = parseFilter({ sort: 'whatever', page: '-5' })
    expect(filter.sort).toBe('default')
    expect(filter.page).toBe(0)
  })

  it('回写 query 时丢掉空值，保持 URL 干净', () => {
    const query = toQuery(
      { brand: [], price: '', spec: [], sort: 'default', page: 0 },
      { q: '耳机' }
    )
    expect(query).toEqual({ q: '耳机' })
  })

  it('回写 query 保留有效筛选', () => {
    const query = toQuery({
      brand: [1, 2],
      price: '300-500',
      spec: ['颜色:黑'],
      sort: 'sales_desc',
      page: 3
    })
    expect(query).toEqual({
      brand: '1,2',
      price: '300-500',
      spec: ['颜色:黑'],
      sort: 'sales_desc',
      page: '3'
    })
  })

  it('转成接口参数时规格与品牌压成逗号串', () => {
    const params = toParams(
      { brand: [1, 2], price: '300-500', spec: ['颜色:黑', '容量:128GB'], sort: 'new', page: 1 },
      { category: 'digital' }
    )
    expect(params).toEqual({
      category: 'digital',
      brand: '1,2',
      price: '300-500',
      spec: '颜色:黑,容量:128GB',
      sort: 'new',
      page: 1
    })
  })

  it('切换品牌是增删，并把页码归零', () => {
    const next = toggleBrand({ brand: [1], price: '', spec: [], sort: 'default', page: 4 }, 2)
    expect(next.brand).toEqual([1, 2])
    expect(next.page).toBe(0)
    expect(toggleBrand(next, 1).brand).toEqual([2])
  })

  it('切换规格值与统计已选数量', () => {
    const filter = { brand: [1], price: '100-300', spec: [], sort: 'default', page: 0 }
    const next = toggleSpec(filter, '颜色:黑')
    expect(next.spec).toEqual(['颜色:黑'])
    expect(specGroupSelected(next, '颜色')).toBe(true)
    expect(specGroupSelected(next, '容量')).toBe(false)
    expect(activeFilterCount(next)).toBe(3)
  })
})
