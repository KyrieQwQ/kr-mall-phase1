-- =====================================================================
-- 重构升级脚本：为已有开发库/生产库补齐索引、乐观锁列与唯一约束
--
-- 适用场景：数据库里已经有数据，不能重建表。
-- 执行前必须备份；本脚本按「一次性升级」编写，重复执行会因为索引/列已存在而报错。
-- 执行顺序：先 01-cart-items-unique.sql（若尚未执行），再执行本脚本。
-- =====================================================================

-- 1. 商品乐观锁版本号：库存原子 UPDATE 会同步 +1，后台编辑时用于检测并发修改
ALTER TABLE `products`
  ADD COLUMN `version` bigint NOT NULL DEFAULT 0;

-- 2. 商品列表/分类筛选索引
ALTER TABLE `products`
  ADD KEY `idx_products_shop_active` (`shop_id`, `active`),
  ADD KEY `idx_products_category_active` (`category_id`, `active`);

-- 3. 订单列表索引（用户/店铺/状态 + 时间）
ALTER TABLE `orders`
  ADD KEY `idx_orders_user_created` (`user_id`, `created_at`),
  ADD KEY `idx_orders_shop_created` (`shop_id`, `created_at`),
  ADD KEY `idx_orders_status_created` (`status`, `created_at`);

-- 4. 评价列表索引 + 内容长度调整为 500（与 DTO 校验一致）
ALTER TABLE `reviews`
  MODIFY COLUMN `content` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  ADD KEY `idx_reviews_product_created` (`product_id`, `created_at`);

-- 5. 收货地址字段长度 + 索引
ALTER TABLE `addresses`
  MODIFY COLUMN `receiver` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  MODIFY COLUMN `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  MODIFY COLUMN `detail` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  ADD KEY `idx_addresses_user_default` (`user_id`, `is_default`);

-- 6. 用户领券唯一约束：先清理历史重复数据（保留 id 最小的一条），再加唯一索引
--    注意：如果历史数据里同一用户真的有多次领取记录，执行前请先确认业务口径。
DELETE uc1
FROM `user_coupons` uc1
JOIN `user_coupons` uc2
  ON uc1.user_id = uc2.user_id
 AND uc1.coupon_id = uc2.coupon_id
 AND uc1.id > uc2.id;

ALTER TABLE `user_coupons`
  ADD UNIQUE KEY `uk_user_coupons_user_coupon` (`user_id`, `coupon_id`),
  ADD KEY `idx_user_coupons_user_status` (`user_id`, `status`);
