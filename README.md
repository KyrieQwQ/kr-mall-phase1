# KR 商城（kr-mall）

综合百货自营电商的一期实现：Spring Boot 3.5 + Vue 3。以 `nailong-mall` 为蓝本重做商品模型与买家端视觉。

一期能跑通「浏览 → 筛选 → 选规格 → 加购 → 结算 → 支付(mock) → 售后」的完整链路，
后端 71 个集成测试全绿，全部命令都在 Docker 内执行，宿主不装 Java / Node / MySQL / Redis。

> 二期路线见 [docs/ROADMAP-v2.md](docs/ROADMAP-v2.md)，一期设计见 [docs/plans/2026-11-25-kr-mall-phase1.md](docs/plans/2026-11-25-kr-mall-phase1.md)。

---

## 一期做了什么

| 能力 | 状态 |
|---|---|
| 多规格 SKU（规格组 × 规格值 → 组合，独立价格与库存） | 完成 |
| 两级分类（一级频道 `/c/slug` + 二级分类） | 完成 |
| 品牌馆与品牌筛选 | 完成 |
| 品牌 + 价格区间 + 规格筛选，筛选状态全在 URL | 完成 |
| 商品参数表与 4 件商品参数对比 | 完成 |
| 购物车 / 下单 / 库存 / 售后全链路按 SKU 记账 | 完成 |
| 支付 | **mock**：`POST /api/orders/pay/{id}` 直接把待支付改成已支付 |
| 售后 | 仅退款 + 退货退款，商家/平台审核，库存与券回补 |
| 自营 + POP 数据结构（`shops`、商家后台保留） | 一期只有「KR 自营」一家店 |
| 视觉 | 货架价签体系，白 / 暗双主题 |

**一期没有做**：真实支付、对象存储、短信、物流轨迹、发票、搜索引擎、购物车勾选、用户改密、商家入驻申请流、三级分类。都是二期项，见路线图。

## 技术栈

- 后端：Java 17、Spring Boot 3.5.0、Spring Data JPA、MySQL 8、Redis 7、JWT（jjwt 0.11.5）、Flyway
- 前端：Vue 3.5、Vite 5、Pinia 2、vue-router 4、Element Plus（仅后台与弹窗）、axios
- 测试：后端 JUnit 5 + TestRestTemplate + H2；前端 Vitest（只测纯函数）
- 运行：Docker Compose（开发栈 4 服务 + 一次性的 backend-test）

## 目录结构

```
backend/mall/
  src/main/java/com/kr/mall/
    common/       Result、分页、异常处理、AuthContext
    config/       拦截器（JWT/管理员/商家）、幂等存储、TraceId
    controller/   前台 5 个 + 后台 2 个 + 鉴权
    dto/          record 形式的入参与视图
    entity/       Product / ProductSku / ProductSpecGroup / ProductSpecValue / ProductParam / Brand ...
    repository/   Spring Data JPA + 目录类原生查询
    service/      查询、写入、下单、取消、退款、分类、品牌、地址、优惠券、通知
  src/main/resources/
    application*.yml
    db/migration/ V1 基线 → V2 目录 → V3 SKU 运行时 → V4 分类去店铺维度
    data.sql      dev 演示数据（由 backend/tools/gen_data_sql.py 生成）
  tools/          gen_data_sql.py（演示数据生成）、e2e_smoke.py（端到端冒烟）

frontend/mall/
  src/
    api/          按领域拆的接口封装
    components/   PriceTag、ProductCard、ProductGrid、SkuSelector、FilterBar、CatalogBrowser、Pager
    composables/  useSkuMatrix、useFilterQuery、useTheme、useCompare
    styles/       tokens.css（设计变量）、base.css、admin.css、element.css、motion.css
    views/        买家端 11 页 + admin/ + merchant/
docs/             设计体系、部署、路线图、一期计划
```

## 快速开始（全 Docker）

宿主只需要 Docker 与浏览器。

```bash
cp .env.example .env          # 首次：把 JWT_SECRET 换成 openssl rand -hex 32 的结果
docker compose up -d --build
```

| 服务 | 地址 | 容器内 |
|---|---|---|
| 前端（Vite） | http://localhost:15173 | 5173 |
| 后端 API | http://localhost:18088 | 8088 |
| MySQL | 127.0.0.1:13306 | 3306 |
| Redis | 127.0.0.1:16379 | 6379 |
| JDWP 调试 | localhost:15005 | 5005 |

> 宿主端口统一在默认端口前加 `1`，表示这是**一期**项目；容器内仍是标准端口，容器之间用服务名互访。
> 二期若并行开发，宿主端口加 `2` 即可，不需要改容器内部。

表结构由后端启动时的 Flyway 迁移创建；`dev` profile 会加载 `data.sql` 演示数据（默认 profile 与生产都不加载）。

### 演示账号

| 角色 | 用户名 | 口令 | 说明 |
|---|---|---|---|
| 平台管理员 | `admin` | `Kr@Admin2026` | 后台 `/admin` |
| 商家 | `merchant` | `Kr@Merchant2026` | 店铺「KR 自营旗舰店」，后台 `/merchant` |
| 买家 | `buyer` | `Kr@Buyer2026` | 普通用户，可直接加购下单 |

> 这三个账号只在 dev 的 `data.sql` 里，生产库不得存在；口令写在 README 里是为了演示方便，
> 上线前必须删除这三个账号或改掉口令。生产环境改用 `BOOTSTRAP_ADMIN_*` 创建管理员（见 docs/deploy.md）。

### 常用命令

```bash
docker compose logs --tail=200 backend        # 看日志
docker compose exec -T backend mvn -q compile # 改 Java 后编译，devtools 自动重启
docker compose --profile tools run --rm backend-test              # 后端测试（H2）
docker compose --profile tools run --rm backend-test mvn -B test -Dtest=SkuOrderFlowTest
docker exec kr-frontend-dev pnpm build        # 前端构建
docker exec kr-frontend-dev pnpm test:unit    # 前端单测
docker exec kr-frontend-dev pnpm lint         # 前端静态检查（warning 不阻断）
docker exec kr-frontend-dev pnpm format       # Prettier 格式化
docker exec -it kr-mysql-dev mysql -uroot -p kr_mall   # 进库
docker compose down                           # 停止（保留数据卷）
```

端到端冒烟（需要栈已启动）：

```bash
PYTHONIOENCODING=utf-8 python backend/tools/e2e_smoke.py
```

## 数据模型要点

- **商品不持有价格与库存**：`products` 只有 `min_price / max_price / total_stock` 三个聚合值（由 SKU 汇总而来），
  真实价格与库存都在 `product_sku` 上
- **规格是商品级的**：`product_spec_group`（颜色、容量）与 `product_spec_value`（黑、128GB）挂在商品下，
  不建全局字典——同名规格在商品之间互不影响
- **SKU 用唯一键防重**：`product_sku.spec_key` 是规格值 ID 升序拼接的字符串，同一组合提交两次不会被建两次
- **规格值归属关系存在关联表**：`product_sku_spec_value`，筛选与 facet 统计靠它跨 SKU 查询
- **删除 SKU 是软删**（`active=false`），因为历史订单退款回补库存时还要用它
- **订单明细存快照**：`sku_id` + `sku_spec_text` + 商品名/图/价，SKU 改名或下架都不回溯历史订单

## 接口约定

- 统一前缀 `/api`，统一响应 `{ code, message, data }`，HTTP 状态码与业务码对齐
- 分页 `{ content, page, size, totalElements, totalPages }`，`page` 从 0 开始，`size` 上限 100
- 鉴权 `Authorization: Bearer <token>`；路径级：`/api/admin/**` 需 ADMIN，`/api/merchant/**` 需已绑定店铺的 MERCHANT
- 下单必须带 `X-Request-Id`（1-64 字符），同一用户同一 ID 只处理一次
- 买家端筛选参数：

| 参数 | 形式 | 语义 |
|---|---|---|
| `category` | slug，如 `digital` | 一级分类自动包含其二级分类 |
| `brand` | `1,3` | 同维度取并集 |
| `price` | `1000-3000`、`1000-`、`-3000` | 与商品价格区间相交 |
| `spec` | `颜色:黑,容量:128GB` | 不同规格组取交集，同组多值取并集 |
| `sort` | `default` / `sales_desc` / `price_asc` / `price_desc` / `new` | |
| `q` | 关键字 | 匹配商品名称 |

## 订单状态机

`PENDING → PAID → SHIPPED → COMPLETED`，另有 `CANCELLED`、`REFUNDING`、`REFUNDED`、`RETURNING`、`RETURN_SHIPPED`。
合法迁移集中在 `entity/OrderStatus`，所有变更走条件 UPDATE，并发下只有一个请求能迁移成功。

金额、库存、优惠券全部由后端重算与校验：前端传的金额一律忽略，库存用 SKU 级原子 UPDATE 扣减。
下单扣库存分两段（先 SKU 后商品聚合），取消与退款按相反流程回补，两段都按 ID 升序以避免死锁。

## 测试

后端（H2 + 真实 HTTP，不依赖 MySQL / Redis）：

```
AuthFlowTest / CartFlowTest / OrderFlowTest / RefundFlowTest / CouponFlowTest / ReviewFlowTest
NotificationFlowTest / AddressFlowTest / MerchantOnboardingTest / MerchantSecurityTest
SkuProductCrudTest / SkuOrderFlowTest / ChannelFilterTest / CompareTest
CatalogGuardTest / AnalyticsRevenueTest
```

共 71 个用例。前端 Vitest 覆盖 `useSkuMatrix`（规格矩阵）与 `useFilterQuery`（URL ↔ 筛选对象），共 16 条；
`pnpm lint` 用 ESLint 9 + eslint-plugin-vue，rule 以 warning 输出为主，不阻断构建。

## 文档

- [docs/design/tokens.md](docs/design/tokens.md) — 设计体系：色板、排版、五条原则、双主题
- [docs/deploy.md](docs/deploy.md) — 生产部署
- [docs/docker.md](docs/docker.md) — Docker 使用与排障
- [docs/ROADMAP-v2.md](docs/ROADMAP-v2.md) — 二期路线与一期遗留技术债
- [docs/plans/2026-11-25-kr-mall-phase1.md](docs/plans/2026-11-25-kr-mall-phase1.md) — 一期实施计划
