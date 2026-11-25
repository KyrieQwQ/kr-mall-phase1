-- =====================================================================
-- 评价唯一约束：同一用户在同一订单中对同一商品只能评价一次
--
-- 适用场景：已有数据的开发库 / 生产库。
-- 执行前必须备份。本脚本只需执行一次，重复执行会因唯一索引已存在而报错。
--
-- 说明：
--   1. 先清理历史重复评价，保留 id 最小（最早）的一条；
--   2. order_id 为 NULL 的历史评价不参与清理，也不会被唯一索引拦截
--      （MySQL 唯一索引允许多个 NULL）；
--   3. 新库由 00-schema.sql 直接建好约束，无需执行本脚本。
-- =====================================================================

-- 1. 清理同一用户、同一订单、同一商品的重复评价
DELETE r1
FROM `reviews` r1
JOIN `reviews` r2
  ON r1.user_id = r2.user_id
 AND r1.order_id = r2.order_id
 AND r1.product_id = r2.product_id
 AND r1.id > r2.id
WHERE r1.order_id IS NOT NULL;

-- 2. 加唯一索引
ALTER TABLE `reviews`
  ADD UNIQUE KEY `uk_reviews_user_order_product` (`user_id`, `order_id`, `product_id`);
