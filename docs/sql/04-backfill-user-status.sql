-- =====================================================================
-- 04-backfill-user-status.sql
--
-- 背景：早期 data.sql 插入演示账号时未写 status 列，导致 admin / merchant
--       的 users.status 为 NULL。拦截器对 NULL 已做兼容（按正常处理），
--       但为数据一致性，建议把存量 NULL 回填为 ACTIVE。
--
-- 执行：mysql -u <user> -p <db> < docs/sql/04-backfill-user-status.sql
-- 幂等：可重复执行（只影响 status IS NULL 的行）。
-- =====================================================================

UPDATE users SET status = 'ACTIVE' WHERE status IS NULL;

-- 校验：应返回 0
-- SELECT COUNT(*) FROM users WHERE status IS NULL;
