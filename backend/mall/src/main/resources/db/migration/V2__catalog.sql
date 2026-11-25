-- =====================================================================
-- KR 商城 · V2 目录与 SKU 结构
--
-- 新增：品牌、规格组、规格值、SKU、SKU 值关联、商品参数
-- 扩展：products 的品牌/价格区间/聚合库存/销量，categories 两级分类与 slug
--
-- 说明：
--   1) 本版本只加结构，不改动既有列，P2 阶段旧链路不受影响；
--   2) products.price / stock 到 V3 才删除，届时业务已全部切到 SKU；
--   3) categories.slug 暂时允许为空，由 P3 的演示数据与后台录入填充。
-- =====================================================================

CREATE TABLE brands (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(50)  NOT NULL,
  logo        VARCHAR(500) DEFAULT NULL,
  description VARCHAR(500) DEFAULT NULL,
  sort        INT          NOT NULL DEFAULT 0,
  status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  created_at  DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_brands_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 规格组：「颜色」「容量」
CREATE TABLE product_spec_group (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  product_id BIGINT      NOT NULL,
  name       VARCHAR(30) NOT NULL,
  sort       INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_psg_product_name (product_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 规格值：「黑」「128GB」。product_id 冗余，便于按商品批量清理
CREATE TABLE product_spec_value (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  group_id   BIGINT      NOT NULL,
  product_id BIGINT      NOT NULL,
  spec_value VARCHAR(50) NOT NULL,
  sort       INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_psv_group_value (group_id, spec_value),
  KEY idx_psv_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- SKU：一个规格值组合一行，价格为权威值
CREATE TABLE product_sku (
  id         BIGINT        NOT NULL AUTO_INCREMENT,
  product_id BIGINT        NOT NULL,
  spec_key   VARCHAR(191)  NOT NULL,   -- 规格值 ID 升序 '-' 连接，唯一组合键
  spec_text  VARCHAR(255)  NOT NULL,   -- 「黑 / 128GB」，下单快照展示
  price      DECIMAL(10,2) NOT NULL,
  stock      INT           NOT NULL DEFAULT 0,
  image_url  VARCHAR(500)  DEFAULT NULL,
  active     BIT(1)        NOT NULL DEFAULT b'1',
  version    BIGINT        NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sku_product_spec (product_id, spec_key),
  KEY idx_sku_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- SKU 与规格值的关联：筛选与 facet 统计靠它跨 SKU 查询
CREATE TABLE product_sku_spec_value (
  sku_id        BIGINT NOT NULL,
  spec_value_id BIGINT NOT NULL,
  PRIMARY KEY (sku_id, spec_value_id),
  KEY idx_ssv_value (spec_value_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 商品参数：详情参数表与对比表
CREATE TABLE product_params (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  product_id BIGINT       NOT NULL,
  name       VARCHAR(50)  NOT NULL,
  param_value VARCHAR(255) NOT NULL,
  sort       INT          NOT NULL DEFAULT 0,
  comparable BIT(1)       NOT NULL DEFAULT b'1',
  PRIMARY KEY (id),
  UNIQUE KEY uk_params_product_name (product_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 扩展既有表
-- ---------------------------------------------------------------

ALTER TABLE products
  ADD COLUMN brand_id    BIGINT        DEFAULT NULL,
  ADD COLUMN sub_title   VARCHAR(100)  DEFAULT NULL,
  ADD COLUMN min_price   DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  ADD COLUMN max_price   DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  ADD COLUMN total_stock INT           NOT NULL DEFAULT 0,
  ADD COLUMN sales       INT           NOT NULL DEFAULT 0,
  ADD COLUMN created_at  DATETIME(6)   DEFAULT NULL,
  ADD KEY idx_products_cat_active_price (category_id, active, min_price),
  ADD KEY idx_products_brand_active (brand_id, active);

ALTER TABLE categories
  ADD COLUMN parent_id BIGINT       DEFAULT NULL,
  ADD COLUMN slug      VARCHAR(64)  DEFAULT NULL,
  ADD COLUMN image     VARCHAR(500) DEFAULT NULL,
  ADD COLUMN sort      INT          NOT NULL DEFAULT 0,
  ADD UNIQUE KEY uk_categories_slug (slug),
  ADD KEY idx_categories_parent (parent_id);
