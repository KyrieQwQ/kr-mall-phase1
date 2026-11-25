-- =====================================================================
-- 01-cart-items-unique.sql
-- 目标：为购物车加 (user_id, product_id) 唯一约束，
--       保证"同一用户同一商品只有一条记录、数量累加"
--
-- 【重要】本文件不会随应用启动自动执行，需要 DBA / 开发在维护窗口手工执行。
--   执行前请：① 备份 cart_items；② 确认没有并发写入（停写或低峰）。
--   应用侧已做兼容：唯一索引缺失时行为与改造前一致（先查后插），
--   索引生效后由数据库兜底并发插入，代码会回退为"累加数量"。
-- =====================================================================

-- 步骤 1：合并历史重复行——保留每组 id 最小的一条，数量求和
UPDATE cart_items c
JOIN (
    SELECT user_id, product_id, MIN(id) AS keep_id, SUM(quantity) AS total_quantity
    FROM cart_items
    GROUP BY user_id, product_id
    HAVING COUNT(*) > 1
) d ON c.id = d.keep_id
SET c.quantity = d.total_quantity;

-- 步骤 2：删除除保留行以外的重复行
-- （用派生表包一层，规避 MySQL "不能在子查询里直接读被删表"的限制）
DELETE FROM cart_items
WHERE id NOT IN (
    SELECT keep_id FROM (
        SELECT MIN(id) AS keep_id
        FROM cart_items
        GROUP BY user_id, product_id
    ) AS keepers
);

-- 步骤 3：加唯一索引
ALTER TABLE cart_items
    ADD CONSTRAINT uk_cart_user_product UNIQUE (user_id, product_id);

-- 校验：应返回 0 行
-- SELECT user_id, product_id, COUNT(*) FROM cart_items GROUP BY user_id, product_id HAVING COUNT(*) > 1;
--
-- 回滚：
-- ALTER TABLE cart_items DROP INDEX uk_cart_user_product;
-- （回滚不会恢复已合并的重复行，请依赖执行前手工做的表备份）
