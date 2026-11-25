# 后端简化与业务加固 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不改架构的前提下简化后端重复代码，并补齐领券状态、登录限流、口令强度、评价需已购、评价统计、购物车店铺名六项业务能力。

**Architecture:** 按批次推进：先做零行为变化的纯简化并用现有测试回归，再逐项增加业务能力。所有改动落在既有 Service / Repository / DTO 模式内，不新增框架、不改事务边界。

**Tech Stack:** Java 17、Spring Boot 3.5、Spring Data JPA、H2（测试）/ MySQL 8（生产）、Docker Compose。

**Spec:** `docs/superpowers/specs/2026-11-20-backend-hardening-design.md`

## Global Constraints

- 测试与提交都在 Docker 中执行。
- 全量测试：`docker compose --profile tools run --rm backend-test`。
- 单类测试：`docker compose --profile tools run --rm backend-test mvn -B test -Dtest=<Class>`。
- 容器内提交（仓库根在 `backend/mall` 的上一级，必须挂载整个仓库）：
  ```bash
  MSYS_NO_PATHCONV=1 docker run --rm --entrypoint git \
    -v "D:/work/project/coding/kr-mall:/repo" -w /repo \
    -c safe.directory='*' -c user.name=Kyrie -c user.email=kyrie@localhost \
    add -A
  # 再用同样的 docker run 执行 commit -m "<message>"
  ```
- 不新增第三方依赖。Java 17 语法。注释与用户可见文案用中文。
- 不改库存扣减、金额重算、幂等写入、订单状态机的条件 UPDATE 语义。
- 每个任务结束时全量测试必须为绿；批次独立提交。
- 迁移脚本只新增索引/约束，不删改业务列。

## Review Focus

- 匿名访问 `GET /api/user-actions/reviews/{数字 id}` 必须仍为 200；`GET /api/user-actions/reviews/orders` 必须 401。Task 4 覆盖。
- 删除托管实体上多余的 `save()` 后，商品/店铺/分类/用户状态/购物车数量更新仍必须落库。Task 1 用现有测试与一次手工验证覆盖。
- 评价唯一索引同时存在于 H2 自动建表与 MySQL `00-schema.sql`；历史 `order_id IS NULL` 的评价不能阻止建索引。Task 4 覆盖。
- 登录限流只影响同一「用户名+IP」：不同用户名互不影响，成功登录后计数清零。Task 3 覆盖。
- 领券中心在校验「已领取」「已抢光」时，返回的 `claimed` / `soldOut` 与数据库状态一致。Task 2 覆盖。

---

### Task 1: 纯简化（零行为变化）

**Files:**
- Modify: `backend/mall/src/main/java/com/kr/mall/service/ProductService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/AdminService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/MerchantService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/CartService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/OrderStatuses.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/OrderService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/OrderCancellationService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/OrderViewAssembler.java`
- Test: 现有 `backend/mall/src/test/java/com/kr/mall/*`（不新增）

**Interfaces:**
- Produces: `OrderStatuses.requireTransition(OrderStatus current, OrderStatus target, String actionLabel) throws BusinessException`
- Produces: `OrderViewAssembler.assemble(Order)` 内部复用 `assemble(List<Order>)`

- [ ] **Step 1: 删除托管实体上多余的 `save()`**

删除以下调用（实体已在事务内由持久化上下文管理）：

- `ProductService.updateForMerchant` / `updateForAdmin` 中的 `productRepository.save(product)`；
- `AdminService.updateCategory` / `updateUserStatus` / `updateShopStatus` 中的 `...Repository.save(...)`；
- `MerchantService.updateShop` 中的 `shopRepository.save(shop)`；
- `CartService.updateQuantity` 中的 `cartItemRepository.save(item)`。

- [ ] **Step 2: 收敛订单状态迁移前置校验**

在 `OrderStatuses` 新增：

```java
static void requireTransition(OrderStatus current, OrderStatus target, String actionLabel) {
    if (current == null || !current.canTransitionTo(target)) {
        throw new BusinessException(409,
                "订单当前状态为「" + labelOf(current) + "」，不能" + actionLabel);
    }
}
```

动作词：支付传 `"支付"`，发货传 `"发货"`，取消传 `"取消"`，管理员变更传 `"变更为「" + target.getLabel() + "」"`。

替换 `OrderService.pay`、`MerchantService.ship`、`AdminService.updateOrderStatus`、`OrderCancellationService.cancel` 中手写的判断；条件 UPDATE 与 `ensureTransitioned` 保持不变。

- [ ] **Step 3: 复用订单视图装配**

`OrderViewAssembler.assemble(Order order)` 改为：

```java
public OrderView assemble(Order order) {
    if (order == null) {
        return null;
    }
    return assemble(List.of(order)).get(0);
}
```

- [ ] **Step 4: 消除取消订单的空返回路径**

`OrderCancellationService.cancelForUser` 的二次查询改为：

```java
return orderRepository.findByIdAndUserId(orderId, userId)
        .orElseThrow(() -> new BusinessException(500, "订单状态更新后查询失败"));
```

- [ ] **Step 5: 清理无用 import 与过时注释**

只删确实未使用的 import；不改动任何逻辑。

- [ ] **Step 6: 跑全量测试（回归）**

Run: `docker compose --profile tools run --rm backend-test`
Expected: `Tests run: 11, Failures: 0, Errors: 0`，`BUILD SUCCESS`。

- [ ] **Step 7: 手工验证更新落库（一次性）**

用 Docker 中的 backend 容器调用一次商家店铺改名与购物车数量修改，确认数据库已更新。若接口不便调用，以全量测试通过为准，并在提交信息中注明。

- [ ] **Step 8: 提交**

```bash
# add -A
# commit -m "refactor(backend): 删除多余 save、收敛订单状态校验"
```

---

### Task 2: 领券中心返回领取/抢光状态

**Files:**
- Create: `backend/mall/src/main/java/com/kr/mall/dto/CouponCenterView.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/repository/UserCouponRepository.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/CouponService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/controller/UserActionController.java`
- Test: `backend/mall/src/test/java/com/kr/mall/CouponFlowTest.java`

**Interfaces:**
- Produces: `record CouponCenterView(Long id, String name, BigDecimal minAmount, BigDecimal discountAmount, Integer totalCount, Integer remainCount, boolean claimed, boolean soldOut)`
- Produces: `CouponService.center(Long userId)`
- Produces: `UserCouponRepository.findCouponIdsByUserId(Long userId) -> List<Long>`
- API: `GET /api/user-actions/coupons/center` 返回 `List<CouponCenterView>`

- [ ] **Step 1: 写失败测试**

`CouponFlowTest` 新建，继承 `ApiTestBase`。用例：

```java
@Test
@DisplayName("领券中心返回 claimed / soldOut，且真实反映领取与抢光")
void center_reportsClaimedAndSoldOut() { ... }
```

断言：用户 A 未领时 `claimed=false`；领取后 `claimed=true`；用户 B 再看 `soldOut=true`（模板 `remainCount=1`）。

- [ ] **Step 2: 运行测试确认失败**

Run: `docker compose --profile tools run --rm backend-test mvn -B test -Dtest=CouponFlowTest`
Expected: FAIL（字段缺失 / 类型不匹配）。

- [ ] **Step 3: 实现 DTO 与查询**

- `CouponCenterView` 按上述字段定义，`from(Coupon c, boolean claimed)` 填充；`soldOut = c.getRemainCount() == null || c.getRemainCount() <= 0`。
- `UserCouponRepository.findCouponIdsByUserId` 用 JPQL 只查 `couponId`。
- `CouponService.center(Long userId)`：一次查模板（沿用 `findAllByOrderByIdAsc`），一次查已领 ID 集合，再映射。
- Controller 传入 `AuthContext.userId(request)`。

- [ ] **Step 4: 跑测试并全量回归**

Run: 单类命令，Expected: PASS。
Run: `docker compose --profile tools run --rm backend-test`，Expected: 全部通过。

- [ ] **Step 5: 提交**

```bash
# commit -m "feat(coupon): 领券中心返回已领取与已抢光状态"
```

---

### Task 3: 登录限流与口令强度

**Files:**
- Create: `backend/mall/src/main/java/com/kr/mall/service/LoginThrottle.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/AuthService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/controller/AuthController.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/dto/RegisterRequest.java`
- Modify: `backend/mall/src/main/resources/application.yml`
- Test: `backend/mall/src/test/java/com/kr/mall/AuthFlowTest.java`

**Interfaces:**
- Produces: `LoginThrottle.ensureAllowed(String username, String clientIp)`、`recordFailure(...)`、`clear(...)`
- Produces: `AuthService.login(LoginRequest request, String clientIp)`
- Config: `app.auth.login-max-failures`（默认 5）、`app.auth.login-lock-minutes`（默认 5）

- [ ] **Step 1: 写失败测试**

在 `AuthFlowTest` 增加：

```java
@Test
@DisplayName("注册口令至少 8 位且同时包含字母和数字")
void register_rejectsWeakPassword() { ... }

@Test
@DisplayName("同一用户名连续失败 5 次后返回 429，成功登录后计数清零")
void login_isThrottled_andResetsOnSuccess() { ... }
```

弱口令样例：`"abc1234"`（7 位）、`"12345678"`（纯数字）→ 400；`"Passw0rd!"` → 200。
限流样例：同一用户名错误密码 5 次 → 400；第 6 次 → 429；换一个用户名仍可正常登录。

- [ ] **Step 2: 运行测试确认失败**

Run: `docker compose --profile tools run --rm backend-test mvn -B test -Dtest=AuthFlowTest`
Expected: FAIL。

- [ ] **Step 3: 实现口令正则**

`RegisterRequest.password`：

```java
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
         message = "密码至少 8 位，且需同时包含字母和数字")
```

- [ ] **Step 4: 实现 LoginThrottle**

`ConcurrentHashMap<String, Attempt>`；key = `username.toLowerCase() + "@" + clientIp`；`Attempt` 保存窗口起点与失败数；窗口过期惰性重置；超限抛 `BusinessException(429, "尝试过于频繁，请 5 分钟后再试")`。用 `@Scheduled(fixedDelay = 600000)` 清理过期条目。

- [ ] **Step 5: 接入登录流程**

`AuthService.login` 先 `ensureAllowed`；用户不存在或口令错误时 `recordFailure` 再抛原有 400；密码正确但账号封禁不计数；成功时 `clear`。`AuthController` 传 `request.getRemoteAddr()`。

- [ ] **Step 6: 配置**

`application.yml` 增加：

```yaml
app:
  auth:
    login-max-failures: ${LOGIN_MAX_FAILURES:5}
    login-lock-minutes: ${LOGIN_LOCK_MINUTES:5}
```

- [ ] **Step 7: 跑测试与全量回归**

Expected: 单类 PASS；全量 PASS。注意测试使用不同用户名，避免共享限流状态。

- [ ] **Step 8: 提交**

```bash
# commit -m "feat(auth): 登录失败限流与注册口令强度"
```

---

### Task 4: 评价需已购 + 可评价订单接口 + 白名单收窄

**Files:**
- Modify: `backend/mall/src/main/java/com/kr/mall/dto/ReviewRequest.java`
- Create: `backend/mall/src/main/java/com/kr/mall/dto/ReviewableOrderView.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/entity/Review.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/repository/ReviewRepository.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/repository/OrderRepository.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/ReviewService.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/controller/UserActionController.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/config/JwtInterceptor.java`
- Modify: `docs/sql/00-schema.sql`
- Create: `docs/sql/06-review-unique.sql`
- Test: `backend/mall/src/test/java/com/kr/mall/ReviewFlowTest.java`

**Interfaces:**
- Produces: `ReviewableOrderView(Long orderId, LocalDateTime createdAt, String productName)`
- Produces: `ReviewRepository.existsByUserIdAndOrderIdAndProductId(Long, Long, Long) -> boolean`
- Produces: `OrderRepository.findReviewableOrders(Long userId, Long productId, Collection<OrderStatus> statuses) -> List<ReviewableOrderRow>`
- API: `GET /api/user-actions/reviews/orders?productId={id}`（需登录）
- API: `POST /api/user-actions/reviews` 的 `orderId` 必填

- [ ] **Step 1: 写失败测试**

`ReviewFlowTest` 新建，复用下单/支付流程。用例：

1. 不传 `orderId` → 400；
2. 传他人订单 → 403；
3. 订单仍为 PENDING → 400；
4. 订单不含该商品 → 400；
5. 已支付订单评价 → 200；再次评价 → 400；
6. `GET /reviews/orders?productId=` 返回该订单；匿名访问 → 401；
7. 匿名访问 `GET /reviews/{数字 id}` → 200。

- [ ] **Step 2: 运行测试确认失败**

Run: `docker compose --profile tools run --rm backend-test mvn -B test -Dtest=ReviewFlowTest`
Expected: FAIL。

- [ ] **Step 3: 收窄公开评价白名单**

`JwtInterceptor`：

```java
private static final Pattern PUBLIC_REVIEW_PATH =
        Pattern.compile("^/api/user-actions/reviews/\\d+$");

private boolean isPublicReviewList(HttpServletRequest request) {
    return "GET".equalsIgnoreCase(request.getMethod())
            && PUBLIC_REVIEW_PATH.matcher(request.getServletPath()).matches();
}
```

- [ ] **Step 4: 评价校验与唯一约束**

- `ReviewRequest.orderId` 加 `@NotNull(message = "请选择要评价的订单")`。
- `Review` 实体 `@Table` 增加 `uniqueConstraints = @UniqueConstraint(name = "uk_reviews_user_order_product", columnNames = {"user_id", "order_id", "product_id"})`。
- `ReviewService.add` 校验：订单归属、包含商品、状态在 `PAID/SHIPPED/COMPLETED`、未重复评价（`existsByUserIdAndOrderIdAndProductId`）。条件不满足分别抛 403 / 400 / 400 / 400。

- [ ] **Step 5: 可评价订单投影查询**

`OrderRepository` 增加接口投影与 JPQL（见 spec 4.3），`ReviewService.reviewableOrders(userId, productId)` 直接映射成 `ReviewableOrderView`。
`UserActionController` 增加 `GET /reviews/orders`，从 `AuthContext` 取用户。

- [ ] **Step 6: 更新建表脚本**

- `docs/sql/00-schema.sql` 的 `reviews` 表加入 `UNIQUE KEY uk_reviews_user_order_product (user_id, order_id, product_id)`。
- 新增 `docs/sql/06-review-unique.sql`：先删除重复数据（保留 id 最小），再加唯一索引；注释说明执行前备份。

- [ ] **Step 7: 跑测试与全量回归**

Expected: 单类 PASS；全量 PASS（注意 H2 自动建表会带上唯一约束）。

- [ ] **Step 8: 提交**

```bash
# commit -m "feat(review): 评价需已购订单并新增可评价订单接口"
```

---

### Task 5: 商品评价统计

**Files:**
- Modify: `backend/mall/src/main/java/com/kr/mall/repository/ReviewRepository.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/dto/ProductView.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/ProductService.java`
- Test: `backend/mall/src/test/java/com/kr/mall/ReviewFlowTest.java`

**Interfaces:**
- Produces: `ReviewRepository.statsByProductId(Long productId) -> Object[]`（`[count, avg]`）
- Produces: `ProductView` 新增可空字段 `Long reviewCount`、`Double avgRating`

- [ ] **Step 1: 写失败测试**

在 `ReviewFlowTest` 增加：无评价时详情 `reviewCount=0`、`avgRating=null`；一条 5 星评价后 `reviewCount=1`、`avgRating=5.0`；再加一条 3 星后 `avgRating=4.0`。

- [ ] **Step 2: 运行测试确认失败**

Expected: FAIL（字段缺失）。

- [ ] **Step 3: 实现统计**

- `statsByProductId` 用 `select count(r), avg(r.rating) from Review r where r.productId = :productId`。
- `ProductView.from` 增加重载，保留旧签名（列表调用传 `null, null`）。
- `ProductService.detail` 查统计，`avg` 转 `Double` 并四舍五入到 1 位小数。

- [ ] **Step 4: 跑测试与全量回归**

Expected: 全部 PASS。

- [ ] **Step 5: 提交**

```bash
# commit -m "feat(product): 详情返回评价均分与数量"
```

---

### Task 6: 购物车快照补充店铺名

**Files:**
- Modify: `backend/mall/src/main/java/com/kr/mall/dto/ProductSnapshot.java`
- Modify: `backend/mall/src/main/java/com/kr/mall/service/CartService.java`
- Test: `backend/mall/src/test/java/com/kr/mall/CartFlowTest.java`

**Interfaces:**
- Produces: `ProductSnapshot` 新增字段 `String shopName`（平台商品为 `"平台自营"`，已删除商品为 `null`）

- [ ] **Step 1: 写失败测试**

`CartFlowTest`：加入平台商品（`shopId=null`）→ 快照 `shopName="平台自营"`；加入商家商品（`shopId=1`）→ `shopName="xx 店铺"`。

- [ ] **Step 2: 运行测试确认失败**

Expected: FAIL。

- [ ] **Step 3: 实现批量补店铺名**

`CartService` 注入 `ShopRepository`；`list` 在商品批量查询后，按非空 `shopId` 去重批量查店铺，构造 `Map<Long, String>`。两处 `new ProductSnapshot(...)` 都要传 `shopName`；已删除商品的 `shopName` 为 `null`。

- [ ] **Step 4: 跑测试与全量回归**

Expected: 全部 PASS。

- [ ] **Step 5: 提交**

```bash
# commit -m "feat(cart): 快照返回店铺名"
```

---

### Task 7: 越权与地址测试补强

**Files:**
- Test: `backend/mall/src/test/java/com/kr/mall/MerchantSecurityTest.java`
- Test: `backend/mall/src/test/java/com/kr/mall/AddressFlowTest.java`

**Interfaces:**
- 无新增生产接口；只验证既有行为。

- [ ] **Step 1: 写商家越权测试**

用例：商家 A 修改/删除商家 B 的商品 → 403；商家删除公共分类 → 403；管理员把订单状态改为 `CANCELLED` → 400。

- [ ] **Step 2: 写地址测试**

用例：首个地址自动默认；新增默认地址会清掉旧默认；第 21 个地址 → 400。

- [ ] **Step 3: 运行两个测试类**

Run: `... mvn -B test -Dtest=MerchantSecurityTest,AddressFlowTest`
Expected: PASS。

- [ ] **Step 4: 提交**

```bash
# commit -m "test: 补充越权与地址边界回归"
```

---

### Task 8: 文档同步

**Files:**
- Modify: `README.md`
- Modify: `docs/RELEASE-CHECKLIST.md`

**Interfaces:**
- 无代码接口变化。

- [ ] **Step 1: 更新 README**

- 公开接口表：`GET /api/user-actions/reviews/{productId}` 公开；`GET /api/user-actions/reviews/orders` 需登录。
- 环境变量表：`LOGIN_MAX_FAILURES`、`LOGIN_LOCK_MINUTES`。
- 已知限制：删除「评价不校验购买记录」；补充「登录限流为单实例内存实现」「评价需已购」「领券中心返回已领取/抢光」。
- 生产部署：存量库执行 `docs/sql/06-review-unique.sql`；新库由 `00-schema.sql` 自带约束。

- [ ] **Step 2: 更新上线检查清单**

把已解决项从「已知遗留」移到完成项，新增评价唯一索引迁移步骤。

- [ ] **Step 3: 提交**

```bash
# commit -m "docs: 同步后端加固后的接口与限制说明"
```
