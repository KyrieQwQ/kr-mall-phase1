-- =====================================================
-- KR商城初始化数据
-- 全部使用 WHERE NOT EXISTS 幂等插入，重复启动不会产生重复数据
--
-- 【仅限 dev profile 加载】
--   1) 本文件由 application-dev.yml 显式开启；默认配置与 prod profile 均为
--      spring.sql.init.mode=never，不会执行本文件；
--   2) 不要与 prod 同时激活 profile（SPRING_PROFILES_ACTIVE=prod,dev 会让 dev 生效）；
--   3) 演示账号的 BCrypt 哈希仅对应本地开发口令，生产库不得存在这些账号；
--   4) 商品演示图来自 Pexels（Pexels License），仅用于开发演示；生产请替换为自有商品图；
-- =====================================================

-- =====================================================
-- 1. 分类初始化（按名字幂等，不硬编码 ID）
-- =====================================================
INSERT INTO categories (name, icon)
SELECT '毛绒玩具', '🧸' WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = '毛绒玩具');

INSERT INTO categories (name, icon)
SELECT '生活用品', '☕' WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = '生活用品');

INSERT INTO categories (name, icon)
SELECT '饰品', '✨' WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = '饰品');

INSERT INTO categories (name, icon)
SELECT '服饰', '👕' WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = '服饰');

INSERT INTO categories (name, icon)
SELECT '数码配件', '💻' WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = '数码配件');

-- =====================================================
-- 2. 商品初始化：category_id 通过子查询按名字取，避免硬编码
-- =====================================================
INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '毛绒玩偶', '软萌造型，约30cm，抱枕手感', 89.00, 200,
       '/images/products/plush.jpg',
       (SELECT id FROM categories WHERE name = '毛绒玩具'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '毛绒玩偶');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '亚克力钥匙扣', '双面高清印刷，Q版造型', 19.90, 500,
       '/images/products/keychain.jpg',
       (SELECT id FROM categories WHERE name = '饰品'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '亚克力钥匙扣');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '陶瓷马克杯', '350ml，可微波加热，附杯垫', 49.00, 300,
       '/images/products/mug.jpg',
       (SELECT id FROM categories WHERE name = '生活用品'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '陶瓷马克杯');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '抱枕靠垫', '45cm 方形软抱枕，办公室沙发两用', 59.00, 150,
       '/images/products/pillow.jpg',
       (SELECT id FROM categories WHERE name = '毛绒玩具'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '抱枕靠垫');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '联名T恤', '纯棉宽松版，正面大图案印花，S~XXL', 99.00, 120,
       '/images/products/tshirt.jpg',
       (SELECT id FROM categories WHERE name = '服饰'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '联名T恤');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '保温杯', '500ml 不锈钢内胆，保温 12 小时', 69.00, 180,
       '/images/products/bottle.jpg',
       (SELECT id FROM categories WHERE name = '生活用品'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '保温杯');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '帆布托特包', '加厚帆布，可装 A4 文件与 13 寸笔记本', 79.00, 160,
       '/images/products/tote.jpg',
       (SELECT id FROM categories WHERE name = '生活用品'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '帆布托特包');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '金属徽章', '珐琅工艺，别针背扣，三枚一组', 29.90, 400,
       '/images/products/badge.jpg',
       (SELECT id FROM categories WHERE name = '饰品'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '金属徽章');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '棒球帽', '可调节帽围，硬顶刺绣', 69.00, 150,
       '/images/products/cap.jpg',
       (SELECT id FROM categories WHERE name = '服饰'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '棒球帽');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '中筒袜', '精梳棉，三双装，透气不勒脚', 25.00, 300,
       '/images/products/socks.jpg',
       (SELECT id FROM categories WHERE name = '服饰'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '中筒袜');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '手机支架', '铝合金折叠支架，横竖两用', 39.00, 200,
       '/images/products/phonestand.jpg',
       (SELECT id FROM categories WHERE name = '数码配件'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '手机支架');

INSERT INTO products (name, description, price, stock, image_url, category_id, active)
SELECT '鼠标垫', '800×300mm 桌垫，防滑橡胶底', 45.00, 220,
       '/images/products/mousepad.jpg',
       (SELECT id FROM categories WHERE name = '数码配件'), 1
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '鼠标垫');

-- =====================================================
-- 3. 旧库迁移：把之前已存在但 category_id 为空的商品按名字补上
-- =====================================================
UPDATE products SET category_id = (SELECT id FROM categories WHERE name = '毛绒玩具')
WHERE name = '毛绒玩偶' AND category_id IS NULL;

UPDATE products SET category_id = (SELECT id FROM categories WHERE name = '饰品')
WHERE name = '亚克力钥匙扣' AND category_id IS NULL;

UPDATE products SET category_id = (SELECT id FROM categories WHERE name = '生活用品')
WHERE name = '陶瓷马克杯' AND category_id IS NULL;

UPDATE products SET category_id = (SELECT id FROM categories WHERE name = '毛绒玩具')
WHERE name = '抱枕靠垫' AND category_id IS NULL;

UPDATE products SET category_id = (SELECT id FROM categories WHERE name = '服饰')
WHERE name = '联名T恤' AND category_id IS NULL;

-- 演示商品图片迁移：商品已存在时上面的 INSERT 不会执行，
-- 这里只把仍指向旧占位路径的记录替换为真实演示图，不覆盖商家人工设置的图片。
UPDATE products SET image_url = '/images/products/plush.jpg'
WHERE name = '毛绒玩偶' AND image_url LIKE '/images/product-%';

UPDATE products SET image_url = '/images/products/keychain.jpg'
WHERE name = '亚克力钥匙扣' AND image_url LIKE '/images/product-%';

UPDATE products SET image_url = '/images/products/mug.jpg'
WHERE name = '陶瓷马克杯' AND image_url LIKE '/images/product-%';

UPDATE products SET image_url = '/images/products/pillow.jpg'
WHERE name = '抱枕靠垫' AND image_url LIKE '/images/product-%';

UPDATE products SET image_url = '/images/products/tshirt.jpg'
WHERE name = '联名T恤' AND image_url LIKE '/images/product-%';

-- =====================================================
-- 4. 管理员演示账号：用户名 admin
--    开发口令由 frontend/mall/.env.development.local 提供；此处只存 BCrypt 哈希，不存明文
-- =====================================================
INSERT INTO users (username, password, nickname, role, status)
SELECT 'admin', '$2a$12$tLS0ViLk2YoRqNg0AfJqIO0CuM1vsg7p0h13YijokA5mKTYmxkBY6', '超级管理员', 'ADMIN', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');

-- =====================================================
-- 5. 优惠券模板（领券中心初始数据）
-- =====================================================
INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)
SELECT '新人无门槛券', 0, 5, 1000, 1000
WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '新人无门槛券');

INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)
SELECT '满100减20', 100, 20, 500, 500
WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '满100减20');

INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)
SELECT '满200减50', 200, 50, 300, 300
WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '满200减50');

-- =====================================================
-- 6. B2B2C 多商户：官方店铺 + 商家账号
-- =====================================================
-- 官方店铺（ID=1）
INSERT INTO shops (id, name, description, status)
SELECT 1, 'KR官方旗舰店', '欢迎来到KR官方店！', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM shops WHERE id = 1);

-- 商家演示账号 merchant（开发口令由 .env.development.local 提供），关联店铺 1
INSERT INTO users (username, password, nickname, role, shop_id, status)
SELECT 'merchant', '$2a$12$ywaooIDCR6ZqQ.BREis92esUULLwy0aui0HZ7X1BrB9PkXXEgi3lS', '官方店长', 'MERCHANT', 1, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'merchant');

-- 把历史商品都归到官方店铺下
UPDATE products SET shop_id = 1 WHERE shop_id IS NULL;
