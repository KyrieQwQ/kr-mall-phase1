import { describe, expect, it } from 'vitest'
import {
  buildMatrix,
  defaultSelection,
  isComplete,
  isValueSelectable,
  priceRange,
  resolveSku,
  selectionText,
  stockOf
} from './useSkuMatrix'

/** 颜色（黑/白）× 容量（128/256），四个组合里「白 256」无货 */
const specs = [
  { id: 11, name: '颜色', values: [{ id: 1, value: '黑' }, { id: 2, value: '白' }] },
  { id: 12, name: '容量', values: [{ id: 3, value: '128GB' }, { id: 4, value: '256GB' }] }
]

const skus = [
  { id: 101, specValueIds: [1, 3], specText: '黑 / 128GB', price: 399, stock: 10, active: true },
  { id: 102, specValueIds: [1, 4], specText: '黑 / 256GB', price: 499, stock: 5, active: true },
  { id: 103, specValueIds: [2, 3], specText: '白 / 128GB', price: 409, stock: 0, active: true },
  { id: 104, specValueIds: [2, 4], specText: '白 / 256GB', price: 509, stock: 3, active: false }
]

describe('useSkuMatrix', () => {
  it('按规格组顺序把 SKU 拆成组合索引', () => {
    const matrix = buildMatrix(specs, skus)
    expect(matrix.skus[0].valueByGroup).toEqual({ 11: 1, 12: 3 })
    expect(matrix.skus[3].valueByGroup).toEqual({ 11: 2, 12: 4 })
  })

  it('选全后才能解析出 SKU', () => {
    const matrix = buildMatrix(specs, skus)
    expect(isComplete(specs, { 11: 1 })).toBe(false)
    expect(resolveSku(matrix, specs, { 11: 1 })).toBeNull()
    expect(resolveSku(matrix, specs, { 11: 1, 12: 4 }).id).toBe(102)
  })

  it('组合不存在时返回 null，而不是随便给一个 SKU', () => {
    const matrix = buildMatrix(specs, skus)
    const doomed = [{ id: 11, name: '颜色', values: [{ id: 9, value: '灰' }] }, specs[1]]
    expect(resolveSku(matrix, doomed, { 11: 9, 12: 3 })).toBeNull()
  })

  it('不可售的规格值不可点：无库存与下架都算', () => {
    const matrix = buildMatrix(specs, skus)
    // 没选任何东西时，白 256 下架，但白 128 只是无库存，两个都不可点
    expect(isValueSelectable(matrix, specs, {}, 11, 1)).toBe(true)
    expect(isValueSelectable(matrix, specs, {}, 12, 3)).toBe(true)
    // 选中「白」后没有可售的容量组合
    expect(isValueSelectable(matrix, specs, { 11: 2 }, 12, 3)).toBe(false)
    expect(isValueSelectable(matrix, specs, { 11: 2 }, 12, 4)).toBe(false)
  })

  it('整件商品缺货时允许选完规格看价格（ignoreStock）', () => {
    const matrix = buildMatrix(specs, skus)
    const allSoldOutSkus = skus.map((sku) => ({ ...sku, stock: 0 }))
    const emptyMatrix = buildMatrix(specs, allSoldOutSkus)
    // 默认口径下没有可点的值
    expect(isValueSelectable(emptyMatrix, specs, {}, 11, 1)).toBe(false)
    // 忽略库存后可以完整选完
    expect(isValueSelectable(emptyMatrix, specs, {}, 11, 1, { ignoreStock: true })).toBe(true)
    expect(
      isValueSelectable(emptyMatrix, specs, { 11: 1 }, 12, 3, { ignoreStock: true })
    ).toBe(true)
    // 下架的组合即使忽略库存也不可选：白 + 256GB 对应的 SKU 已下架
    expect(isValueSelectable(matrix, specs, { 11: 2 }, 12, 4, { ignoreStock: true })).toBe(false)
  })

  it('默认选中第一个有货的组合', () => {
    const matrix = buildMatrix(specs, skus)
    expect(defaultSelection(matrix, specs)).toEqual({ 11: 1, 12: 3 })
  })

  it('价格区间与单个价格区分开', () => {
    expect(priceRange(skus)).toEqual({ min: 399, max: 499, single: false })
    expect(priceRange([skus[0]])).toEqual({ min: 399, max: 399, single: true })
    expect(priceRange([])).toEqual({ min: null, max: null, single: true })
  })

  it('规格文本按组顺序拼接', () => {
    expect(selectionText(specs, { 11: 1, 12: 4 })).toBe('黑 / 256GB')
  })

  it('库存读取对下架 SKU 返回 0', () => {
    expect(stockOf(skus[0])).toBe(10)
    expect(stockOf(skus[3])).toBe(0)
    expect(stockOf(null)).toBe(0)
  })
})
