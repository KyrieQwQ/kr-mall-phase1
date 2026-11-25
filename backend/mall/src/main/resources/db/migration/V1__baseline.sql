-- =====================================================================
-- KR 商城 · V1 基线：从蓝本 nailong-mall 继承的 13 张表
--
-- 说明：
--   1) 结构等价于蓝本生产库（docs/sql/00-schema.sql），去掉了导出残留的
--      AUTO_INCREMENT 计数与 Hibernate 随机外键名；
--   2) 由 Flyway 在空库上自动执行，dev / prod 使用 ddl-auto=validate 校验；
--   3) 测试 profile 关闭 Flyway，由 Hibernate 按实体建表；
--   4) 业务数据见 src/main/resources/data.sql（仅 dev profile 加载）。
-- =====================================================================

CREATE TABLE users (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  username      VARCHAR(50)  NOT NULL,
  password      VARCHAR(100) NOT NULL,
  nickname      VARCHAR(50)  DEFAULT NULL,
  avatar        VARCHAR(200) DEFAULT NULL,
  role          VARCHAR(20)  DEFAULT NULL,
  status        VARCHAR(20)  DEFAULT NULL,
  shop_id       BIGINT       DEFAULT NULL,
  token_version BIGINT       NOT NULL DEFAULT 0,
  created_at    DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE shops (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(255) DEFAULT NULL,
  logo        VARCHAR(255) DEFAULT NULL,
  description VARCHAR(500) DEFAULT NULL,
  status      VARCHAR(255) DEFAULT NULL,
  created_at  DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categories (
  id      BIGINT      NOT NULL AUTO_INCREMENT,
  name    VARCHAR(50) NOT NULL,
  icon    VARCHAR(50) DEFAULT NULL,
  shop_id BIGINT      DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE products (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  name        VARCHAR(100)  NOT NULL,
  description VARCHAR(500)  DEFAULT NULL,
  image_url   VARCHAR(500)  DEFAULT NULL,
  price       DECIMAL(10,2) NOT NULL,
  stock       INT           NOT NULL,
  category_id BIGINT        DEFAULT NULL,
  shop_id     BIGINT        DEFAULT NULL,
  active      BIT(1)        DEFAULT NULL,
  version     BIGINT        NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_products_shop_active (shop_id, active),
  KEY idx_products_category_active (category_id, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE cart_items (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  user_id    BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity   INT    NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_cart_user_product (user_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE addresses (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  user_id    BIGINT       DEFAULT NULL,
  receiver   VARCHAR(50)  DEFAULT NULL,
  phone      VARCHAR(20)  DEFAULT NULL,
  detail     VARCHAR(500) DEFAULT NULL,
  is_default BIT(1)       DEFAULT NULL,
  created_at DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_addresses_user_default (user_id, is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE coupons (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  name            VARCHAR(255)  DEFAULT NULL,
  min_amount      DECIMAL(38,2) DEFAULT NULL,
  discount_amount DECIMAL(38,2) DEFAULT NULL,
  total_count     INT           DEFAULT NULL,
  remain_count    INT           DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_coupons (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       DEFAULT NULL,
  coupon_id   BIGINT       DEFAULT NULL,
  status      VARCHAR(255) DEFAULT NULL,
  expire_time DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_coupons_user_coupon (user_id, coupon_id),
  KEY idx_user_coupons_user_status (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE orders (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  user_id          BIGINT        NOT NULL,
  shop_id          BIGINT        DEFAULT NULL,
  status           VARCHAR(20)   DEFAULT NULL,
  total_amount     DECIMAL(10,2) NOT NULL,
  discount_amount  DECIMAL(10,2) DEFAULT NULL,
  receiver_name    VARCHAR(255)  DEFAULT NULL,
  receiver_phone   VARCHAR(255)  DEFAULT NULL,
  receiver_address VARCHAR(500)  DEFAULT NULL,
  user_coupon_id   BIGINT        DEFAULT NULL,
  checkout_no      VARCHAR(64)   DEFAULT NULL,
  created_at       DATETIME(6)   DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_orders_checkout_no (checkout_no),
  KEY idx_orders_user_created (user_id, created_at),
  KEY idx_orders_shop_created (shop_id, created_at),
  KEY idx_orders_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE order_items (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  order_id      BIGINT        NOT NULL,
  product_id    BIGINT        NOT NULL,
  product_name  VARCHAR(100)  DEFAULT NULL,
  product_image VARCHAR(500)  DEFAULT NULL,
  quantity      INT           NOT NULL,
  price         DECIMAL(10,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_order_items_order (order_id),
  CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reviews (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  user_id    BIGINT       DEFAULT NULL,
  product_id BIGINT       DEFAULT NULL,
  order_id   BIGINT       DEFAULT NULL,
  rating     INT          DEFAULT NULL,
  content    VARCHAR(500) DEFAULT NULL,
  created_at DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_reviews_user_order_product (user_id, order_id, product_id),
  KEY idx_reviews_product_created (product_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refunds (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  order_id      BIGINT       NOT NULL,
  user_id       BIGINT       NOT NULL,
  shop_id       BIGINT       NOT NULL,
  type          VARCHAR(20)  NOT NULL,
  status        VARCHAR(20)  NOT NULL,
  origin_status VARCHAR(20)  DEFAULT NULL,
  reason        VARCHAR(500) DEFAULT NULL,
  handle_note   VARCHAR(500) DEFAULT NULL,
  tracking_no   VARCHAR(64)  DEFAULT NULL,
  handled_at    DATETIME(6)  DEFAULT NULL,
  created_at    DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_refunds_order (order_id),
  KEY idx_refunds_shop_status_created (shop_id, status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notifications (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  user_id    BIGINT       NOT NULL,
  title      VARCHAR(100) NOT NULL,
  content    VARCHAR(500) DEFAULT NULL,
  type       VARCHAR(40)  NOT NULL,
  link       VARCHAR(255) DEFAULT NULL,
  read_flag  BIT(1)       NOT NULL DEFAULT b'0',
  created_at DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_notifications_user_created (user_id, created_at),
  KEY idx_notifications_user_read (user_id, read_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
