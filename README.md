# KR 商城（kr-mall）

一个 B2B2C 多商户商城演示项目：Spring Boot 3.5 + Spring Data JPA + MySQL 8 + Vue 3 + Vite + Element Plus + JWT。

支持：注册登录（买家/商家）、商品浏览与搜索、购物车、按店铺拆单下单、优惠券、模拟支付、订单状态机、取消与超时关单、退款与退货、商家后台、平台管理后台、站内通知。

> 当前状态：**功能闭环已完成，后端已完成一轮简化与业务加固**（评价需已购、登录限流、口令强度、领券状态、评价统计、购物车店铺名）。
> 前端全站（买家侧 + 管理员 / 商家后台）已统一到品牌设计系统，明暗主题一致；旧的 legacy 暗色样式已移除。

---

## 目录结构

```
backend/mall/                    后端（Maven 工程，包名 com.kr.mall）
  src/main/java/com/kr/mall/
    common/    Result、BusinessException、GlobalExceptionHandler
    config/    CORS、拦截器、口令编码器、幂等存储实现
    controller/ 全部 HTTP 入口（本项目无独立业务层，Service 仅在订单取消/幂等处拆分）
    entity/    User / Product / CartItem / Order / OrderItem / Coupon / Review / Shop / Category
    repository/ Spring Data JPA
    service/   订单取消、下单幂等、超时关单
    util/      JwtUtil
  src/main/resources/application.yml、data.sql（演示数据）
frontend/mall/                   前端（Vite + Vue 3）
  src/api/request.js             Axios 封装（拆包、鉴权、错误提示）
  src/router/index.js            路由与前置守卫
  src/stores/user.js             Pinia 用户态
  src/views/                     页面（含 admin/ 与 merchant/ 子目录）
docs/
  deploy.md                      生产部署（Nginx 反代、环境变量）
  sql/                           需要人工执行的 DDL
```

---

## Docker 一键启动（推荐）

本机无需安装 Java / MySQL / Redis，一条命令起全套开发环境：

```bash
cp .env.example .env          # 首次执行：把 JWT_SECRET 换成 openssl rand -hex 32 的结果
docker compose up -d --build
```

| 服务 | 宿主地址 |
|---|---|
| 前端（Vite HMR） | http://localhost:25173 |
| 后端 API | http://localhost:28088 |
| JDWP 远程调试 | localhost:25005 |
| MySQL | 127.0.0.1:23306（root / root） |
| Redis | 127.0.0.1:26379 |

> 宿主端口不是默认的 5173/8088/3306/6379：本机同时跑着另外两套商城开发栈，默认端口会被占用。容器内端口仍是标准的 5173 / 8088 / 3306 / 6379，容器之间用服务名互访，只有宿主映射改成了上表的值。


表结构由 Hibernate 自动创建；开发栈通过 `dev` profile 加载 `data.sql` 演示数据（默认 profile 与生产均不加载）。

常用操作：

```bash
docker compose logs --tail=200 backend       # 看日志
docker compose exec -T backend mvn -q compile  # 改完 Java 代码后编译，devtools 自动重启
docker compose --profile tools run --rm backend-test   # 跑测试（H2，不依赖 MySQL）
docker compose down                          # 停止（保留数据）
```

生产镜像：

```bash
cp .env.prod.example .env.prod     # 填强口令与 JWT_SECRET
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

完整说明（安装 Docker Desktop、镜像加速、热更新、排障）见 [docs/docker.md](docs/docker.md)。

---

## 快速开始（本机运行）

### 1. 准备数据库

```sql
CREATE DATABASE kr_mall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

表结构由 JPA `ddl-auto=update` 自动创建（含 `cart_items` / `user_coupons` 唯一索引、`products.version` 乐观锁列）；演示数据**仅在 `dev` profile 下**由 `data.sql` 幂等插入，默认 profile 与 `prod` 均不加载。

> 已有数据的旧库请先备份，再执行 `docs/sql/05-refactor-migration.sql`（补索引、乐观锁列与唯一约束）。

### 2. 启动后端

```powershell
# 必填：JWT 密钥（≥32 字节，缺失会直接启动失败）
# 方式一：只对当前终端窗口生效
$env:JWT_SECRET = "<请替换为 32 字节以上的随机字符串>"

# 方式二（推荐）：写入用户级环境变量，新开的终端 / IDEA / VS Code 都会继承
#   注意：密钥不要写进 application*.yml，那是要提交到仓库的文件
[Environment]::SetEnvironmentVariable('JWT_SECRET', '<同上>', 'User')
# 写入后需新开一个终端（已运行的进程不会自动拿到新变量）

# 幂等存储：默认 memory（单机开发零依赖，无需 Redis）
# 想在本地验证 Redis 链路时再显式打开（此时必须先启动 Redis，否则应用会启动失败）
# $env:IDEMPOTENCY_STORE = "redis"
# $env:REDIS_HOST = "localhost"

cd backend\mall
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"   # Windows；dev 才会插入演示数据
# SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run            # macOS / Linux
```

> 不设置 profile 时应用仍能启动并自动建表，但**不会插入演示账号和商品**（默认 `sql.init.mode=never`）。

服务监听 `http://localhost:28088`。

> 验证密钥是否生效：启动日志无「JWT 密钥未配置/长度不足」即为通过；
> 或调用 `POST /api/auth/login` 能拿到 token 且能访问 `/api/orders`。

### 3. 启动前端

```powershell
cd frontend\mall
npm install
npm run dev
```

访问 `http://localhost:25173`。开发期 `/api` 由 Vite 代理到 `localhost:28088`。

### 4. 运行测试

```powershell
cd backend\mall
.\mvnw.cmd test
```

测试使用 H2 内存库 + 进程内幂等存储（`src/test/resources/application-test.yml`），
**不依赖本地 MySQL / Redis，也不需要设置 `JWT_SECRET`**，可直接在 CI 跑。

当前覆盖：注册/登录/BCrypt 哈希、口令强度、登录失败限流、登出吊销旧 token、商家入驻审核、受保护接口 401、下单金额重算、前端金额篡改无效、库存不足整体回滚、同 `X-Request-Id` 幂等、取消回补库存与退券且不重复回补、已支付不可取消、多店拆单整批退券、退款与退货审核（库存/券回补）、站内通知（店铺审核与售后结果）、领券与抢光状态、评价需已购与重复评价、评价统计、购物车店铺快照、商家越权、地址默认互斥与上限。

---

## 演示账号

`data.sql` 会创建两个演示账号（**仅开发环境**）：

| 角色 | 用户名 | 说明 |
|---|---|---|
| 平台管理员 | `admin` | 可进入 `/admin` 后台 |
| 商家 | `merchant` | 关联官方店铺，可进入 `/merchant` 后台 |

演示账号只在 `dev` profile 下由 `data.sql` 创建。口令从 `frontend/mall/.env.development.local`（已被 gitignore，模板见 `.env.development.example`）读取，登录页的快捷填充仅在 `vite dev` 下显示；生产构建不包含该区域与任何明文口令。

**生产库不得存在这些账号**；生产 profile 已禁止加载 `data.sql`（`sql.init.mode=never`）。

---

## 环境变量

| 变量 | 必填 | 默认值 | 说明 |
|---|---|---|---|
| `JWT_SECRET` | **是** | 无 | HS256 签名密钥，≥32 字节；缺失/过短启动失败 |
| `JWT_EXPIRATION` | 否 | `7200000` | Token 有效期（毫秒，默认 2 小时） |
| `CORS_ALLOWED_ORIGINS` | 建议 | `http://localhost:25173` | 允许的前端来源，逗号分隔，禁止 `*` |
| `REDIS_HOST` / `REDIS_PORT` | 建议 | `localhost` / `6379` | 幂等存储 |
| `REDIS_PASSWORD` / `REDIS_DATABASE` | 否 | 空 / `0` | 幂等存储 |
| `IDEMPOTENCY_STORE` | 否 | `memory`（开发） | `redis`（生产必须）/ `memory`（仅单机开发） |
| `IDEMPOTENCY_TTL_SECONDS` | 否 | `1800` | 幂等键保留时长 |
| `ORDER_PENDING_TIMEOUT_MINUTES` | 否 | `30` | 未支付订单保留时长 |
| `ORDER_TIMEOUT_SCAN_INTERVAL_MS` | 否 | `60000` | 超时关单扫描间隔 |
| `VITE_API_BASE_URL` | 否 | `/api` | 前端接口前缀（构建时生效） |
| `LOGIN_MAX_FAILURES` | 否 | `5` | 同一「用户名+IP」允许的登录失败次数 |
| `LOGIN_LOCK_MINUTES` | 否 | `5` | 登录失败计数窗口 / 锁定时长（分钟） |
| `AUTH_THROTTLE_STORE` | 否 | `memory`（生产 `redis`） | 登录失败计数存储：`memory` / `redis` |
| `SCHEDULER_LOCK_ENABLED` | 否 | `true` | 多实例超时关单锁（需要 Redis） |
| `SCHEDULER_LOCK_TTL_SECONDS` | 否 | `120` | 调度锁兜底过期时间 |

**生产 profile 额外必填**（缺失会导致启动失败，见 `application-prod.yml`）：

| 变量 | 说明 |
|---|---|
| `DB_URL` | JDBC 连接串 |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库账号口令 |
| `SERVER_PORT` | 监听端口，默认 8088 |
| `DB_POOL_SIZE` | Hikari 连接池大小，默认 20 |

---

## 接口与鉴权

统一响应体：

```json
{ "code": 200, "message": "ok", "data": {} }
```

`code` 语义：`200` 成功；`400` 参数/业务拒绝；`401` 未登录；`403` 越权；`404` 不存在；`409` 状态冲突/库存不足；`500` 服务端异常。

> 重构后：HTTP 状态码与 `code` 对齐（例如业务拒绝返回 HTTP 400 + `{"code":400}`），
> 前端拦截器同时兼容两种读取方式。列表接口统一返回分页结构：
> `{ content, page, size, totalElements, totalPages }`，`page` 从 0 开始，`size` 上限 100。

| 路径前缀 | 鉴权 | 说明 |
|---|---|---|
| `/api/auth/**` | 公开 | 注册、登录 |
| `POST /api/auth/logout` | 登录 | 登出并使旧 token 立即失效 |
| `GET /api/auth/me` | 登录 | 当前用户资料（含商家店铺审核状态） |
| `/api/products/**`、`/api/categories/**` | 公开 | 商品与分类浏览（仅平台公共分类） |
| `GET /api/user-actions/reviews/{productId}` | 公开 | 商品评价列表（分页，路径必须是数字商品 ID） |
| `GET /api/user-actions/reviews/orders` | 登录 | 当前用户对某商品可评价的订单 |
| `/api/cart/**`、`/api/orders/**`、`/api/user-actions/**` | 登录 | 其余用户私有接口（含站内通知） |
| `/api/admin/**` | ADMIN | 平台后台 |
| `/api/merchant/**` | MERCHANT 且已绑定店铺 | 商家后台（按 `shopId` 隔离数据；管理员请使用 `/api/admin/**`） |

鉴权实现：`config/JwtInterceptor`（登录）、`AdminInterceptor`（管理员）、`MerchantInterceptor`（商家）。
Controller 内一律通过 `common/AuthContext` 取当前用户/店铺，**不信任前端传入的 userId/shopId**。

---

## 订单状态机

```
PENDING ──支付──▶ PAID ──发货──▶ SHIPPED ──确认收货──▶ COMPLETED
   │
   └──取消/超时──▶ CANCELLED
```

| 流转 | 触发方 | 副作用 |
|---|---|---|
| `PENDING → PAID` | 用户（`POST /api/orders/pay/{id}`） | 无 |
| `PENDING → CANCELLED` | 用户取消 / 超时任务 | 回补库存；整批取消时退回优惠券 |
| `PAID → SHIPPED` | 商家 | 无 |
| `SHIPPED → COMPLETED` | 管理员 | 无 |
| 其他 | — | 一律拒绝（409） |

关键约束：

- 状态用枚举 `OrderStatus` 定义，迁移表是唯一权威；所有迁移走 `OrderRepository` 的条件 UPDATE，并发下只有一次生效；
- 已支付订单**不能**取消（未实现退款流程）；
- 管理员不能直接把订单改成 `CANCELLED`（必须走取消接口，以保证库存回补）。

---

## 金额 / 库存 / 幂等规则

**金额**：完全由后端重算（前端传入的金额字段一律忽略）。单价取商品当前价 × 数量，并写入 `OrderItem` 快照；优惠券抵扣上限为本单金额，实付不为负；多店拆单时优惠按原价占比分摊，最后一店吃掉取整尾差。

**库存**：下单即扣减（预占），使用 `UPDATE ... SET stock = stock - ? WHERE stock >= ?` 原子完成；失败整体回滚。取消/超时关单用 `stock = stock + ?` 回补，只有状态迁移成功的那一次才回补。

**幂等**：
- 下单必须带 `X-Request-Id`，同一用户 + 同一 ID 只处理一次，重复提交返回首次结果；
- 存储默认内存实现（单机开发零依赖）；生产 profile 默认 Redis（`SETNX + TTL`），多实例必须用 Redis；
- 结果标记在事务提交后写入，回滚会释放占位。

**并发**：库存扣减、优惠券核销/退券、订单状态迁移、购物车唯一性均由数据库条件 UPDATE 保证，不依赖 JVM 锁：
- 优惠券领取：`remain_count > 0` 与 `remain_count - 1` 合并在一条 UPDATE 中，并加 `(user_id, coupon_id)` 唯一索引，不会超发/重复领取；
- 优惠券使用：`status = 'USED' WHERE status = 'UNUSED'`，两个并发结算不可能同时用掉同一张券；
- 整批取消退券：取消前先 `SELECT ... FOR UPDATE` 锁券，再把「是否整批取消」与「改回 UNUSED」合并成一条条件 UPDATE，避免并发取消时券永远卡在 USED。

---

## 已知限制

| # | 限制 | 影响 |
|---|---|---|
| 1 | 已修复：支持退款与退货 | 未发货订单可仅退款；已发货/已完成订单可申请退货，商家同意后买家填物流单号，确认收货后退款 |
| 2 | 评价必须关联已支付订单 | 未购买不能评价；商品详情页需选择订单 |
| 3 | 已修复：拆单返回全部订单 | 结算响应 `data.orders` 为本批次生成的全部订单 |
| 4 | `data.sql` 含演示数据 | 默认与 `prod` 不加载，仅 `dev` profile 加载；生产库仍需确认无演示账号 |
| 5 | 已修复：登录限流支持多实例 | 生产使用 Redis 共享失败计数；Redis 不可用时降级进程内并记录警告 |
| 6 | 已修复：商家入驻需审核 | 新注册商家的店铺为待审核，管理员通过后才能使用商家接口 |
| 7 | 已修复：登出可服务端吊销 | 登出后该账号在所有设备上的旧 token 立即失效 |
| 8 | 已修复：超时关单支持多实例 | Redis 调度锁保证同一时刻只有一个实例扫描；单机可关闭 |
| 9 | 存量库需手工执行升级脚本 | 已有数据请依次执行 `docs/sql/05` ~ `docs/sql/10` |
| 10 | 通知为站内轮询 | 未接入邮件/短信；未读数每 60 秒刷新，页面内即时更新 |

---

## 生产部署

### 1. 建库建表

生产使用 `ddl-auto=validate`，**不会自动建表**，首次部署前先执行：

```bash
mysql -u <user> -p -e "CREATE DATABASE kr_mall DEFAULT CHARACTER SET utf8mb4;"
mysql -u <user> -p kr_mall < docs/sql/00-schema.sql
```

`docs/sql/00-schema.sql` 由开发库结构导出，与实体完全对应（含 `cart_items` 唯一索引、`orders` 批次号索引、`reviews` 评价唯一约束）。
存量库升级请依次执行 `docs/sql/05-refactor-migration.sql`、`docs/sql/06-review-unique.sql`、`docs/sql/07-token-version.sql`、`docs/sql/08-refund.sql`、`docs/sql/09-return-refund.sql`、`docs/sql/10-notification.sql`。
后续每次改表都以增量脚本形式追加到 `docs/sql/`，不要依赖 Hibernate 自动改表。

### 2. 启动

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL='jdbc:mysql://db:3306/kr_mall?useSSL=true&serverTimezone=Asia/Shanghai'
export DB_USERNAME=...  DB_PASSWORD=...
export JWT_SECRET='<至少 32 字节的随机串>'
export CORS_ALLOWED_ORIGINS='https://mall.example.com'
export REDIS_HOST=...   IDEMPOTENCY_STORE=redis

java -jar target/mall-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

> 也可以直接用 `--spring.profiles.active=prod` 传参；两种方式等效。
> 任一必填环境变量缺失时应用会**启动失败**并指出缺失的占位符——这是有意的 fail-fast。

### 3. 开发 / 生产配置差异

| 配置 | 开发（`dev` profile） | 生产（`prod`） |
|---|---|---|
| `spring.jpa.hibernate.ddl-auto` | `update`（自动建表） | `validate`（只校验，需先执行 `00-schema.sql`） |
| `spring.jpa.show-sql` | `false`（排障时临时改 true） | `false` |
| `spring.sql.init.mode` | `always`（加载演示数据） | `never`（禁止演示账号/商品） |
| `jwt.secret` | 环境变量 | 环境变量（强随机，定期轮换） |
| `app.cors.allowed-origins` | `localhost:25173` | 真实域名白名单 |
| `app.idempotency.store` | `memory` 可接受 | 必须 `redis` |
| 登录失败限流 | 进程内（单实例） | Redis 共享计数（多实例） |
| 超时关单调度锁 | 可关闭（单机） | 保持开启（多实例只跑一个） |
| 数据库账号口令 | 本地默认值 | 仅环境变量 |
| 前端 `/api` 转发 | Vite 代理 | Nginx 反向代理（见 `docs/deploy.md`） |

> 不激活任何 profile 时：`ddl-auto=update`、`show-sql=false`、`sql.init.mode=never`（能建表但没有演示账号/商品）。
> `dev` 与 `prod` 不要同时激活：Spring 按声明顺序 last-wins，`prod,dev` 会让 dev 的 `always` 生效。

### 4. 日志与排障

- 每个请求都会分配 `traceId`（复用请求头 `X-Request-Id`，没有则自动生成），
  同时写入日志 MDC 与响应头 `X-Request-Id`，前端报障时可直接用它检索日志；
- 日志**不记录**请求头、请求体、响应体，因此不会出现 token、口令、手机号；
- 日志行格式：`10:39:13.320 INFO  [traceId] c.n.mall... - GET /api/orders -> 200 (12ms)`。

---

## 常见问题

**启动报「JWT 密钥未配置」/「密钥长度不足」**：设置 `JWT_SECRET`（≥32 字节）后重启。

**下单报 500 / 连接 Redis 失败**：`IDEMPOTENCY_STORE=redis` 但 Redis 没启动。
开发环境删掉该变量（默认 `memory`）；生产环境必须先起 Redis——此时应用会在启动阶段直接失败并提示，而不是等到下单才报错。

**加购出现了重复条目**：确认已执行 `docs/sql/01-cart-items-unique.sql`。

**刷新 `/orders` 出现 404**：生产反向代理缺少 history 回退（`try_files ... /index.html`），见 `docs/deploy.md`。

**生产启动报 `Schema-validation: missing table ...`**：没有先执行 `docs/sql/00-schema.sql`，或执行到了别的库。

**生产启动报 `Could not resolve placeholder 'DB_URL'`**：漏配环境变量（见「生产部署」）。

**商品/分类中文显示成乱码（如「婵傚爼绶冲」）**：`data.sql` 被按平台默认编码读入后再以 UTF-8 存储。
已通过 `spring.sql.init.encoding: UTF-8` 修复根因；已乱码的存量库执行一次
`docs/sql/03-fix-seed-encoding.sql` 即可纠正（按主键定点修复，保留 ID）。
