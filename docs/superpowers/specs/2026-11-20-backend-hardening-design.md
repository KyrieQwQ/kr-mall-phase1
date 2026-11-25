# 后端简化与业务加固

- 日期：2026年11月20日
- 状态：待审批
- 范围：`backend/mall`（Spring Boot 3.5 + JPA + MySQL/H2）
- 关联文档：`2026-11-20-frontend-brand-redesign-design.md`（买家侧四页 UI）

---

## 一、意图

功能闭环已经完成，后端主要机制（金额重算、库存原子扣减、下单幂等、条件 UPDATE、防越权）都已到位。本轮做两件事：

1. **简化**：去掉重复代码和不必要的持久化调用，不改变任何对外行为。
2. **业务加固**：补上 README「已知限制」里成本低、收益明确的四项——领券中心状态、登录限流与口令强度、评价需已购、评价统计。

不做架构重写：不拆 `OrderCheckoutService`、不引入 Lombok、不换统一 `Result` 类型、不改鉴权模型。

## 二、目标 / 非目标

### 目标

- 删除托管实体上多余的 `save()`，依赖 JPA 脏检查写库。
- 订单状态迁移的前置校验收敛到一处，四处调用文案一致。
- 领券中心返回「已领取」「已抢光」，前端不再靠点击报错。
- 登录失败限次，注册口令要求至少 8 位且含字母和数字。
- 评价必须关联本人已支付订单，同一订单同一商品只能评价一次。
- 商品详情返回平均分与评价总数。
- 以上行为都有接口级测试覆盖。

### 非目标

- 退款流程、商家入驻审核、服务端 token 吊销、多实例分布式调度（ShedLock）。
- 不引入新依赖（限流用进程内实现，不新增 Redis 数据结构）。
- 不改前端页面结构之外的部分（前端适配在本轮 UI 重写中一并完成）。
- 不做全仓库 DTO 化（管理后台继续返回 `Shop` / `Category` / `Address` 实体，这些实体无敏感字段）。

### 反目标

- 为了「更优雅」改动库存、金额、幂等、状态机的事务边界。
- 让限流在 Redis 不可用时静默放行。
- 评价校验放宽到「未支付订单也能评价」。
- 纯简化批次里出现任何可观察的行为变化。

## 三、纯简化（批次 1，不改行为）

| # | 位置 | 改动 | 理由 |
|---|---|---|---|
| 1 | `ProductService.updateForMerchant/updateForAdmin` | 删除 `productRepository.save(product)` | 实体在事务内由持久化上下文管理，脏检查自动 flush；多一次 `save` 只是多一次 merge |
| 2 | `AdminService.updateCategory/updateUserStatus/updateShopStatus` | 同上 | 同上 |
| 3 | `MerchantService.updateShop` | 同上 | 同上 |
| 4 | `CartService.updateQuantity` | 同上 | 同上 |
| 5 | `OrderStatuses` | 新增 `requireTransition(current, target, actionLabel)` | 统一 4 处重复的「当前状态 → 目标状态」前置校验与错误文案 |
| 6 | `OrderService.pay`、`MerchantService.ship`、`AdminService.updateOrderStatus`、`OrderCancellationService.cancel` | 改用第 5 项 | 减少分支重复；条件 UPDATE 仍保留，并发兜底不变 |
| 7 | `OrderViewAssembler.assemble(Order)` | 改为 `assemble(List.of(order)).get(0)` | 消除重复的明细查询代码 |
| 8 | `OrderCancellationService.cancelForUser` | 二次查询改 `orElseThrow` | 消除可能返回 `null` 的路径（该方法被 `OrderService.cancel` 直接装配） |
| 9 | 全仓库 | 清理无用 import 与过时注释 | 低成本一致性 |

统一后的错误文案：

- 前置检查：`订单当前状态为「待支付」，不能发货`（动作词由调用方传入：支付 / 发货 / 取消 / 变更）。
- 并发兜底仍为：`订单状态已变化，请刷新后重试`（409）。

## 四、业务加固（批次 2–4）

### 4.1 领券中心状态

**现状**：`GET /api/user-actions/coupons/center` 返回全部 `Coupon` 实体，不区分已领 / 抢光；前端点击后由后端报「您已领取过」或「已抢光」。

**改动**：

- 新增 DTO `CouponCenterView`：
  ```java
  record CouponCenterView(
      Long id, String name,
      BigDecimal minAmount, BigDecimal discountAmount,
      Integer totalCount, Integer remainCount,
      boolean claimed, boolean soldOut
  )
  ```
- `UserCouponRepository` 新增：
  ```java
  @Query("select uc.couponId from UserCoupon uc where uc.userId = :userId")
  List<Long> findCouponIdsByUserId(@Param("userId") Long userId);
  ```
- `CouponService.center(Long userId)`：一次查模板、一次查当前用户已领券 ID 集合；`soldOut = remainCount == null || remainCount <= 0`；`claimed = 集合包含该模板`。
- `UserActionController.couponCenter` 从 `AuthContext.userId(request)` 传入 userId。
- 接口路径与鉴权不变（该路径本就需要登录）。

**兼容性**：原有字段全部保留，新增两个布尔字段；旧前端不受影响。

**前端适配**：Profile 领券中心票券显示「已领取」「已抢光」禁用态与剩余数量。

### 4.2 登录限流与口令强度

**现状**：登录无失败次数限制；注册口令只要求 6~72 位任意字符。

**限流设计**：

- 新增 `service/LoginThrottle`（进程内，`ConcurrentHashMap`）：
  - key = `username.toLowerCase() + "@" + clientIp`；
  - 窗口内失败达到 `login-max-failures`（默认 5）后拒绝，窗口长度 `login-lock-minutes`（默认 5）；
  - 成功登录清除该 key；窗口过期后惰性重置；
  - 每 10 分钟清理一次过期条目（复用已有的 `@Scheduled` 能力），防止内存增长。
- 超限时抛 `BusinessException(429, "尝试过于频繁，请 5 分钟后再试")`；`GlobalExceptionHandler` 已支持 429 → HTTP 429。
- 计数时机：用户不存在、口令错误都记为失败；密码正确但账号被封禁**不**计入（不是撞库）。
- `AuthService.login(LoginRequest, String clientIp)`；`AuthController` 传 `request.getRemoteAddr()`。
- 不信任 `X-Forwarded-For`（可伪造）；如部署在反向代理后，需要按部署拓扑另行配置，文档中说明。

**口令强度**：

- `RegisterRequest.password` 增加：
  ```java
  @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
           message = "密码至少 8 位，且需同时包含字母和数字")
  ```
- 登录不校验强度，避免历史账号无法登录。
- 前端注册表单同步提示与前端校验。

**配置**（`application.yml`）：

```yaml
app:
  auth:
    login-max-failures: ${LOGIN_MAX_FAILURES:5}
    login-lock-minutes: ${LOGIN_LOCK_MINUTES:5}
```

**限制说明**：进程内实现只对单实例有效；多实例部署时各实例独立计数。本轮不做 Redis 计数，文档与 README 中标注。

### 4.3 评价需已购订单

**现状**：`ReviewRequest.orderId` 可选；不传时任意用户可评价任意商品。

**改动**：

- `ReviewRequest.orderId` 改为 `@NotNull(message = "请选择要评价的订单")`。
- `ReviewService.add` 校验：
  1. 订单属于当前用户；
  2. 订单包含该商品；
  3. 订单状态为 `PAID` / `SHIPPED` / `COMPLETED`（已支付及之后）；
  4. 同一 `(userId, orderId, productId)` 未评价过。
- `Review` 实体增加唯一约束 `uk_reviews_user_order_product (user_id, order_id, product_id)`。
- 新增「可评价订单」查询接口：
  ```
  GET /api/user-actions/reviews/orders?productId={id}
  ```
  需要登录，返回当前用户对该商品的可评价订单（已支付及之后、尚未评价）：
  ```java
  record ReviewableOrderView(Long orderId, LocalDateTime createdAt, String productName) {}
  ```
- **鉴权白名单收窄**：现有 `JwtInterceptor.isPublicReviewList` 对所有 `GET /api/user-actions/reviews/` 前缀直接放行，且不写 userId，会让新接口永远 401。改为只匹配「数字商品 ID」：
  ```java
  private static final Pattern PUBLIC_REVIEW_PATH =
          Pattern.compile("^/api/user-actions/reviews/\\d+$");
  ```
  匿名访问 `/reviews/1` 仍然公开；`/reviews/orders` 走正常登录校验。README 的公开接口表与鉴权说明同步更新。这不是改变鉴权模型，而是修正白名单的匹配精度。
- `OrderRepository` 新增单条投影查询，直接返回可评价订单行；**不加载订单明细**，一次查询完成状态过滤、商品匹配和已评价排除：
  ```java
  interface ReviewableOrderRow {
      Long getOrderId();
      LocalDateTime getCreatedAt();
      String getProductName();
  }

  @Query("""
          select o.id as orderId, o.createdAt as createdAt, i.productName as productName
          from Order o join o.items i
          where o.userId = :userId and i.productId = :productId
            and o.status in :statuses
            and not exists (select r.id from Review r
                            where r.userId = :userId and r.orderId = o.id and r.productId = :productId)
          order by o.createdAt desc
          """)
  List<ReviewableOrderRow> findReviewableOrders(...)
  ```
- `productName` 取订单明细快照 `OrderItem.productName`，与订单列表展示一致；商品改名不影响历史订单的可评价项名称。
- 路径 `/reviews/orders` 与已有的 `/reviews/{productId}` 在 Spring 中精确字面量优先；测试显式覆盖两者，防止映射竞争回归。

**前端适配**：商品详情页评价表单增加「选择订单」下拉，数据来自上述接口；没有可评价订单时禁用表单并提示「购买并支付后可评价」。

**数据迁移**：

- 同时更新两个地方，覆盖「新库」与「存量库」：
  - `docs/sql/00-schema.sql`：`reviews` 表加入 `uk_reviews_user_order_product`。生产首次部署只执行 00（Docker 的 `/docker-entrypoint-initdb.d/` 也只挂 00），新库必须有这个约束。
  - `docs/sql/06-review-unique.sql`：存量库升级脚本。先检查重复数据（同用户/订单/商品），保留最早一条、删除其余，再建唯一索引。
- 历史评价 `order_id` 为空的不受唯一索引影响（MySQL 唯一索引允许多个 NULL）。

### 4.4 评价统计

- `ReviewRepository` 新增：
  ```java
  @Query("select count(r), avg(r.rating) from Review r where r.productId = :productId")
  Object[] statsByProductId(@Param("productId") Long productId);
  ```
- `ProductView` 增加两个可空字段：`Long reviewCount`、`Double avgRating`。列表查询不填充（`null`），详情查询填充；旧前端忽略未知字段。
- `ProductService.detail` 调用统计，平均分保留 1 位小数（四舍五入）。
- 前端详情页展示「4.6 · 12 条评价」，评价列表继续分页。

### 4.5 购物车补充店铺名（前端 UI 依赖）

**现状**：`ProductSnapshot` 只有 `shopId`，前端购物车无法展示店铺，也无法提示「结算会按店铺拆单」。

**改动**：

- `ProductSnapshot` 增加 `String shopName`；平台商品（`shopId == null`）为 `"平台自营"`。
- `CartService.list` 在批量加载商品之后，按 `shopId` 批量查 `shops`（一次查询，沿用 `ProductService` 的做法），逐条填充。
- 商品已被删除时快照的 `shopName` 为 `null`。
- 不新增接口、不增加请求次数；前端在购物车行展示店铺名。

## 五、测试计划（批次 5）

新增接口级测试，沿用 `ApiTestBase`（H2 + 内存幂等）：

| 测试类 | 用例 |
|---|---|
| `AuthFlowTest`（扩展） | 口令 7 位拒绝；纯数字拒绝；弱口令注册返回 400；连续 5 次错误后第 6 次返回 429；成功后计数清零 |
| `CouponFlowTest`（新增） | 领取成功；重复领取 400；抢光后 400；center 返回 claimed/soldOut 正确 |
| `ReviewFlowTest`（新增） | 未支付订单不能评价；非本人订单 403；订单不含该商品 400；已支付可评价；重复评价 400；统计均分与数量正确；匿名访问 `/reviews/{id}` 200、匿名访问 `/reviews/orders` 401 |
| `MerchantSecurityTest`（新增） | 商家改/删别家商品 403；删除公共分类 403；管理员不能把订单改成 CANCELLED |
| `AddressFlowTest`（新增） | 首个地址自动默认；新增默认地址会清掉旧默认；超过 20 个返回 400 |
| `CartFlowTest`（新增） | 快照包含店铺名；平台商品为「平台自营」；商品删除后条目仍返回且 `available=false` |
| `OrderFlowTest`（保持） | 现有 7 个用例全部通过，证明简化批次没有改变行为 |

运行命令：`./mvnw test`（不依赖 MySQL / Redis）。

## 六、实施顺序与提交

1. **批次 1**：纯简化（第三节 1–9）。单独提交，测试全绿。
2. **批次 2**：领券中心 DTO 与查询。
3. **批次 3**：登录限流 + 口令强度（含配置）。
4. **批次 4**：评价需已购 + 可评价订单接口 + 唯一约束 + 统计 + 迁移脚本。
5. **批次 5**：购物车快照补充店铺名。
6. **批次 6**：测试补强。
7. **批次 7**：前端适配（注册提示、评价选单、评分统计、领券状态、购物车店铺名），与四页 UI 重写合并推进。
8. **批次 8**：管理 / 商家后台 UI（第二批）。

每个批次独立提交，提交信息写明「改了什么、为什么」。批次 1 完成后先跑一次全量测试，确认纯简化无回归，再进入业务改动。

## 七、风险与回滚

| 风险 | 处理 |
|---|---|
| 删除 `save()` 后更新未落库 | 批次 1 后跑全量测试；人工验证商品/店铺/用户状态更新 |
| 评价唯一索引与历史重复数据冲突 | 存量库先执行 06 查重清理再加索引；新库直接由 00 建约束 |
| 公开评价白名单误放行新接口 | 白名单收窄为「数字商品 ID」，测试覆盖匿名 `/reviews/orders` 返回 401 |
| 前端未同步口令规则导致注册失败 | 后端先合并、前端同批次适配，或后端错误文案清晰 |
| 限流误伤共享 IP 用户 | 阈值 5 次/5 分钟，按「用户名+IP」组合计数，不同账号互不影响 |
| 限流多实例失效 | 文档标注；多实例部署时改用 Redis 实现（后续批次） |
| 评价强校验影响演示流程 | 演示账号走完整下单→支付→评价；README 同步更新 |
| 统计查询影响详情页性能 | 单商品聚合查询，有 `product_id` 索引（评价表加索引） |

回滚：各批次独立提交，可按提交回退；数据库迁移只新增索引，不删改业务列。

## 八、留给实现者的判断

- `LoginThrottle` 的清理任务是否复用 `OrderTimeoutJob` 的 `@Scheduled` 机制，还是单独建一个 `@Scheduled` 方法。
- 领券中心是否隐藏「已抢光」的券：默认保留并置灰，信息更完整。
- 评价统计的平均分类型：`Double` 或 `BigDecimal`，以 JSON 展示稳定为准。
- 可评价订单接口是否需要分页：单商品维度通常很少，先不分页。
