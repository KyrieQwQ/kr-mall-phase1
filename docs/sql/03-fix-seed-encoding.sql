-- =====================================================================
-- 03-fix-seed-encoding.sql
--
-- 背景：早期版本的 data.sql 初始化时未指定 spring.sql.init.encoding，
--       Spring 用平台默认编码（中文 Windows = GBK）读取 UTF-8 脚本，
--       导致 categories / products / shops / coupons 及演示账号昵称
--       全部变成"双重编码"乱码（例：奶 → 婵傚）。
--
-- 现状：application.yml 已补 `spring.sql.init.encoding: UTF-8`，
--       全新部署不会再乱码；本脚本用于修复**已经乱码的存量库**。
--
-- 执行：
--   mysql --default-character-set=utf8mb4 -u <user> -p <db> < docs/sql/03-fix-seed-encoding.sql
--
-- 说明：
--   1) 按主键定点修复，保留原有 ID，不影响 cart_items / order_items 的引用；
--   2) 可重复执行（幂等）；
--   3) 只修复演示种子数据，不会触碰业务数据。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------- 分类 ----------
UPDATE categories SET name = '毛绒玩具', icon = '🧸' WHERE id = 1;
UPDATE categories SET name = '生活用品', icon = '☕' WHERE id = 2;
UPDATE categories SET name = '饰品',     icon = '✨' WHERE id = 3;
UPDATE categories SET name = '服饰',     icon = '👕' WHERE id = 4;
UPDATE categories SET name = '数码配件', icon = '💻' WHERE id = 5;

-- ---------- 商品（按主键 + 价格双条件，避免误改商家后建的同名商品）----------
UPDATE products SET name = 'KR毛绒玩偶', description = '软萌KR，约30cm，抱枕手感'
WHERE id = 1 AND price = 89.00;
UPDATE products SET name = 'KR亚克力钥匙扣', description = '双面高清印刷，KRQ版造型'
WHERE id = 2 AND price = 19.90;
UPDATE products SET name = 'KR陶瓷马克杯', description = '350ml，可微波加热，附KR杯垫'
WHERE id = 3 AND price = 49.00;
UPDATE products SET name = 'KR抱枕靠垫', description = '45cm 方形软抱枕，办公室沙发两用'
WHERE id = 4 AND price = 59.00;
UPDATE products SET name = 'KR联名T恤', description = '纯棉宽松版，正面大KR印花，S~XXL'
WHERE id = 5 AND price = 99.00;

-- ---------- 店铺 ----------
UPDATE shops SET name = 'KR官方旗舰店', description = '欢迎来到KR官方店！'
WHERE id = 1;

-- ---------- 优惠券 ----------
UPDATE coupons SET name = '新人无门槛券' WHERE id = 1;
UPDATE coupons SET name = '满100减20'    WHERE id = 2;
UPDATE coupons SET name = '满200减50'    WHERE id = 3;

-- ---------- 演示账号昵称 ----------
UPDATE users SET nickname = '超级管理员' WHERE username = 'admin';
UPDATE users SET nickname = '官方店长'   WHERE username = 'merchant';

-- 校验：以下查询的 CHAR_LENGTH 应等于 LENGTH/3（中文每字 3 字节），
--       若仍相等说明修复成功；若 CATEGORIES 中『毛绒玩具』为 4 个字符即正确。
-- SELECT id, name, CHAR_LENGTH(name) AS chars, LENGTH(name) AS bytes FROM categories;
