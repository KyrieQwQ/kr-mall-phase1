/**
 * 规格矩阵：把详情接口返回的 specs + skus 变成可交互的选择器数据。
 *
 * 后端的 specs 与每个 SKU 的 specValueIds 顺序一致（都是按规格组排序输出），
 * 因此 sku.specValueIds[i] 就是第 i 个规格组里选中的值。
 *
 * 全部是纯函数，方便单测；组件只负责渲染与把点击转成 selection。
 */

/**
 * 建立「SKU 的规格组合」索引。
 * @returns {{ skus: Array, hasStock: (sku) => boolean }}
 */
export function buildMatrix(specs, skus) {
  const list = (skus || []).map((sku) => {
    const valueByGroup = {}
    ;(specs || []).forEach((group, index) => {
      const valueId = sku.specValueIds?.[index]
      if (valueId != null) {
        valueByGroup[group.id] = valueId
      }
    })
    return { ...sku, valueByGroup }
  })
  return {
    skus: list,
    hasStock: (sku) => Boolean(sku) && sku.active !== false && (sku.stock || 0) > 0
  }
}

/** 规格是否已选全 */
export function isComplete(specs, selection) {
  return (specs || []).every((group) => selection?.[group.id] != null)
}

/** 找到当前选择对应的 SKU；没选全或组合不存在时返回 null */
export function resolveSku(matrix, specs, selection) {
  if (!isComplete(specs, selection)) {
    return null
  }
  return (
    matrix.skus.find((sku) =>
      (specs || []).every((group) => sku.valueByGroup[group.id] === selection[group.id])
    ) || null
  )
}

/**
 * 某个规格值在当前选择下是否可点。
 *
 * 判断方式：固定其它组已选的值，看是否存在「包含该值、且可售有货」的组合。
 * 其它组还没选的，按全部组合算——这样用户第一眼看到的是「这组里哪些值至少有一个有货的组合」。
 *
 * ignoreStock：整件商品都没货时，仍允许用户把规格选完整去看价格（只是不能加购），
 * 否则所有值都是灰的，用户连「这个组合多少钱」都查不到。
 */
export function isValueSelectable(matrix, specs, selection, groupId, valueId, options = {}) {
  const ignoreStock = options.ignoreStock === true
  const others = (specs || []).filter((group) => group.id !== groupId)
  const want = { ...selection, [groupId]: valueId }
  return matrix.skus.some((sku) => {
    if (ignoreStock ? sku.active === false : !matrix.hasStock(sku)) {
      return false
    }
    if (sku.valueByGroup[groupId] !== valueId) {
      return false
    }
    return others.every((group) => {
      const chosen = want[group.id]
      return chosen == null || sku.valueByGroup[group.id] === chosen
    })
  })
}

/**
 * 自动选一个默认可售组合：优先「每一组都取第一个可选值且整体有货」的组合。
 * 找不到就返回只选第一组第一个值的部分选择，让用户自己继续选。
 */
export function defaultSelection(matrix, specs) {
  const full = matrix.skus.find((sku) => matrix.hasStock(sku))
  if (full) {
    return { ...full.valueByGroup }
  }
  const selection = {}
  const firstGroup = specs?.[0]
  if (firstGroup?.values?.length) {
    selection[firstGroup.id] = firstGroup.values[0].id
  }
  return selection
}

/** 价格区间：未选全规格时给「¥min 起」 */
export function priceRange(skus) {
  const prices = (skus || [])
    .filter((sku) => sku.active !== false)
    .map((sku) => Number(sku.price))
    .filter((price) => Number.isFinite(price))
  if (!prices.length) {
    return { min: null, max: null, single: true }
  }
  const min = Math.min(...prices)
  const max = Math.max(...prices)
  return { min, max, single: min === max }
}

/** 当前选择下还有没有货 */
export function stockOf(sku) {
  return sku && sku.active !== false ? sku.stock || 0 : 0
}

/** 规格值的展示文案：把选中的值按组顺序拼成「黑 / 128GB」 */
export function selectionText(specs, selection) {
  return (specs || [])
    .map((group) => group.values.find((value) => value.id === selection?.[group.id])?.value)
    .filter(Boolean)
    .join(' / ')
}
