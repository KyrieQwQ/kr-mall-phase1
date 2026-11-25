-- =====================================================
-- KR 商城 · dev 演示数据（综合百货自营 + 多规格 SKU）
--
-- 本文件由 backend/tools/gen_data_sql.py 生成，不要手改；调整演示数据请改生成脚本后重新生成。
--
-- 【仅限 dev profile 加载】
--   1) 由 application-dev.yml 显式开启；默认配置与 prod profile 均为 never，不会执行；
--   2) 不要与 prod 同时激活 profile（prod,dev 会让 dev 生效）；
--   3) 演示账号的 BCrypt 哈希仅对应本地开发口令，生产库不得存在这些账号；
--   4) 商品演示图来自 Pexels（Pexels License），仅用于开发演示；生产请替换为自有商品图；
--   5) 所有插入以名字/组合为幂等键，重复启动不会产生重复数据。
-- =====================================================

-- ---------- 1. 店铺与演示账号 ----------
INSERT INTO shops (id, name, description, status)
SELECT 1, 'KR 自营旗舰店', '平台自营仓库直发，全场包邮', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM shops WHERE id = 1);

-- 口令哈希对应本地开发口令，生产库不得存在
INSERT INTO users (username, password, nickname, role, status)
SELECT 'admin', '$2a$12$E46dGpxq.z37SYrGfMqByOFGs4neR1/.8q5cja/Vy8AjKVPM1w8ga', '超级管理员', 'ADMIN', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');

INSERT INTO users (username, password, nickname, role, shop_id, status)
SELECT 'merchant', '$2a$12$0y4Xaw53faT8WdvMDG7pn.GArH5IPl8bB8dyyyn3D1f9rM8.S0cgi', '自营店长', 'MERCHANT', 1, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'merchant');

INSERT INTO users (username, password, nickname, role, status)
SELECT 'buyer', '$2a$12$cllw6pwoBWZ8XgCo.PNtZ.h4hsWIIOIcpzwFqQfosOaEAwIrNqh02', '演示买家', 'USER', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'buyer');

-- ---------- 2. 品牌 ----------
INSERT INTO brands (name, description, sort, status)
SELECT 'KR SELECT', '平台自有品牌，覆盖日用与服饰', 1, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = 'KR SELECT');

INSERT INTO brands (name, description, sort, status)
SELECT 'KR AUDIO', '声学产品线，专注降噪与续航', 2, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = 'KR AUDIO');

INSERT INTO brands (name, description, sort, status)
SELECT 'KR HOME', '厨房与生活电器', 3, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = 'KR HOME');

INSERT INTO brands (name, description, sort, status)
SELECT 'NORD', '北欧设计数码配件', 4, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = 'NORD');

INSERT INTO brands (name, description, sort, status)
SELECT 'OUSHI', '日用器皿与织物', 5, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = 'OUSHI');

INSERT INTO brands (name, description, sort, status)
SELECT 'YUKI', '香氛与个护', 6, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = 'YUKI');

-- ---------- 3. 两级分类（一级为频道，商品挂二级）----------
INSERT INTO categories (name, slug, icon, sort, parent_id)
SELECT '数码', 'digital', '🎧', 1, NULL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'digital');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '耳机音箱', 'earbuds', 1, (SELECT id FROM categories WHERE slug = 'digital')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'earbuds');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '手机配件', 'accessories', 2, (SELECT id FROM categories WHERE slug = 'digital')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'accessories');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '平板电脑', 'tablets', 3, (SELECT id FROM categories WHERE slug = 'digital')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'tablets');

INSERT INTO categories (name, slug, icon, sort, parent_id)
SELECT '家电', 'appliance', '🔌', 2, NULL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'appliance');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '厨房电器', 'kitchen', 1, (SELECT id FROM categories WHERE slug = 'appliance')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'kitchen');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '生活电器', 'living', 2, (SELECT id FROM categories WHERE slug = 'appliance')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'living');

INSERT INTO categories (name, slug, icon, sort, parent_id)
SELECT '日用', 'home', '🧺', 3, NULL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'home');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '杯壶餐具', 'tableware', 1, (SELECT id FROM categories WHERE slug = 'home')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'tableware');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '家居布艺', 'textile', 2, (SELECT id FROM categories WHERE slug = 'home')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'textile');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '清洁收纳', 'storage', 3, (SELECT id FROM categories WHERE slug = 'home')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'storage');

INSERT INTO categories (name, slug, icon, sort, parent_id)
SELECT '美妆', 'beauty', '🧴', 4, NULL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'beauty');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '护肤', 'skincare', 1, (SELECT id FROM categories WHERE slug = 'beauty')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'skincare');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '香氛', 'fragrance', 2, (SELECT id FROM categories WHERE slug = 'beauty')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'fragrance');

INSERT INTO categories (name, slug, icon, sort, parent_id)
SELECT '食品', 'food', '☕', 5, NULL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'food');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '咖啡冲饮', 'coffee', 1, (SELECT id FROM categories WHERE slug = 'food')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'coffee');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '零食', 'snacks', 2, (SELECT id FROM categories WHERE slug = 'food')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'snacks');

INSERT INTO categories (name, slug, icon, sort, parent_id)
SELECT '服饰', 'apparel', '👕', 6, NULL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'apparel');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '女装', 'women', 1, (SELECT id FROM categories WHERE slug = 'apparel')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'women');

INSERT INTO categories (name, slug, sort, parent_id)
SELECT '配饰', 'bags', 2, (SELECT id FROM categories WHERE slug = 'apparel')
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'bags');

-- ---------- 4. 商品 + 规格 + SKU + 参数 ----------
-- 无线降噪耳机 KR Air
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '无线降噪耳机 KR Air', '40mm 动圈 · 38h 续航 · 自适应降噪', '双麦克风通话降噪，支持多点连接，充电 10 分钟使用 5 小时。', '/images/product-placeholder.svg',
       (SELECT id FROM categories WHERE slug = 'earbuds'),
       (SELECT id FROM brands WHERE name = 'KR AUDIO'), 1, 1,
       131, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '无线降噪耳机 KR Air');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 0 FROM products WHERE name = '无线降噪耳机 KR Air'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');
INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '版本', 1 FROM products WHERE name = '无线降噪耳机 KR Air'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '版本');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '曜石黑', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '无线降噪耳机 KR Air' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '曜石黑');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '云雾白', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '无线降噪耳机 KR Air' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '云雾白');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '标准版', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '无线降噪耳机 KR Air' AND g.name = '版本'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '标准版');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '长续航版', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '无线降噪耳机 KR Air' AND g.name = '版本'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '长续航版');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', LEAST(v0.id, v1.id) , GREATEST(v0.id, v1.id)), '曜石黑 / 标准版', 399.00, 120, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '曜石黑'
  JOIN product_spec_value v1 ON v1.product_id = p.id AND v1.spec_value = '标准版'
 WHERE p.name = '无线降噪耳机 KR Air'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '曜石黑 / 标准版');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '无线降噪耳机 KR Air' AND s.spec_text = '曜石黑 / 标准版'
   AND v.spec_value IN ('曜石黑', '标准版')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', LEAST(v0.id, v1.id) , GREATEST(v0.id, v1.id)), '曜石黑 / 长续航版', 469.00, 60, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '曜石黑'
  JOIN product_spec_value v1 ON v1.product_id = p.id AND v1.spec_value = '长续航版'
 WHERE p.name = '无线降噪耳机 KR Air'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '曜石黑 / 长续航版');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '无线降噪耳机 KR Air' AND s.spec_text = '曜石黑 / 长续航版'
   AND v.spec_value IN ('曜石黑', '长续航版')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', LEAST(v0.id, v1.id) , GREATEST(v0.id, v1.id)), '云雾白 / 标准版', 399.00, 90, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '云雾白'
  JOIN product_spec_value v1 ON v1.product_id = p.id AND v1.spec_value = '标准版'
 WHERE p.name = '无线降噪耳机 KR Air'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '云雾白 / 标准版');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '无线降噪耳机 KR Air' AND s.spec_text = '云雾白 / 标准版'
   AND v.spec_value IN ('云雾白', '标准版')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', LEAST(v0.id, v1.id) , GREATEST(v0.id, v1.id)), '云雾白 / 长续航版', 469.00, 35, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '云雾白'
  JOIN product_spec_value v1 ON v1.product_id = p.id AND v1.spec_value = '长续航版'
 WHERE p.name = '无线降噪耳机 KR Air'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '云雾白 / 长续航版');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '无线降噪耳机 KR Air' AND s.spec_text = '云雾白 / 长续航版'
   AND v.spec_value IN ('云雾白', '长续航版')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '单元', '40mm 动圈', 0, 1 FROM products WHERE name = '无线降噪耳机 KR Air'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '单元');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '续航', '标准版 28h / 长续航版 38h', 1, 1 FROM products WHERE name = '无线降噪耳机 KR Air'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '续航');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '降噪深度', '-42dB', 2, 1 FROM products WHERE name = '无线降噪耳机 KR Air'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '降噪深度');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '重量', '单耳 4.6g', 3, 1 FROM products WHERE name = '无线降噪耳机 KR Air'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '重量');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '无线降噪耳机 KR Air';

-- 折叠手机支架
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '折叠手机支架', '铝合金 · 横竖两用 · 可调角度', '铝合金一体成型，硅胶防滑垫，支持 4-13 寸设备。', '/images/products/phonestand.jpg',
       (SELECT id FROM categories WHERE slug = 'accessories'),
       (SELECT id FROM brands WHERE name = 'NORD'), 1, 1,
       82, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '折叠手机支架');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 0 FROM products WHERE name = '折叠手机支架'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '银色', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '折叠手机支架' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '银色');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '深空灰', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '折叠手机支架' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '深空灰');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '银色', 39.00, 200, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '银色'
 WHERE p.name = '折叠手机支架'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '银色');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '折叠手机支架' AND s.spec_text = '银色'
   AND v.spec_value IN ('银色')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '深空灰', 39.00, 180, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '深空灰'
 WHERE p.name = '折叠手机支架'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '深空灰');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '折叠手机支架' AND s.spec_text = '深空灰'
   AND v.spec_value IN ('深空灰')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '铝合金 + 硅胶', 0, 1 FROM products WHERE name = '折叠手机支架'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '适配', '4-13 寸', 1, 1 FROM products WHERE name = '折叠手机支架'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '适配');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '角度', '0-135°', 2, 1 FROM products WHERE name = '折叠手机支架'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '角度');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '折叠手机支架';

-- 大尺寸桌垫
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '大尺寸桌垫', '800×300mm · 防滑橡胶底', '细面织物表层，鼠标移动顺滑，边缘锁边不脱线。', '/images/products/mousepad.jpg',
       (SELECT id FROM categories WHERE slug = 'accessories'),
       (SELECT id FROM brands WHERE name = 'NORD'), 1, 1,
       75, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '大尺寸桌垫');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '尺寸', 0 FROM products WHERE name = '大尺寸桌垫'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '尺寸');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '600×300mm', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '大尺寸桌垫' AND g.name = '尺寸'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '600×300mm');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '800×300mm', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '大尺寸桌垫' AND g.name = '尺寸'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '800×300mm');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '600×300mm', 35.00, 150, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '600×300mm'
 WHERE p.name = '大尺寸桌垫'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '600×300mm');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '大尺寸桌垫' AND s.spec_text = '600×300mm'
   AND v.spec_value IN ('600×300mm')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '800×300mm', 45.00, 220, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '800×300mm'
 WHERE p.name = '大尺寸桌垫'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '800×300mm');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '大尺寸桌垫' AND s.spec_text = '800×300mm'
   AND v.spec_value IN ('800×300mm')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '织物 + 天然橡胶', 0, 1 FROM products WHERE name = '大尺寸桌垫'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '厚度', '3mm', 1, 1 FROM products WHERE name = '大尺寸桌垫'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '厚度');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '大尺寸桌垫';

-- 空气炸锅 KR Home 4L
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '空气炸锅 KR Home 4L', '少油少烟 · 双旋钮 · 可视窗', '4L 与 6L 两种容量，360° 热风循环，炸篮可拆洗。', '/images/product-placeholder.svg',
       (SELECT id FROM categories WHERE slug = 'kitchen'),
       (SELECT id FROM brands WHERE name = 'KR HOME'), 1, 1,
       145, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '空气炸锅 KR Home 4L');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '容量', 0 FROM products WHERE name = '空气炸锅 KR Home 4L'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '容量');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '4L', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '空气炸锅 KR Home 4L' AND g.name = '容量'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '4L');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '6L', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '空气炸锅 KR Home 4L' AND g.name = '容量'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '6L');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '4L', 259.00, 80, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '4L'
 WHERE p.name = '空气炸锅 KR Home 4L'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '4L');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '空气炸锅 KR Home 4L' AND s.spec_text = '4L'
   AND v.spec_value IN ('4L')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '6L', 329.00, 45, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '6L'
 WHERE p.name = '空气炸锅 KR Home 4L'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '6L');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '空气炸锅 KR Home 4L' AND s.spec_text = '6L'
   AND v.spec_value IN ('6L')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '功率', '1400W', 0, 1 FROM products WHERE name = '空气炸锅 KR Home 4L'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '功率');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '控温范围', '80-200℃', 1, 1 FROM products WHERE name = '空气炸锅 KR Home 4L'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '控温范围');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '定时', '0-60 分钟', 2, 1 FROM products WHERE name = '空气炸锅 KR Home 4L'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '定时');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '炸篮', '不粘涂层可拆洗', 3, 1 FROM products WHERE name = '空气炸锅 KR Home 4L'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '炸篮');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '空气炸锅 KR Home 4L';

-- 恒温电水壶
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '恒温电水壶', '1.5L · 六段控温 · 保温 12 小时', '304 不锈钢内胆，316 加热盘，支持 40-100℃ 分段控温。', '/images/product-placeholder.svg',
       (SELECT id FROM categories WHERE slug = 'living'),
       (SELECT id FROM brands WHERE name = 'KR HOME'), 1, 1,
       75, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '恒温电水壶');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '容量', 0 FROM products WHERE name = '恒温电水壶'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '容量');
INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 1 FROM products WHERE name = '恒温电水壶'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '1.5L', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '恒温电水壶' AND g.name = '容量'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '1.5L');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '暖白', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '恒温电水壶' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '暖白');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', LEAST(v0.id, v1.id) , GREATEST(v0.id, v1.id)), '1.5L / 暖白', 199.00, 60, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '1.5L'
  JOIN product_spec_value v1 ON v1.product_id = p.id AND v1.spec_value = '暖白'
 WHERE p.name = '恒温电水壶'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '1.5L / 暖白');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '恒温电水壶' AND s.spec_text = '1.5L / 暖白'
   AND v.spec_value IN ('1.5L', '暖白')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '容量', '1.5L', 0, 1 FROM products WHERE name = '恒温电水壶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '容量');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '功率', '1800W', 1, 1 FROM products WHERE name = '恒温电水壶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '功率');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '控温', '40/55/70/85/90/100℃', 2, 1 FROM products WHERE name = '恒温电水壶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '控温');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '保温', '12 小时', 3, 1 FROM products WHERE name = '恒温电水壶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '保温');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '恒温电水壶';

-- 陶瓷马克杯
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '陶瓷马克杯', '350ml · 可微波 · 附杯垫', '高温釉面，杯口打磨圆润，杯碟一体收纳。', '/images/products/mug.jpg',
       (SELECT id FROM categories WHERE slug = 'tableware'),
       (SELECT id FROM brands WHERE name = 'OUSHI'), 1, 1,
       75, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '陶瓷马克杯');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 0 FROM products WHERE name = '陶瓷马克杯'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '暖白', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '陶瓷马克杯' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '暖白');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '雾粉', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '陶瓷马克杯' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '雾粉');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '暖白', 49.00, 300, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '暖白'
 WHERE p.name = '陶瓷马克杯'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '暖白');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '陶瓷马克杯' AND s.spec_text = '暖白'
   AND v.spec_value IN ('暖白')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '雾粉', 49.00, 260, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '雾粉'
 WHERE p.name = '陶瓷马克杯'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '雾粉');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '陶瓷马克杯' AND s.spec_text = '雾粉'
   AND v.spec_value IN ('雾粉')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '容量', '350ml', 0, 1 FROM products WHERE name = '陶瓷马克杯'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '容量');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '骨瓷', 1, 1 FROM products WHERE name = '陶瓷马克杯'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '适用', '微波炉 / 洗碗机', 2, 1 FROM products WHERE name = '陶瓷马克杯'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '适用');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '陶瓷马克杯';

-- 真空保温杯
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '真空保温杯', '12 小时保温 · 500ml / 750ml', '316 不锈钢内胆，一键弹盖，杯身防滑喷涂。', '/images/products/bottle.jpg',
       (SELECT id FROM categories WHERE slug = 'tableware'),
       (SELECT id FROM brands WHERE name = 'OUSHI'), 1, 1,
       75, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '真空保温杯');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '容量', 0 FROM products WHERE name = '真空保温杯'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '容量');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '500ml', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '真空保温杯' AND g.name = '容量'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '500ml');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '750ml', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '真空保温杯' AND g.name = '容量'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '750ml');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '500ml', 69.00, 180, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '500ml'
 WHERE p.name = '真空保温杯'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '500ml');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '真空保温杯' AND s.spec_text = '500ml'
   AND v.spec_value IN ('500ml')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '750ml', 89.00, 120, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '750ml'
 WHERE p.name = '真空保温杯'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '750ml');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '真空保温杯' AND s.spec_text = '750ml'
   AND v.spec_value IN ('750ml')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '内胆', '316 不锈钢', 0, 1 FROM products WHERE name = '真空保温杯'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '内胆');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '保温', '12 小时', 1, 1 FROM products WHERE name = '真空保温杯'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '保温');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '保冷', '24 小时', 2, 1 FROM products WHERE name = '真空保温杯'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '保冷');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '真空保温杯';

-- 毛绒玩偶
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '毛绒玩偶', '约 30cm / 50cm · 亲肤短绒', '圆润造型，填充饱满，可机洗。', '/images/products/plush.jpg',
       (SELECT id FROM categories WHERE slug = 'textile'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       68, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '毛绒玩偶');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '尺寸', 0 FROM products WHERE name = '毛绒玩偶'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '尺寸');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '30cm', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '毛绒玩偶' AND g.name = '尺寸'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '30cm');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '50cm', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '毛绒玩偶' AND g.name = '尺寸'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '50cm');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '30cm', 89.00, 200, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '30cm'
 WHERE p.name = '毛绒玩偶'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '30cm');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '毛绒玩偶' AND s.spec_text = '30cm'
   AND v.spec_value IN ('30cm')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '50cm', 149.00, 80, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '50cm'
 WHERE p.name = '毛绒玩偶'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '50cm');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '毛绒玩偶' AND s.spec_text = '50cm'
   AND v.spec_value IN ('50cm')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '面料', '短绒', 0, 1 FROM products WHERE name = '毛绒玩偶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '面料');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '填充', '聚酯纤维', 1, 1 FROM products WHERE name = '毛绒玩偶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '填充');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '清洗', '可机洗', 2, 1 FROM products WHERE name = '毛绒玩偶'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '清洗');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '毛绒玩偶';

-- 方形抱枕靠垫
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '方形抱枕靠垫', '45cm / 60cm · 一枕两面', '高回弹填充，外套可拆洗，办公室与沙发两用。', '/images/products/pillow.jpg',
       (SELECT id FROM categories WHERE slug = 'textile'),
       (SELECT id FROM brands WHERE name = 'OUSHI'), 1, 1,
       82, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '方形抱枕靠垫');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '尺寸', 0 FROM products WHERE name = '方形抱枕靠垫'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '尺寸');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '45cm', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '方形抱枕靠垫' AND g.name = '尺寸'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '45cm');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '60cm', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '方形抱枕靠垫' AND g.name = '尺寸'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '60cm');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '45cm', 59.00, 150, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '45cm'
 WHERE p.name = '方形抱枕靠垫'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '45cm');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '方形抱枕靠垫' AND s.spec_text = '45cm'
   AND v.spec_value IN ('45cm')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '60cm', 79.00, 90, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '60cm'
 WHERE p.name = '方形抱枕靠垫'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '60cm');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '方形抱枕靠垫' AND s.spec_text = '60cm'
   AND v.spec_value IN ('60cm')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '外套', '棉麻混纺', 0, 1 FROM products WHERE name = '方形抱枕靠垫'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '外套');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '填充', '高回弹棉', 1, 1 FROM products WHERE name = '方形抱枕靠垫'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '填充');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '清洗', '外套可拆洗', 2, 1 FROM products WHERE name = '方形抱枕靠垫'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '清洗');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '方形抱枕靠垫';

-- 帆布托特包
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '帆布托特包', '加厚帆布 · 可装 13 寸笔记本', '内置隔层与拉链袋，肩带加宽减压。', '/images/products/tote.jpg',
       (SELECT id FROM categories WHERE slug = 'bags'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       75, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '帆布托特包');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 0 FROM products WHERE name = '帆布托特包'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '米白', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '帆布托特包' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '米白');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '墨黑', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '帆布托特包' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '墨黑');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '米白', 79.00, 160, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '米白'
 WHERE p.name = '帆布托特包'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '米白');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '帆布托特包' AND s.spec_text = '米白'
   AND v.spec_value IN ('米白')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '墨黑', 79.00, 140, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '墨黑'
 WHERE p.name = '帆布托特包'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '墨黑');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '帆布托特包' AND s.spec_text = '墨黑'
   AND v.spec_value IN ('墨黑')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '16 安加厚帆布', 0, 1 FROM products WHERE name = '帆布托特包'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '容量', '约 12L', 1, 1 FROM products WHERE name = '帆布托特包'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '容量');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '内袋', '1 个拉链 + 2 个隔层', 2, 1 FROM products WHERE name = '帆布托特包'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '内袋');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '帆布托特包';

-- 联名纯棉 T 恤
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '联名纯棉 T 恤', '宽松版型 · 正面大图案印花', '260g 精梳棉，落肩剪裁，水洗不易变形。', '/images/products/tshirt.jpg',
       (SELECT id FROM categories WHERE slug = 'women'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       96, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '联名纯棉 T 恤');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '尺码', 0 FROM products WHERE name = '联名纯棉 T 恤'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '尺码');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, 'S', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '联名纯棉 T 恤' AND g.name = '尺码'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = 'S');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, 'M', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '联名纯棉 T 恤' AND g.name = '尺码'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = 'M');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, 'L', 2
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '联名纯棉 T 恤' AND g.name = '尺码'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = 'L');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, 'XL', 3
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '联名纯棉 T 恤' AND g.name = '尺码'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = 'XL');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), 'S', 99.00, 60, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = 'S'
 WHERE p.name = '联名纯棉 T 恤'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = 'S');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '联名纯棉 T 恤' AND s.spec_text = 'S'
   AND v.spec_value IN ('S')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), 'M', 99.00, 120, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = 'M'
 WHERE p.name = '联名纯棉 T 恤'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = 'M');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '联名纯棉 T 恤' AND s.spec_text = 'M'
   AND v.spec_value IN ('M')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), 'L', 99.00, 100, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = 'L'
 WHERE p.name = '联名纯棉 T 恤'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = 'L');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '联名纯棉 T 恤' AND s.spec_text = 'L'
   AND v.spec_value IN ('L')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), 'XL', 99.00, 40, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = 'XL'
 WHERE p.name = '联名纯棉 T 恤'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = 'XL');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '联名纯棉 T 恤' AND s.spec_text = 'XL'
   AND v.spec_value IN ('XL')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '面料', '260g 精梳棉', 0, 1 FROM products WHERE name = '联名纯棉 T 恤'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '面料');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '版型', '宽松落肩', 1, 1 FROM products WHERE name = '联名纯棉 T 恤'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '版型');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '洗涤', '机洗冷水', 2, 1 FROM products WHERE name = '联名纯棉 T 恤'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '洗涤');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '联名纯棉 T 恤';

-- 硬顶棒球帽
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '硬顶棒球帽', '可调节帽围 · 刺绣图案', '硬顶立体版型，帽檐定型，后扣可调 54-60cm。', '/images/products/cap.jpg',
       (SELECT id FROM categories WHERE slug = 'bags'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       75, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '硬顶棒球帽');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 0 FROM products WHERE name = '硬顶棒球帽'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '黑色', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '硬顶棒球帽' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '黑色');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '米色', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '硬顶棒球帽' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '米色');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '黑色', 69.00, 150, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '黑色'
 WHERE p.name = '硬顶棒球帽'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '黑色');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '硬顶棒球帽' AND s.spec_text = '黑色'
   AND v.spec_value IN ('黑色')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '米色', 69.00, 110, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '米色'
 WHERE p.name = '硬顶棒球帽'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '米色');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '硬顶棒球帽' AND s.spec_text = '米色'
   AND v.spec_value IN ('米色')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '棉', 0, 1 FROM products WHERE name = '硬顶棒球帽'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '帽围', '54-60cm 可调', 1, 1 FROM products WHERE name = '硬顶棒球帽'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '帽围');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '版型', '硬顶立体', 2, 1 FROM products WHERE name = '硬顶棒球帽'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '版型');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '硬顶棒球帽';

-- 精梳棉中筒袜
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '精梳棉中筒袜', '三双装 · 透气不勒脚', '袜口罗纹收口，足底加厚缓冲。', '/images/products/socks.jpg',
       (SELECT id FROM categories WHERE slug = 'bags'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       82, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '精梳棉中筒袜');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '颜色', 0 FROM products WHERE name = '精梳棉中筒袜'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '颜色');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '白色', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '精梳棉中筒袜' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '白色');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '黑色', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '精梳棉中筒袜' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '黑色');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '灰色', 2
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '精梳棉中筒袜' AND g.name = '颜色'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '灰色');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '白色', 25.00, 300, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '白色'
 WHERE p.name = '精梳棉中筒袜'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '白色');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '精梳棉中筒袜' AND s.spec_text = '白色'
   AND v.spec_value IN ('白色')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '黑色', 25.00, 280, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '黑色'
 WHERE p.name = '精梳棉中筒袜'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '黑色');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '精梳棉中筒袜' AND s.spec_text = '黑色'
   AND v.spec_value IN ('黑色')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '灰色', 25.00, 150, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '灰色'
 WHERE p.name = '精梳棉中筒袜'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '灰色');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '精梳棉中筒袜' AND s.spec_text = '灰色'
   AND v.spec_value IN ('灰色')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '精梳棉', 0, 1 FROM products WHERE name = '精梳棉中筒袜'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '装量', '三双装', 1, 1 FROM products WHERE name = '精梳棉中筒袜'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '装量');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '袜高', '中筒', 2, 1 FROM products WHERE name = '精梳棉中筒袜'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '袜高');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '精梳棉中筒袜';

-- 珐琅金属徽章
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '珐琅金属徽章', '别针背扣 · 单枚 / 三枚装', '珐琅填色，边缘金属包边，背面安全别针。', '/images/products/badge.jpg',
       (SELECT id FROM categories WHERE slug = 'bags'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       82, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '珐琅金属徽章');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '规格', 0 FROM products WHERE name = '珐琅金属徽章'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '规格');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '单枚', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '珐琅金属徽章' AND g.name = '规格'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '单枚');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '三枚装', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '珐琅金属徽章' AND g.name = '规格'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '三枚装');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '单枚', 29.90, 400, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '单枚'
 WHERE p.name = '珐琅金属徽章'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '单枚');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '珐琅金属徽章' AND s.spec_text = '单枚'
   AND v.spec_value IN ('单枚')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '三枚装', 69.00, 120, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '三枚装'
 WHERE p.name = '珐琅金属徽章'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '三枚装');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '珐琅金属徽章' AND s.spec_text = '三枚装'
   AND v.spec_value IN ('三枚装')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '工艺', '珐琅填色', 0, 1 FROM products WHERE name = '珐琅金属徽章'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '工艺');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '尺寸', '约 30mm', 1, 1 FROM products WHERE name = '珐琅金属徽章'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '尺寸');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '背扣', '安全别针', 2, 1 FROM products WHERE name = '珐琅金属徽章'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '背扣');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '珐琅金属徽章';

-- 亚克力钥匙扣
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '亚克力钥匙扣', '双面高清印刷 · 单只 / 两只装', '3mm 亚克力，五金挂扣，图案双面覆膜。', '/images/products/keychain.jpg',
       (SELECT id FROM categories WHERE slug = 'bags'),
       (SELECT id FROM brands WHERE name = 'KR SELECT'), 1, 1,
       82, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '亚克力钥匙扣');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '规格', 0 FROM products WHERE name = '亚克力钥匙扣'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '规格');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '单只', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '亚克力钥匙扣' AND g.name = '规格'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '单只');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '两只装', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '亚克力钥匙扣' AND g.name = '规格'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '两只装');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '单只', 19.90, 500, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '单只'
 WHERE p.name = '亚克力钥匙扣'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '单只');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '亚克力钥匙扣' AND s.spec_text = '单只'
   AND v.spec_value IN ('单只')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '两只装', 35.00, 200, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '两只装'
 WHERE p.name = '亚克力钥匙扣'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '两只装');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '亚克力钥匙扣' AND s.spec_text = '两只装'
   AND v.spec_value IN ('两只装')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '材质', '亚克力 + 五金', 0, 1 FROM products WHERE name = '亚克力钥匙扣'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '材质');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '厚度', '3mm', 1, 1 FROM products WHERE name = '亚克力钥匙扣'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '厚度');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '印刷', '双面高清', 2, 1 FROM products WHERE name = '亚克力钥匙扣'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '印刷');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '亚克力钥匙扣';

-- 雪松白茶香氛蜡烛
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '雪松白茶香氛蜡烛', '大豆蜡 · 燃烧 40 小时', '双香型可选，无烟棉芯，玻璃杯可回收。', '/images/product-placeholder.svg',
       (SELECT id FROM categories WHERE slug = 'fragrance'),
       (SELECT id FROM brands WHERE name = 'YUKI'), 1, 1,
       96, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '雪松白茶香氛蜡烛');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '香型', 0 FROM products WHERE name = '雪松白茶香氛蜡烛'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '香型');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '雪松', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '雪松白茶香氛蜡烛' AND g.name = '香型'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '雪松');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '白茶', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '雪松白茶香氛蜡烛' AND g.name = '香型'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '白茶');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '雪松', 129.00, 80, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '雪松'
 WHERE p.name = '雪松白茶香氛蜡烛'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '雪松');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '雪松白茶香氛蜡烛' AND s.spec_text = '雪松'
   AND v.spec_value IN ('雪松')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '白茶', 129.00, 65, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '白茶'
 WHERE p.name = '雪松白茶香氛蜡烛'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '白茶');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '雪松白茶香氛蜡烛' AND s.spec_text = '白茶'
   AND v.spec_value IN ('白茶')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '蜡体', '大豆蜡', 0, 1 FROM products WHERE name = '雪松白茶香氛蜡烛'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '蜡体');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '燃烧时长', '约 40 小时', 1, 1 FROM products WHERE name = '雪松白茶香氛蜡烛'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '燃烧时长');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '净含量', '200g', 2, 1 FROM products WHERE name = '雪松白茶香氛蜡烛'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '净含量');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '雪松白茶香氛蜡烛';

-- 挂耳咖啡礼盒
INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)
SELECT '挂耳咖啡礼盒', '中深烘 · 10 片 / 20 片装', '云南保山豆，充氮锁鲜，冷萃热冲皆可。', '/images/product-placeholder.svg',
       (SELECT id FROM categories WHERE slug = 'coffee'),
       (SELECT id FROM brands WHERE name = 'YUKI'), 1, 1,
       82, NOW()
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '挂耳咖啡礼盒');

INSERT INTO product_spec_group (product_id, name, sort)
SELECT id, '规格', 0 FROM products WHERE name = '挂耳咖啡礼盒'
  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '规格');

INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '10 片装', 0
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '挂耳咖啡礼盒' AND g.name = '规格'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '10 片装');
INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)
SELECT g.id, g.product_id, '20 片装', 1
  FROM product_spec_group g JOIN products p ON p.id = g.product_id
 WHERE p.name = '挂耳咖啡礼盒' AND g.name = '规格'
   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '20 片装');

INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '10 片装', 79.00, 120, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '10 片装'
 WHERE p.name = '挂耳咖啡礼盒'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '10 片装');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '挂耳咖啡礼盒' AND s.spec_text = '10 片装'
   AND v.spec_value IN ('10 片装')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);
INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)
SELECT p.id, CONCAT_WS('-', v0.id), '20 片装', 148.00, 60, 1
  FROM products p
  JOIN product_spec_value v0 ON v0.product_id = p.id AND v0.spec_value = '20 片装'
 WHERE p.name = '挂耳咖啡礼盒'
   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '20 片装');
INSERT INTO product_sku_spec_value (sku_id, spec_value_id)
SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id
  JOIN product_spec_value v ON v.product_id = p.id
 WHERE p.name = '挂耳咖啡礼盒' AND s.spec_text = '20 片装'
   AND v.spec_value IN ('20 片装')
   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);

INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '产地', '云南保山', 0, 1 FROM products WHERE name = '挂耳咖啡礼盒'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '产地');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '烘焙度', '中深烘', 1, 1 FROM products WHERE name = '挂耳咖啡礼盒'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '烘焙度');
INSERT INTO product_params (product_id, name, param_value, sort, comparable)
SELECT id, '净含量', '10g / 片', 2, 1 FROM products WHERE name = '挂耳咖啡礼盒'
  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '净含量');

UPDATE products p SET
  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),
  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)
WHERE p.name = '挂耳咖啡礼盒';

-- ---------- 5. 优惠券模板（领券中心）----------
INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)
SELECT '新人无门槛券', 0, 5, 1000, 1000
WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '新人无门槛券');

INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)
SELECT '满100减20', 100, 20, 1000, 1000
WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '满100减20');

INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)
SELECT '满200减50', 200, 50, 1000, 1000
WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '满200减50');

