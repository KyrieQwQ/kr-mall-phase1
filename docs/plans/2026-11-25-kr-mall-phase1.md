# KR 商城 · 一期实施计划

## Context

`D:\work\project\coding\nailong-mall` 是一套已跑通闭环的 B2B2C 多店铺商城：Spring Boot 3.5.0 / Java 17 / JPA / MySQL 8 / Redis 7，Vue 3.5 + Vite 5 + Element Plus，13 张表、64 个接口、51 个 H2 集成测试、Docker 双栈。现在要在 `D:\work\project\coding\kr-mall` 以它为蓝本做「KR 商城」一期，二期继续迭代。

直接照搬不成立。目标形态是**京东式综合百货电商**：自营为主、允许第三方店铺入驻（POP），商品有多规格 SKU，买家端有分类频道、品牌馆、参数筛选与对比，视觉是全新的「货架价签」体系，而不是蓝本的 Indigo 渐变 SaaS 风。

一期交付：新品牌、新视觉、新商品模型，端到端跑通「浏览 → 筛选 → 选规格 → 加购 → 结算 → 支付(mock) → 售后」，后端测试基座保留。

## 已确认的决策

| 项 | 结论 |
|---|---|
| 商家模式 | 自营为主 + 允许第三方入驻（POP）。保留 `shops` 表、`users.shop_id`、`/api/merchant/**`、商家后台作为二期钩子；一期数据库只有「KR自营」一家店 |
| SKU | 一期就上多规格，独立价格与库存，购物车/订单/库存/售后全链路改到 SKU 粒度 |
| 买家端信息架构 | 一级分类频道页 + 品牌馆 + 品牌/价格/规格筛选 + 参数对比 |
| 视觉 | 「货架价签」：纸白 #FFFFFF / 骨灰 #F2F1EE / 墨 #17181A / 荧光黄 #FFE14D / 橙红 #E8340C；无阴影无圆角，1px 细线网格，价格是版面最大字号 |
| 主题 | **白 / 暗两套，可切换**。三态 `system / light / dark`，沿用蓝本 `useTheme.js` 机制，localStorage key `kr-theme` |
| 运行环境 | **一切在 Docker 里跑，宿主不装 Java / Node / MySQL / Redis**。应用、构建、测试、数据库全部走 `docker compose` |
| 构建方式 | 后端从蓝本复制后做结构手术；前端买家端按新视觉重写，后台沿用蓝本换皮 |

## 目标 / 非目标 / 反目标

**目标**：端到端闭环可演示；SKU 链路正确（不超卖、价格以后端为准）；买家端视觉与蓝本彻底区分；`mvn test` 全绿；`docker compose up` 一键起。

**非目标（一期不做，二期做）**：真实支付、对象存储上传、短信/邮件、物流轨迹、发票、搜索引擎（ES）、秒杀/拼团、推荐算法、TypeScript、前端 E2E、**购物车勾选（一期全车结算）**、用户改密/找回、商家入驻申请流、商家私有分类。

> 购物车勾选放二期是我的判断：加勾选要改 checkout 入参（itemIds）、购物车聚合规则与整页交互，而一期的全车结算已经闭环。若你希望一期就要京东的勾选体验，实施时加进 P4 即可，成本约半天。

**反目标**：把蓝本原样改名交付（形态与视觉都不符）；为二期才用的能力提前抽象（多仓库存、分销、会员等级、三级分类）；把业务逻辑再堆回 controller。

## 与蓝本的差异总表

| 维度 | 蓝本 | KR 一期 |
|---|---|---|
| 包名 / 工程 | `com.nailong.mall`、`nailong_mall` | `com.kr.mall`、`kr_mall` |
| Schema 管理 | dev `ddl-auto=update` + 手工 SQL（已缺 02 号脚本） | **Flyway**，dev/prod `ddl-auto=validate` |
| 商品 | 单规格，`price`/`stock` 挂商品 | 商品 + 规格组 + 规格值 + SKU + SKU值关联 + 参数表 |
| 分类 | 单层，带 `shop_id` | 两级（频道/分类），带 `slug`，去 `shop_id` |
| 品牌 | 无 | `brands` 表 + 品牌馆 |
| 筛选 | 分类 + 名称关键字 | 分类 + 品牌 + 价格区间 + 规格 + 排序 |
| 买家端页面 | 8 页 | 12 页（+频道/品牌/搜索/对比） |
| 视觉 token | Indigo/Violet 渐变 + 大圆角卡片 | 货架价签：无圆角无阴影 + 细线网格 + 荧黄价签 |
| 接口文档 | 无 | springdoc-openapi（prod 关闭） |
| 前端质量门禁 | 无 | ESLint + Prettier + Vitest（仅纯函数） |

## 数据模型

### 新增 6 张表

```sql
CREATE TABLE brands (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(50) NOT NULL,
  logo VARCHAR(500),
  description VARCHAR(500),
  sort INT NOT NULL DEFAULT 0,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(6),
  UNIQUE KEY uk_brands_name (name)
);

CREATE TABLE product_spec_group (          -- 「颜色」「容量」
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT NOT NULL,
  name VARCHAR(30) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_psg_product_name (product_id, name)
);

CREATE TABLE product_spec_value (          -- 「黑」「128GB」
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  group_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,              -- 冗余，便于按商品批量删
  value VARCHAR(50) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_psv_group_value (group_id, value),
  KEY idx_psv_product (product_id)
);

CREATE TABLE product_sku (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT NOT NULL,
  spec_key VARCHAR(191) NOT NULL,          -- 规格值 ID 升序 '-' 连接，唯一组合键
  spec_text VARCHAR(255) NOT NULL,         -- "黑 / 128GB"，下单快照展示
  price DECIMAL(10,2) NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  image_url VARCHAR(500),
  active TINYINT(1) NOT NULL DEFAULT 1,
  version BIGINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_sku_product_spec (product_id, spec_key),
  KEY idx_sku_product (product_id)
);

CREATE TABLE product_sku_spec_value (      -- 筛选/facet 跨 SKU 查询用
  sku_id BIGINT NOT NULL,
  spec_value_id BIGINT NOT NULL,
  spec_group_id BIGINT NOT NULL,           -- 冗余，少一次 join
  PRIMARY KEY (sku_id, spec_value_id),
  KEY idx_ssv_value (spec_value_id)
);

CREATE TABLE product_params (              -- 参数表 / 对比表
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT NOT NULL,
  name VARCHAR(50) NOT NULL,
  value VARCHAR(255) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  comparable TINYINT(1) NOT NULL DEFAULT 1,
  UNIQUE KEY uk_params_product_name (product_id, name)
);
```

**为什么 SKU 不用单个 CSV 列存规格值**：`spec_key` 的 CSV 只当唯一键，真正的规格归属走 `product_sku_spec_value`。筛选和 facet 统计必须跨 SKU 可移植查询，`FIND_IN_SET` 在 H2 上不可用。

### 改造 5 张表

| 表 | 改动 |
|---|---|
`products` | 删 `price`/`stock`；加 `brand_id`、`sub_title`、`min_price`、`max_price`、`total_stock`、`sales`、`created_at`；新增索引 `(category_id, active, min_price)`、`(brand_id, active)` |
`categories` | 加 `parent_id`、`slug`（唯一）、`sort`、`image`；**删 `shop_id`** |
`cart_items` | 加 `sku_id`、`spec_text`；唯一键 `(user_id, product_id)` → `(user_id, sku_id)`；保留 `product_id` 便于按店聚合 |
`order_items` | 加 `sku_id`、`sku_spec_text`；`product_name`/`product_image`/`price` 继续作快照 |
`addresses` | 不动结构，补 CRUD 接口 |

### 聚合规则

- `total_stock = sum(active sku.stock)`，`min/max_price = min/max(active sku.price)` — SKU 写时重算，下单/取消同事务增减
- SKU 删除用软删 `active=false`，不物理删（二期退款回补库存时 SKU 必须还在）
- 商品下架 = SKU 全不可买，SKU 自身状态不动
- 服务端强校验：至少 1 个 SKU；每个 SKU 覆盖全部规格组，且每组恰好命中一个值

### 迁移策略

引入 **Flyway**。蓝本用 `ddl-auto=update` + 手工 SQL 已出现「缺 02 号脚本」；一期要加 6 张表、改 3 张表、删 2 列，`update` 不删列也不改唯一键，dev 库必然留脏结构。

- `db/migration/V1__baseline.sql`：蓝本 13 表 + 新增表与列（P2）
- `db/migration/V2__sku_runtime.sql`：删 `products.price/stock`，`cart_items.sku_id`/`order_items.sku_id` 转 NOT NULL（P4）
- dev / prod：`spring.flyway.enabled=true` + `ddl-auto=validate`
- **test：`flyway.enabled=false` + `ddl-auto=update`**（沿用蓝本 H2 模式，实体是测试库真相，避开 H2 与 MySQL 的 DDL 差异）
- 演示数据仍走 dev-only `data.sql`，Flyway 不管种子数据

## 后端改造清单

### 必改（按依赖顺序）

| 层 | 文件 | 改什么 |
|---|---|---|
包 | 全部 106 个 Java | `com.nailong.mall` → `com.kr.mall` |
实体 | `entity/Product` | 删 `price`/`stock`，加 `brandId`/`subTitle`/`minPrice`/`maxPrice`/`totalStock`/`sales`/`createdAt` |
实体 | 新增 `ProductSku`/`ProductSpecGroup`/`ProductSpecValue`/`ProductParam`/`Brand` | 见 DDL；`ProductSku` 用 `@ElementCollection Set<Long> specValueIds` 映射关联表 |
实体 | `CartItem` / `OrderItem` / `Category` | 加 `skuId`+`specText` / 加 `skuId`+`skuSpecText` / 加 `parentId`+`slug`+`sort`+`image`，删 `shopId` |
仓储 | `ProductRepository` | 删 `deductStock`/`restoreStock`；加 `decreaseTotalStock`/`increaseTotalStock`（钳到 0）；`extends JpaSpecificationExecutor<Product>` |
仓储 | 新增 `ProductSkuRepository` | **原子扣减/回补迁到 SKU 级**，照搬蓝本条件 UPDATE 写法 |
仓储 | 新增 `ProductSpecValueRepository`/`ProductParamRepository`/`BrandRepository` | facet 原生查询、按「组名+值」解析 valueId |
服务 | `OrderCheckoutService` | 见下方「下单链路五点」 |
服务 | `OrderCancellationService` / `RefundService` | 回补按 `sku_id` 升序两段式（先 SKU 后聚合），与下单同序防死锁 |
服务 | `ProductService` 拆为 `ProductQueryService`（列表/详情/facet/对比）+ `ProductWriteService`（CRUD/SKU 同步/聚合重算） | 单文件写到 450 行不划算 |
服务 | 新增 `CategoryService`/`BrandService` | 两级树、slug、父子上架校验、删除保护 |
服务 | `CartService` / `AdminService` / `MerchantService` | 入参改 skuId；商品方法改调新服务；删商家私有分类方法 |
接口 | `ProductController` | 加 `brand`/`price`/`spec`/`sort`/`q`；新增 `/facets`、`/compare` |
接口 | `CategoryController` | 返回两级树 |
接口 | 新增 `BrandController`、`ChannelController` | `GET /api/brands`、`/brands/{id}`、`/channels/{slug}` |
接口 | `CartController` | 入参 skuId；加 `DELETE /api/cart` 清空 |
接口 | `UserActionController` | 地址加 `PUT /addresses/{id}`、`DELETE /addresses/{id}` |
接口 | `AdminController` | 商品改新 DTO、分类树、新增品牌 CRUD |
接口 | `MerchantController` | 商品改新 DTO；**删 3 个分类接口** |

### 下单链路（`OrderCheckoutService.doCheckout` 改五点）

1. 购物车按 `skuId` 批量 `findAllById`，再按 `productId` 批量取商品
2. 校验 SKU 存在且 `active`、商品 `active`、`sku.stock >= qty`；**扣减前先把 `name/price/specText/imageUrl/shopId` 复制成局部快照**（`clearAutomatically` 会 detach）
3. 金额 = `sku.price × qty`；店铺分组仍按 `product.shopId`；优惠分摊算法不动
4. 扣减分两段：先按 `skuId` 升序逐个 `deductStock`（影响 0 行抛 409 整单回滚），再按 `productId` 升序 `decreaseTotalStock` 汇总。两段分离，锁顺序全局一致
5. 明细写 `sku_id`、`sku_spec_text`、`product_name`、`product_image`（SKU 图优先）、`price`

幂等（`X-Request-Id`）、状态机、超时关单、券核销、退款/退货、通知全部保留，改动只限 `sku_id` 穿透。

### 接口边界（蓝本 64 个）

| 处置 | 数量 | 说明 |
|---|---|---|
保留 | 43 | 认证、订单、售后、券、评价、通知、用户动作、大部分 admin/merchant |
改造 | 18 | 商品列表/详情/CRUD、购物车、下单、分类树、商家商品 |
删除 | 3 | 商家私有分类（随 POP 二期回归） |

一期**没有**「二期再做的现有接口」——64 个全部处理完。

**能力归属**：搜索（`name LIKE` + 筛选 + 排序，ES 二期）、购物车清空（一期）、地址编辑/删除（一期）、购物车勾选（二期）、用户改密（二期）、真实支付（二期）、对象存储（二期，一期后台填 URL）、短信/物流轨迹/发票（二期）。

## 前端

### 路由（买家端）

| 路径 | 页面 | 说明 |
|---|---|---|
`/` | Home | 频道入口 + 楼层 + 主推商品 |
`/c/:slug` | Channel | **频道页**：左侧筛选栏 + 右侧网格 + 排序 |
`/brand/:id` | Brand | 品牌馆：品牌头部 + 商品网格 |
`/search` | Search | `?q=`，复用 Channel 的筛选与网格 |
`/product/:id` | ProductDetail | 图集 + 价格 + **内联规格选择器** + 参数表 + 评价 + 加入对比；`?sku=` 回填 |
`/compare` | Compare | `?ids=1,2,3`，最多 4 个 |
`/cart` `/orders` `/profile` `/notifications` `/login` | 沿用蓝本 5 页，视觉重做 | |

后台 `/admin/*`（7 页）、`/merchant/*`（8 页）沿用，换 token、商品表单加 SKU 编辑区、删商家分类页。

### 筛选的 URL 约定

```
/c/phone?brand=1,3&price=1000-3000&spec=颜色:黑&spec=容量:128GB&sort=price_asc&page=0
```

- `brand` 逗号分隔 ID，同维度 OR
- `price` 为 `min-max`，任一端可空，按 `min_price`/`max_price` 判断区间相交
- `spec` 重复参数 `组名:值`；不同组 AND，同组多值 OR；按第一个冒号切分
- `sort`：`default` / `price_asc` / `price_desc` / `sales_desc` / `new`
- 全部写进 query，可分享、可前进后退、刷新不丢；前端 `router.replace({query})` 同步，页面 `watch(() => route.query)` 拉数据

### 视觉系统（`src/styles/tokens.css` 全量重写）

```css
:root {
  --color-paper: #ffffff;   /* 纸白，主底色 */
  --color-bone:  #f2f1ee;   /* 骨灰，分区与输入底 */
  --color-ink:   #17181a;   /* 墨，正文与标题 */
  --color-ink-60:#5c5f66;
  --color-ink-30:#9aa0a6;
  --color-rule:  #e4e2dd;   /* 1px 细线 */
  --color-tag:   #ffe14d;   /* 荧光黄，促销价签 */
  --color-alert: #e8340c;   /* 橙红，价格与危险动作 */

  --font-sans: "MiSans", "PingFang SC", "HarmonyOS Sans SC", "Microsoft YaHei", sans-serif;
  --font-num:  "Archivo", "Inter", sans-serif;   /* tabular-nums */

  --text-xs: 12px; --text-sm: 13px; --text-base: 15px;
  --text-lg: 18px; --text-xl: 24px;
  --text-display: 28px; --text-price: 34px; --text-hero: clamp(32px, 4vw, 52px);
  --leading-tight: 1.15; --leading-base: 1.6;
  --weight-regular: 400; --weight-medium: 600; --weight-bold: 800;

  --radius: 0; --shadow: none; --rule: 1px solid var(--color-rule);
  --container-width: 1280px;   /* 比蓝本 1200 宽，容纳左侧筛选栏 */
}

/* 暗色：同一套语义变量换值，组件不写任何 if(dark) */
html[data-theme="dark"] {
  --color-paper: #111315;   /* 墨底取代纸白 */
  --color-bone:  #1a1d20;
  --color-ink:   #f2f1ee;   /* 反白为主文本 */
  --color-ink-60:#a8adb3;
  --color-ink-30:#6f757c;
  --color-rule:  #2a2e32;   /* 细线提亮一档，避免消失 */
  --color-tag:   #ffe14d;   /* 荧光黄在深底更醒目，保持原值 */
  --color-alert: #ff4d24;   /* 橙红提亮，保证深底对比度 ≥ 4.5:1 */
}
```

**双主题机制**（沿用蓝本做法，不重写）：

- `composables/useTheme.js` 三态 `system / light / dark`，localStorage key `kr-theme`
- `index.html` 内联脚本在挂载前定主题，消除白闪
- `html[data-theme="light|dark"]` 与 `html.dark` 双写，后者给 Element Plus 官方暗色用；`styles/element.css` 同时映射两套 `--el-*`
- `components/ThemeToggle.vue` 三按钮胶囊，放导航右侧
- 主题切换只过渡颜色属性，`prefers-reduced-motion` 下关闭；商品图不反色
- 后台（`/admin/*`、`/merchant/*`）跟随同一主题，Element Plus 暗色 CSS 变量一并引入

**五条设计原则**（写进 `docs/design/tokens.md`）：

1. 价格是版面主角 —— 商品卡内价格字号 ≥ 标题字号，`¥` 缩小上标，数字 `font-variant-numeric: tabular-nums`
2. 不用卡片 —— 商品之间 1px 骨灰细线分隔，无阴影、无圆角、无 hover 抬升；hover 只换图或加下划线
3. 荧光黄只出现在促销价签，橙红只出现在价格与危险动作，其余全是黑白灰
4. 中文用 MiSans/PingFang 的 600/800 建立层级，不用渐变文字、不用彩色区块
5. 动效只在三处：规格选择、加购反馈、筛选抽屉；全部 `prefers-reduced-motion` 降级
6. 双主题一致 —— 组件只用语义变量，禁止硬编码色值；两套主题下细线、价签、强调色的层级关系一模一样，只在需要补对比度时调整暗色取值

**首页版式草图**

```
┌──────────────────────────────────────────────────────┐
│ KR  数码  家电  日用  美妆  食品  服饰     搜索 ⌕  购物车 2 │  ← 64px 吸顶，底边 1px 细线
├──────────────────────────────────────────────────────┤
│ 全场上万件 · 自营仓直发 · 今日下单明日到                   │
├──────────────────────────────────────────────────────┤
│  ┌────┐ ┌────┐ ┌────┐ ┌────┐        ← 细线分隔，无卡片
│  │ 图 │ │ 图 │ │ 图 │ │ 图 │
│  │1.5匹│ │降噪 │ │空气 │ │电饭 │
│  │空调 │ │耳机 │ │炸锅 │ │煲   │
│  │¥2199│ │¥399 │ │¥259 │ │¥499 │         价格 34px/800
│  │     │ │█优惠│ │     │ │     │         荧光黄价签只在此出现
│  └────┘ └────┘ └────┘ └────┘
└──────────────────────────────────────────────────────┘
```

### 前端文件清单

| 文件 | 动作 |
|---|---|
`styles/tokens.css` / `base.css` / `motion.css` / `element.css` | 按上表重写，含 `html[data-theme="dark"]` 变量块；`element.css` 重新映射两套 `--el-*`，后台跟着切换 |
`composables/useTheme.js` / `components/ThemeToggle.vue` | 从蓝本复制后适配新 token；三态切换，`kr-theme` 持久化 |
`components/ProductCard.vue` | 重写：细线网格内、价格主导、价签角标 |
`components/PriceTag.vue` | 新增：价格排版，统一 `¥` 与 tabular |
`components/sku/SkuSelector.vue` | 新增：**内联**规格选择，值按钮三态（可选/选中/不可选） |
`components/FilterBar.vue` / `BrandCard.vue` / `CompareBar.vue` | 新增 |
`composables/useSkuMatrix.js` | 新增：纯函数 `buildIndex`/`resolveSku`/`isValueSelectable`/`priceRange`/`isComplete` |
`composables/useFilterQuery.js` | 新增：query ↔ 筛选对象双向转换 |
`views/Channel.vue` / `Brand.vue` / `Search.vue` / `Compare.vue` | 新增 4 页 |
`views/Home.vue` `ProductDetail.vue` `Cart.vue` `Orders.vue` `Profile.vue` `Notifications.vue` `Login.vue` | 视觉重写 |
`api/product.js` `brand.js` `category.js` | 扩展筛选参数与 SKU |
`stores/cart.js` | 按 `skuId` 组织 |
`admin/*` `merchant/*` | token 换皮 + 商品编辑表单加 SKU 编辑区 |

**SKU 选择器交互决策**：内联不做弹层（京东桌面端即内联，弹层多一套焦点管理）；不可选值置灰（固定其它组当前选择，查是否存在 `active && stock>0` 的组合）；默认预选第一个有货组合；未选全时 CTA 禁用并提示「请选择 颜色/容量」；组合不存在但未缺货时提示「该组合暂不售卖」，区分「缺货」与「不生产」。

## 实施阶段

依赖：P1 → P2 → P3 → P4；P5 依赖 P2/P3；P6 依赖 P4/P5；P7 依赖 P3/P6；P8 依赖 P4/P7。

| # | 阶段 | 范围 | 成功标准（可验证） |
|---|---|---|---|
**P1** | 初始化与改名 | 复制 `backend/mall`、`frontend/mall`、`docs`、compose 到 `kr-mall`；包名/artifactId/DB/容器/compose 项目名全替换；重生成 `JWT_SECRET`（**不复制蓝本 `.env`**）；`.gitignore`/`.editorconfig`/`README.md`；**`docs/ROADMAP-v2.md` 二期路线图初稿**；`git init` | `docker compose --profile tools run --rm backend-test` 输出 `Tests run: 51, Failures: 0`；`docker compose config` 无错；宿主 `curl 127.0.0.1:8088/api/categories` 返回 200 |
**P2** | Flyway + 新表 + 新实体 | `V1__baseline.sql`；6 张新表实体 + 4 个 repository；`ddl-auto=validate`；test 关 Flyway | `backend-test` 仍 51 绿；`flyway_schema_history` 有 V1；`docker exec kr-mysql-dev mysql -e "show tables"` 含 6 张新表 |
**P3** | 商品域 SKU 化（读 + 写） | `ProductSku` 全套；`ProductWriteService`/`ProductQueryService`；admin/merchant 商品接口；两级分类树；`data.sql` 新种子（1 店、4 品牌、6 商品、每商品 2×2 SKU） | 建一个 2×2 商品后 `GET /api/products/{id}` 返回 `skus.length==4`、`specs.length==2`、`minPrice != maxPrice`；列表返回 `minPrice/maxPrice/totalStock` |
**P4** | 购物车 / 下单 / 库存 / 售后 SKU 化 | `V2__sku_runtime.sql`；CartItem/OrderItem 改列；`CartService`、`OrderCheckoutService`、`OrderCancellationService`、`RefundService`、相关 DTO | `docker compose --profile tools run --rm backend-test mvn -B test -Dtest=OrderFlowTest,SkuOrderFlowTest` 全绿；同商品两个 SKU 下单只扣对应 SKU；取消后精确回补；`products` 已无 `price/stock` 列 |
**P5** | 频道 / 品牌 / 筛选 / 对比 | brands CRUD；channel；facets；compare；Specification 筛选与排序 | `curl '/api/products?brand=1&price=1000-3000&spec=颜色:黑&sort=price_asc'` 符合预期；`/facets` 计数与列表一致；`/compare?ids=1,2` 参数行对齐；`ChannelFilterTest` 绿 |
**P6** | 买家前端重写 | token 全量换掉；`ProductCard`/`PriceTag`/`SkuSelector`/`FilterBar`；重写 7 页 + 新增 4 页；`useSkuMatrix` | `docker exec kr-frontend-dev pnpm build` 成功；`pnpm test:unit` 绿；浏览器完成「频道筛选 → 详情选规格 → 加购 → 下单」；前进后退筛选状态保持；白/暗主题切换正常且刷新不丢；375px 无横向滚动 |
**P7** | 后台改造 | 商品编辑器（规格组 + 批量生成组合 + 逐 SKU 价/库存）；品牌管理；分类树；删商家分类页；admin/merchant 换皮 | admin 建 2×2 商品并上架后买家端立即可见可下单；merchant 商品页同样可编辑；下架后买家端 404 |
**P8** | 售后回归 + 工程收尾 | 退款/退货 SKU 回归；prod Flyway schema；`docker-compose.prod.yml`；README/`docs/design/tokens.md`/`docs/api.md`/**`docs/ROADMAP-v2.md` 定稿**；ESLint/Prettier/springdoc；补测试 | 全新 volume 启动后 `ddl-auto=validate` 通过；`backend-test` 全绿（目标 ≥70 用例）；`docker compose -f docker-compose.prod.yml up --build` 可用；退款后 SKU 库存准确 |

## 工程化

| 项 | 值 / 决定 |
|---|---|
包名 | `com.kr.mall` |
Maven | groupId `com.kr`，artifactId `kr-mall-backend` |
数据库 | `kr_mall` |
compose 项目 | `kr-mall-dev` / `kr-mall-prod` |
容器 | `kr-mysql-dev`、`kr-redis-dev`、`kr-backend-dev`、`kr-frontend-dev`、`kr-backend-test` |
镜像 / 卷 | `kr-mall/backend-dev`、`kr-mall/frontend-dev`；`kr-mysql-data-dev`、`kr-maven-repo-dev`、`kr-node-modules-dev` |
前端包名 | `kr-mall-frontend` |
目录 | 保持 `backend/mall`、`frontend/mall`，减少路径改动 |

**工具选型（我的推荐）**

| 项 | 结论 | 理由 |
|---|---|---|
Flyway | 引入 | 结构手术必须版本化 |
ESLint + Prettier | 引入但**不阻断构建** | 重写 10+ 页，统一格式减 diff 噪音；初期不卡流程 |
springdoc-openapi | 引入，prod 关闭 | 64+ 接口且 SKU 契约复杂，Swagger 是最便宜的联调工具 |
Vitest | 引入最小集 | 只测 `useSkuMatrix` 与筛选参数序列化，不写组件测试 |
TypeScript | **不上** | 页面与 API 契约仍在变，JS + JSDoc 够用 |
CI | 暂不做 | 无远端仓库约定；P8 后加一条 `mvn test + pnpm build` 成本很低 |
Lombok / MapStruct | 不引入 | 与蓝本手写 record/POJO 保持一致 |

**运行方式：全 Docker，宿主零依赖**

宿主只用来开编辑器和浏览器。Java、Maven、Node、pnpm、MySQL、Redis 全部在容器里，不在本机安装任何一套。

| 动作 | 命令 | 说明 |
|---|---|---|
起开发栈 | `docker compose up -d` | mysql / redis / backend / frontend 四个容器；端口只绑 `127.0.0.1` |
后端测试 | `docker compose --profile tools run --rm backend-test` | 一次性容器，独立 target 卷，不污染主构建 |
单个测试类 | `docker compose --profile tools run --rm backend-test mvn -B test -Dtest=<Class>` | |
前端依赖 | `docker exec kr-frontend-dev pnpm install` | node_modules 与 pnpm store 都在命名卷里 |
前端校验与构建 | `docker exec kr-frontend-dev pnpm lint && pnpm test:unit && pnpm build` | |
后端编译 | `docker exec kr-backend-dev mvn -B -DskipTests package` | 容器内源码是 bind mount，热更新可用 |
改依赖后重建 | `docker compose build backend frontend` | 只有 Dockerfile / 依赖清单变了才需要 |
进库 | `docker exec -it kr-mysql-dev mysql -ukr -p kr_mall` | 账号密码在 `.env`（不入库） |

对应约束：

- `docker-compose.yml` 里 backend/frontend 用 `Dockerfile.dev` + 源码 bind mount，`node_modules`、`maven-repo`、`target` 都用命名卷，避免 Windows 宿主与容器混写
- pnpm store 指向卷内路径；Maven 走阿里云镜像（`backend/mall/.mvn/settings.xml`），npm 走 `npmmirror`（`.npmrc`）
- 仓库根的 `.env.example` 写清所有变量；`.env` 与 `.env.prod` 进 `.gitignore`，不复制蓝本的
- 不提供「本机直接 `mvn spring-boot:run`」的文档路径，README 只写 Docker 命令

## 验证

**后端**（沿用蓝本 Docker 内执行的约定）：`docker compose --profile tools run --rm backend-test`

新增测试类：

| 测试类 | 覆盖 |
|---|---|
`SkuProductCrudTest` | 组合生成、重复组合 400、规格值不归属 400、聚合价/库存重算、SKU 软删 |
`CartSkuFlowTest` | 同商品不同 SKU 分行、同 SKU 累加、跨用户越权 403 |
`SkuOrderFlowTest` | SKU 取价、快照规格文本、只扣目标 SKU、单 SKU 不足整单回滚、取消/退款精确回补、幂等重复提交 |
`ChannelFilterTest` | 品牌/价格/规格 AND/OR、排序、facet 计数、空结果 |
`CompareTest` | 参数并集、缺参占位、最多 4 个、跨店铺 |

现有 12 个测试类改断言（商品创建请求、购物车入参、订单明细字段）。目标 51 → 约 75 个用例。

**前端**：`docker exec kr-frontend-dev pnpm lint && pnpm test:unit && pnpm build`

**端到端手测清单**（写进 README）：
1. 注册普通用户 → 首页看到频道入口
2. 进频道页 → 勾品牌 + 价格区间 + 颜色 → 网格随 URL 变化，刷新不丢
3. 进详情 → 规格没选全时「加入购物车」禁用 → 选全后加购成功
4. 购物车两件 → 结算 → 选地址与券 → 提交
5. 订单支付（mock）→ 申请退款 → 管理员审核 → SKU 库存回补
6. 管理员新建带 2×2 SKU 的商品 → 买家端立即可见可下单
7. 商家账号登录 → 只能看到本店商品与订单

**视觉验收**：白/暗两套主题都能完整浏览，切换不白闪、刷新保持；无阴影、无圆角卡片、无渐变；价格是商品卡上最大字号；页面最多一种强调色（橙红）；375px 可用；组件里搜不到硬编码色值。

## 二期路线图

**落地为 `D:\work\project\coding\kr-mall\docs\ROADMAP-v2.md`**，在 P1 建立骨架时就写出初稿（不是等一期做完再补），后续每个阶段发现的东西直接追加进去。仓库里的这份 md 是二期的唯一入口文档。

初稿内容（一期结束时按实际情况勘误）：

### 二期优先级 P0 — 补齐购买闭环的商业能力

| 项 | 内容 | 一期留的钩子 |
|---|---|---|
真实支付 | 支付宝/微信支付：`payments` 表、下单生成支付单、异步回调验签、金额比对、退款调用、对账任务 | `orders.checkout_no` 幂等键、订单状态机、`POST /api/orders/pay/{id}` 这个 mock 接口就是替换点 |
购物车勾选 | `cart_items.selected` 列、勾选/全选/反选、结算只带勾选项（`checkout` 入参见 `itemIds`） | `cart_items` 主键与唯一键已稳定 |
对象存储 | 商品图/详情图/SKU 图上传，OSS 或 MinIO；直传签名、图片清理 | 所有图片字段都是 URL，改的是写入端与后台表单 |
物流轨迹 | 快递公司 + 单号 + 轨迹查询；发货动作从「改状态」升级为「填单号」 | `Order` 已有发货动作、`refunds.tracking_no` 已有字段 |
用户改密 / 找回 | 旧密码校验、`token_version` 自增踢下线；一期未做 | `users.token_version` 已存在 |
下单默认地址 | 结算页自动选中默认地址 | `addresses.is_default` 已有 |

### 二期优先级 P1 — 京东形态补全

| 项 | 内容 | 一期留的钩子 |
|---|---|---|
POP 入驻 | 商家注册申请、资质材料、平台审核流、店铺装修、商家私有分类、结算与对账 | `shops`、`users.shop_id`、`products.shop_id`、`/api/merchant/**`、admin 店铺接口全部保留 |
商家私有分类 | 一期删掉的 3 个 `/api/merchant/categories` 接口回归 | `categories` 去掉的 `shop_id` 二期加回 |
全文搜索 | Elasticsearch：商品标题/卖点/参数/品牌全文检索、纠错、同义词、搜索联想 | `q` 参数与 `ProductQueryService` 查询边界已隔离，只换实现 |
三级分类 | `categories.level` + 递归工具 + 前台三级导航 | `categories.parent_id` 已存在 |
SKU 图集 | 一个商品多张图、SKU 独立图集、详情富文本 | `product_sku.image_url` 已存在 |
评价增强 | 图评、追评、商家回复、评价标签 | `reviews` 表结构不动，加列即可 |

### 二期优先级 P2 — 运营与增长

| 项 | 内容 |
|---|---|
营销工具 | 秒杀、拼团、满减满折、限时折扣、预售；优惠券升级为店铺券/品类券/商品券 |
推荐 | 首页猜你喜欢、详情页关联推荐、购物车凑单推荐 |
会员 | 等级、积分、成长值、会员价 |
内容 | 品牌馆内容化、专题页、直播入口 |
消息 | 短信验证码登录/通知、App 推送、邮件 |
发票 | 电子发票开具与抬头管理 |
数据 | 经营看板升级为多维度分析；导出一期没有的报表 |
质量 | GitHub Actions CI（`mvn test` + `pnpm build`）、前端 TypeScript 迁移、Playwright 端到端、前端组件测试 |
架构 | 拆单与服务化、库存多仓、缓存层（一期 Redis 只做幂等与锁） |

### 一期明确不做、也不要在一期埋的

多仓库存、分销/推广、会员等级、商品 SPU 与类目属性库（标准分类属性字典）、国际化。这些一期都没有钩子，二期真要做时按需加，不要提前抽象。

## 首批落地文件

- `D:\work\project\coding\kr-mall\backend\mall\src\main\resources\db\migration\V1__baseline.sql`
- `D:\work\project\coding\kr-mall\backend\mall\src\main\java\com\kr\mall\entity\ProductSku.java`
- `D:\work\project\coding\kr-mall\backend\mall\src\main\java\com\kr\mall\service\OrderCheckoutService.java`
- `D:\work\project\coding\kr-mall\frontend\mall\src\composables\useSkuMatrix.js`
- `D:\work\project\coding\kr-mall\frontend\mall\src\styles\tokens.css`

蓝本精读参照：`OrderCheckoutService.java`、`ProductRepository.java`、`ProductService.java`、`CartService.java`、`docs/sql/00-schema.sql`。
