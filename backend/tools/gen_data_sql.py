# -*- coding: utf-8 -*-
"""生成 KR 商城 dev 演示数据 data.sql。

一次性脚本，产物提交到 src/main/resources/data.sql；后续调整演示数据时改本文件再重新生成。
"""
import io

OUT = r"D:\work\project\coding\kr-mall\backend\mall\src\main\resources\data.sql"
P = "product-placeholder.svg"

CATEGORIES = [
    # (一级名, slug, 图标, 排序, [(二级名, slug, 排序)])
    ("数码", "digital", "🎧", 1, [("耳机音箱", "earbuds", 1), ("手机配件", "accessories", 2), ("平板电脑", "tablets", 3)]),
    ("家电", "appliance", "🔌", 2, [("厨房电器", "kitchen", 1), ("生活电器", "living", 2)]),
    ("日用", "home", "🧺", 3, [("杯壶餐具", "tableware", 1), ("家居布艺", "textile", 2), ("清洁收纳", "storage", 3)]),
    ("美妆", "beauty", "🧴", 4, [("护肤", "skincare", 1), ("香氛", "fragrance", 2)]),
    ("食品", "food", "☕", 5, [("咖啡冲饮", "coffee", 1), ("零食", "snacks", 2)]),
    ("服饰", "apparel", "👕", 6, [("女装", "women", 1), ("配饰", "bags", 2)]),
]

BRANDS = [
    ("KR SELECT", "平台自有品牌，覆盖日用与服饰", 1),
    ("KR AUDIO", "声学产品线，专注降噪与续航", 2),
    ("KR HOME", "厨房与生活电器", 3),
    ("NORD", "北欧设计数码配件", 4),
    ("OUSHI", "日用器皿与织物", 5),
    ("YUKI", "香氛与个护", 6),
]

# (商品名, 卖点, 描述, 图片, 二级分类slug, 品牌, 规格 {组名: [值]}, [(规格值列表, 价格, 库存)], [(参数名, 参数值)])
PRODUCTS = [
    ("无线降噪耳机 KR Air", "40mm 动圈 · 38h 续航 · 自适应降噪", "双麦克风通话降噪，支持多点连接，充电 10 分钟使用 5 小时。",
     "/images/" + P, "earbuds", "KR AUDIO",
     {"颜色": ["曜石黑", "云雾白"], "版本": ["标准版", "长续航版"]},
     [(("曜石黑", "标准版"), "399.00", 120), (("曜石黑", "长续航版"), "469.00", 60),
      (("云雾白", "标准版"), "399.00", 90), (("云雾白", "长续航版"), "469.00", 35)],
     [("单元", "40mm 动圈"), ("续航", "标准版 28h / 长续航版 38h"), ("降噪深度", "-42dB"), ("重量", "单耳 4.6g")]),

    ("折叠手机支架", "铝合金 · 横竖两用 · 可调角度", "铝合金一体成型，硅胶防滑垫，支持 4-13 寸设备。",
     "/images/products/phonestand.jpg", "accessories", "NORD",
     {"颜色": ["银色", "深空灰"]},
     [(("银色",), "39.00", 200), (("深空灰",), "39.00", 180)],
     [("材质", "铝合金 + 硅胶"), ("适配", "4-13 寸"), ("角度", "0-135°")]),

    ("大尺寸桌垫", "800×300mm · 防滑橡胶底", "细面织物表层，鼠标移动顺滑，边缘锁边不脱线。",
     "/images/products/mousepad.jpg", "accessories", "NORD",
     {"尺寸": ["600×300mm", "800×300mm"]},
     [(("600×300mm",), "35.00", 150), (("800×300mm",), "45.00", 220)],
     [("材质", "织物 + 天然橡胶"), ("厚度", "3mm")]),

    ("空气炸锅 KR Home 4L", "少油少烟 · 双旋钮 · 可视窗", "4L 与 6L 两种容量，360° 热风循环，炸篮可拆洗。",
     "/images/" + P, "kitchen", "KR HOME",
     {"容量": ["4L", "6L"]},
     [(("4L",), "259.00", 80), (("6L",), "329.00", 45)],
     [("功率", "1400W"), ("控温范围", "80-200℃"), ("定时", "0-60 分钟"), ("炸篮", "不粘涂层可拆洗")]),

    ("恒温电水壶", "1.5L · 六段控温 · 保温 12 小时", "304 不锈钢内胆，316 加热盘，支持 40-100℃ 分段控温。",
     "/images/" + P, "living", "KR HOME",
     {"容量": ["1.5L"], "颜色": ["暖白"]},
     [(("1.5L", "暖白"), "199.00", 60)],
     [("容量", "1.5L"), ("功率", "1800W"), ("控温", "40/55/70/85/90/100℃"), ("保温", "12 小时")]),

    ("陶瓷马克杯", "350ml · 可微波 · 附杯垫", "高温釉面，杯口打磨圆润，杯碟一体收纳。",
     "/images/products/mug.jpg", "tableware", "OUSHI",
     {"颜色": ["暖白", "雾粉"]},
     [(("暖白",), "49.00", 300), (("雾粉",), "49.00", 260)],
     [("容量", "350ml"), ("材质", "骨瓷"), ("适用", "微波炉 / 洗碗机")]),

    ("真空保温杯", "12 小时保温 · 500ml / 750ml", "316 不锈钢内胆，一键弹盖，杯身防滑喷涂。",
     "/images/products/bottle.jpg", "tableware", "OUSHI",
     {"容量": ["500ml", "750ml"]},
     [(("500ml",), "69.00", 180), (("750ml",), "89.00", 120)],
     [("内胆", "316 不锈钢"), ("保温", "12 小时"), ("保冷", "24 小时")]),

    ("毛绒玩偶", "约 30cm / 50cm · 亲肤短绒", "圆润造型，填充饱满，可机洗。",
     "/images/products/plush.jpg", "textile", "KR SELECT",
     {"尺寸": ["30cm", "50cm"]},
     [(("30cm",), "89.00", 200), (("50cm",), "149.00", 80)],
     [("面料", "短绒"), ("填充", "聚酯纤维"), ("清洗", "可机洗")]),

    ("方形抱枕靠垫", "45cm / 60cm · 一枕两面", "高回弹填充，外套可拆洗，办公室与沙发两用。",
     "/images/products/pillow.jpg", "textile", "OUSHI",
     {"尺寸": ["45cm", "60cm"]},
     [(("45cm",), "59.00", 150), (("60cm",), "79.00", 90)],
     [("外套", "棉麻混纺"), ("填充", "高回弹棉"), ("清洗", "外套可拆洗")]),

    ("帆布托特包", "加厚帆布 · 可装 13 寸笔记本", "内置隔层与拉链袋，肩带加宽减压。",
     "/images/products/tote.jpg", "bags", "KR SELECT",
     {"颜色": ["米白", "墨黑"]},
     [(("米白",), "79.00", 160), (("墨黑",), "79.00", 140)],
     [("材质", "16 安加厚帆布"), ("容量", "约 12L"), ("内袋", "1 个拉链 + 2 个隔层")]),

    ("联名纯棉 T 恤", "宽松版型 · 正面大图案印花", "260g 精梳棉，落肩剪裁，水洗不易变形。",
     "/images/products/tshirt.jpg", "women", "KR SELECT",
     {"尺码": ["S", "M", "L", "XL"]},
     [(("S",), "99.00", 60), (("M",), "99.00", 120), (("L",), "99.00", 100), (("XL",), "99.00", 40)],
     [("面料", "260g 精梳棉"), ("版型", "宽松落肩"), ("洗涤", "机洗冷水")]),

    ("硬顶棒球帽", "可调节帽围 · 刺绣图案", "硬顶立体版型，帽檐定型，后扣可调 54-60cm。",
     "/images/products/cap.jpg", "bags", "KR SELECT",
     {"颜色": ["黑色", "米色"]},
     [(("黑色",), "69.00", 150), (("米色",), "69.00", 110)],
     [("材质", "棉"), ("帽围", "54-60cm 可调"), ("版型", "硬顶立体")]),

    ("精梳棉中筒袜", "三双装 · 透气不勒脚", "袜口罗纹收口，足底加厚缓冲。",
     "/images/products/socks.jpg", "bags", "KR SELECT",
     {"颜色": ["白色", "黑色", "灰色"]},
     [(("白色",), "25.00", 300), (("黑色",), "25.00", 280), (("灰色",), "25.00", 150)],
     [("材质", "精梳棉"), ("装量", "三双装"), ("袜高", "中筒")]),

    ("珐琅金属徽章", "别针背扣 · 单枚 / 三枚装", "珐琅填色，边缘金属包边，背面安全别针。",
     "/images/products/badge.jpg", "bags", "KR SELECT",
     {"规格": ["单枚", "三枚装"]},
     [(("单枚",), "29.90", 400), (("三枚装",), "69.00", 120)],
     [("工艺", "珐琅填色"), ("尺寸", "约 30mm"), ("背扣", "安全别针")]),

    ("亚克力钥匙扣", "双面高清印刷 · 单只 / 两只装", "3mm 亚克力，五金挂扣，图案双面覆膜。",
     "/images/products/keychain.jpg", "bags", "KR SELECT",
     {"规格": ["单只", "两只装"]},
     [(("单只",), "19.90", 500), (("两只装",), "35.00", 200)],
     [("材质", "亚克力 + 五金"), ("厚度", "3mm"), ("印刷", "双面高清")]),

    ("雪松白茶香氛蜡烛", "大豆蜡 · 燃烧 40 小时", "双香型可选，无烟棉芯，玻璃杯可回收。",
     "/images/" + P, "fragrance", "YUKI",
     {"香型": ["雪松", "白茶"]},
     [(("雪松",), "129.00", 80), (("白茶",), "129.00", 65)],
     [("蜡体", "大豆蜡"), ("燃烧时长", "约 40 小时"), ("净含量", "200g")]),

    ("挂耳咖啡礼盒", "中深烘 · 10 片 / 20 片装", "云南保山豆，充氮锁鲜，冷萃热冲皆可。",
     "/images/" + P, "coffee", "YUKI",
     {"规格": ["10 片装", "20 片装"]},
     [(("10 片装",), "79.00", 120), (("20 片装",), "148.00", 60)],
     [("产地", "云南保山"), ("烘焙度", "中深烘"), ("净含量", "10g / 片")]),
]


def esc(text):
    return text.replace("'", "''")


def main():
    out = io.StringIO()
    w = out.write

    w("-- =====================================================\n")
    w("-- KR 商城 · dev 演示数据（综合百货自营 + 多规格 SKU）\n")
    w("--\n")
    w("-- 本文件由 backend/tools/gen_data_sql.py 生成，不要手改；调整演示数据请改生成脚本后重新生成。\n")
    w("--\n")
    w("-- 【仅限 dev profile 加载】\n")
    w("--   1) 由 application-dev.yml 显式开启；默认配置与 prod profile 均为 never，不会执行；\n")
    w("--   2) 不要与 prod 同时激活 profile（prod,dev 会让 dev 生效）；\n")
    w("--   3) 演示账号的 BCrypt 哈希仅对应本地开发口令，生产库不得存在这些账号；\n")
    w("--   4) 商品演示图来自 Pexels（Pexels License），仅用于开发演示；生产请替换为自有商品图；\n")
    w("--   5) 所有插入以名字/组合为幂等键，重复启动不会产生重复数据。\n")
    w("-- =====================================================\n\n")

    # 店铺与账号
    w("-- ---------- 1. 店铺与演示账号 ----------\n")
    w("INSERT INTO shops (id, name, description, status)\n")
    w("SELECT 1, 'KR 自营旗舰店', '平台自营仓库直发，全场包邮', 'ACTIVE'\n")
    w("WHERE NOT EXISTS (SELECT 1 FROM shops WHERE id = 1);\n\n")
    w("-- 口令哈希对应本地开发口令，生产库不得存在\n")
    w("INSERT INTO users (username, password, nickname, role, status)\n")
    w("SELECT 'admin', '$2a$12$E46dGpxq.z37SYrGfMqByOFGs4neR1/.8q5cja/Vy8AjKVPM1w8ga', '超级管理员', 'ADMIN', 'ACTIVE'\n")
    w("WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');\n\n")
    w("INSERT INTO users (username, password, nickname, role, shop_id, status)\n")
    w("SELECT 'merchant', '$2a$12$0y4Xaw53faT8WdvMDG7pn.GArH5IPl8bB8dyyyn3D1f9rM8.S0cgi', '自营店长', 'MERCHANT', 1, 'ACTIVE'\n")
    w("WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'merchant');\n\n")
    w("INSERT INTO users (username, password, nickname, role, status)\n")
    w("SELECT 'buyer', '$2a$12$cllw6pwoBWZ8XgCo.PNtZ.h4hsWIIOIcpzwFqQfosOaEAwIrNqh02', '演示买家', 'USER', 'ACTIVE'\n")
    w("WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'buyer');\n\n")

    # 品牌
    w("-- ---------- 2. 品牌 ----------\n")
    for name, desc, sort in BRANDS:
        w(f"INSERT INTO brands (name, description, sort, status)\n")
        w(f"SELECT '{esc(name)}', '{esc(desc)}', {sort}, 'ACTIVE'\n")
        w(f"WHERE NOT EXISTS (SELECT 1 FROM brands WHERE name = '{esc(name)}');\n\n")

    # 分类
    w("-- ---------- 3. 两级分类（一级为频道，商品挂二级）----------\n")
    for name, slug, icon, sort, children in CATEGORIES:
        w(f"INSERT INTO categories (name, slug, icon, sort, parent_id)\n")
        w(f"SELECT '{esc(name)}', '{slug}', '{icon}', {sort}, NULL\n")
        w(f"WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = '{slug}');\n\n")
        for idx, (cname, cslug, csort) in enumerate(children, start=1):
            w(f"INSERT INTO categories (name, slug, sort, parent_id)\n")
            w(f"SELECT '{esc(cname)}', '{cslug}', {csort}, (SELECT id FROM categories WHERE slug = '{slug}')\n")
            w(f"WHERE NOT EXISTS (SELECT 1 FROM categories WHERE slug = '{cslug}');\n\n")

    # 商品
    w("-- ---------- 4. 商品 + 规格 + SKU + 参数 ----------\n")
    for name, sub, desc, image, cat_slug, brand, specs, skus, params in PRODUCTS:
        w(f"-- {name}\n")
        w("INSERT INTO products (name, sub_title, description, image_url, category_id, brand_id, shop_id, active, sales, created_at)\n")
        w(f"SELECT '{esc(name)}', '{esc(sub)}', '{esc(desc)}', '{image}',\n")
        w(f"       (SELECT id FROM categories WHERE slug = '{cat_slug}'),\n")
        w(f"       (SELECT id FROM brands WHERE name = '{esc(brand)}'), 1, 1,\n")
        w(f"       {40 + (len(name) * 7) % 260}, NOW()\n")
        w(f"WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = '{esc(name)}');\n\n")

        for gsort, (gname, values) in enumerate(specs.items()):
            w("INSERT INTO product_spec_group (product_id, name, sort)\n")
            w(f"SELECT id, '{esc(gname)}', {gsort} FROM products WHERE name = '{esc(name)}'\n")
            w(f"  AND NOT EXISTS (SELECT 1 FROM product_spec_group g WHERE g.product_id = products.id AND g.name = '{esc(gname)}');\n")
        w("\n")
        for gname, values in specs.items():
            for vsort, value in enumerate(values):
                w("INSERT INTO product_spec_value (group_id, product_id, spec_value, sort)\n")
                w(f"SELECT g.id, g.product_id, '{esc(value)}', {vsort}\n")
                w(f"  FROM product_spec_group g JOIN products p ON p.id = g.product_id\n")
                w(f" WHERE p.name = '{esc(name)}' AND g.name = '{esc(gname)}'\n")
                w(f"   AND NOT EXISTS (SELECT 1 FROM product_spec_value v WHERE v.group_id = g.id AND v.spec_value = '{esc(value)}');\n")
        w("\n")

        for values, price, stock in skus:
            text = " / ".join(values)
            # spec_key：规格值 ID 升序拼接
            joins = "".join(f"  JOIN product_spec_value v{i} ON v{i}.product_id = p.id AND v{i}.spec_value = '{esc(v)}'\n"
                            for i, v in enumerate(values))
            ids = ", ".join(f"v{i}.id" for i in range(len(values)))
            key_expr = ids if len(values) == 1 else f"LEAST({ids}) , GREATEST({ids})"
            w("INSERT INTO product_sku (product_id, spec_key, spec_text, price, stock, active)\n")
            w("SELECT p.id, CONCAT_WS('-', " + key_expr + f"), '{esc(text)}', {price}, {stock}, 1\n")
            w(f"  FROM products p\n{joins}")
            w(f" WHERE p.name = '{esc(name)}'\n")
            w(f"   AND NOT EXISTS (SELECT 1 FROM product_sku s WHERE s.product_id = p.id AND s.spec_text = '{esc(text)}');\n")
            # 关联表
            w("INSERT INTO product_sku_spec_value (sku_id, spec_value_id)\n")
            w("SELECT s.id, v.id FROM product_sku s JOIN products p ON p.id = s.product_id\n")
            w("  JOIN product_spec_value v ON v.product_id = p.id\n")
            w(f" WHERE p.name = '{esc(name)}' AND s.spec_text = '{esc(text)}'\n")
            w("   AND v.spec_value IN (" + ", ".join(f"'{esc(v)}'" for v in values) + ")\n")
            w("   AND NOT EXISTS (SELECT 1 FROM product_sku_spec_value x WHERE x.sku_id = s.id AND x.spec_value_id = v.id);\n")
        w("\n")

        for psort, (pname, pvalue) in enumerate(params):
            w("INSERT INTO product_params (product_id, name, param_value, sort, comparable)\n")
            w(f"SELECT id, '{esc(pname)}', '{esc(pvalue)}', {psort}, 1 FROM products WHERE name = '{esc(name)}'\n")
            w(f"  AND NOT EXISTS (SELECT 1 FROM product_params x WHERE x.product_id = products.id AND x.name = '{esc(pname)}');\n")
        w("\n")

        # 聚合
        w("UPDATE products p SET\n")
        w("  min_price = (SELECT COALESCE(MIN(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),\n")
        w("  max_price = (SELECT COALESCE(MAX(price), 0) FROM product_sku WHERE product_id = p.id AND active = 1),\n")
        w("  total_stock = (SELECT COALESCE(SUM(stock), 0) FROM product_sku WHERE product_id = p.id AND active = 1)\n")
        w(f"WHERE p.name = '{esc(name)}';\n\n")

    # 优惠券
    w("-- ---------- 5. 优惠券模板（领券中心）----------\n")
    for cname, min_amount, discount in [("新人无门槛券", 0, 5), ("满100减20", 100, 20), ("满200减50", 200, 50)]:
        w("INSERT INTO coupons (name, min_amount, discount_amount, total_count, remain_count)\n")
        w(f"SELECT '{cname}', {min_amount}, {discount}, 1000, 1000\n")
        w(f"WHERE NOT EXISTS (SELECT 1 FROM coupons WHERE name = '{cname}');\n\n")

    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write(out.getvalue())
    print("written", OUT, len(out.getvalue().splitlines()), "lines")


main()
