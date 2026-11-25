-- =====================================================================
-- 退货退款：refunds 增加 type / origin_status / tracking_no
--
-- 适用场景：已执行过 08-refund.sql 的存量库。
-- 执行前备份；本脚本只需执行一次，重复执行会因列已存在而报错。
-- 新库由 00-schema.sql 直接带这些列，无需执行本脚本。
--
-- 说明：
--   type          REFUND（未发货仅退款）/ RETURN（已发货或已完成退货退款）
--   origin_status 申请前的订单状态，退货被拒绝时恢复
--   tracking_no   买家寄回商品的物流单号
-- =====================================================================

ALTER TABLE `refunds`
  ADD COLUMN `type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'REFUND' AFTER `reason`,
  ADD COLUMN `origin_status` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL AFTER `type`,
  ADD COLUMN `tracking_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL AFTER `origin_status`;
