-- =====================================================================
-- 站内通知 notifications
--
-- 适用场景：已有数据的开发库 / 生产库。
-- 执行前备份；可重复执行（IF NOT EXISTS）。
-- 新库由 00-schema.sql 直接建表，无需执行本脚本。
--
-- 用途：店铺审核、售后申请与审核结果推送给相关用户。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `link` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `read_flag` bit(1) NOT NULL DEFAULT b'0',
  `title` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `type` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_notifications_user_created` (`user_id`,`created_at`),
  KEY `idx_notifications_user_read` (`user_id`,`read_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
