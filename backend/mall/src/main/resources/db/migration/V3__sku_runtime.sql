-- =====================================================================
-- KR 商城 · V3 购买链路的 SKU 化
--
-- 1) 购物车与订单明细改为按 SKU 记账，价格与库存不再挂在商品上；
-- 2) 删除 products.price / stock 两个单规格时代的列，价格区间与聚合库存已由 V2 提供；
-- 3) 历史订单快照保留 product_id/名称/图片/价格，新增 sku_id 用于退款回补库存。
--
-- 注意：本迁移要求订单与购物车中没有改造前的历史数据（一期上线前执行）。
-- 若将来需要在有存量订单的库上执行，需要先写一版数据回填脚本。
-- =====================================================================

ALTER TABLE cart_items
  DROP INDEX uk_cart_user_product,
  ADD COLUMN sku_id BIGINT NOT NULL AFTER product_id,
  ADD COLUMN spec_text VARCHAR(255) DEFAULT NULL AFTER sku_id,
  ADD UNIQUE KEY uk_cart_user_sku (user_id, sku_id);

ALTER TABLE order_items
  ADD COLUMN sku_id BIGINT NOT NULL AFTER product_id,
  ADD COLUMN sku_spec_text VARCHAR(255) DEFAULT NULL AFTER sku_id,
  ADD KEY idx_order_items_sku (sku_id);

ALTER TABLE products
  DROP COLUMN price,
  DROP COLUMN stock;
