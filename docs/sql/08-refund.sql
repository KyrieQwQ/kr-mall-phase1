-- =====================================================================
-- 退款申请表 refunds
--
-- 适用场景：已有数据的开发库 / 生产库。
-- 执行前备份；可重复执行（IF NOT EXISTS），不会破坏已有数据。
-- 新库由 00-schema.sql 直接建表，无需执行本脚本。
--
-- 说明：只支持未发货的已支付订单；订单状态新增 REFUNDING / REFUNDED。
--       orders.status 是 varchar，无需修改列。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `refunds` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `handle_note` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `handled_at` datetime(6) DEFAULT NULL,
  `order_id` bigint NOT NULL,
  `reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `shop_id` bigint NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_refunds_order` (`order_id`),
  KEY `idx_refunds_shop_status_created` (`shop_id`,`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
