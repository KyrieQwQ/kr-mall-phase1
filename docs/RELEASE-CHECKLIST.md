# 上线检查清单（Release Checklist）

> 适用版本：fix/mall-hardening 全量改造后（第 1–7 批）。
> 结论：**有条件上线** —— 完成「一、上线阻断项」后可发布。

---

## 一、上线阻断项（必须全部完成）

| # | 项 | 原因 | 验收方式 |
|---|---|---|---|
| 1 | 生产构建产物与页面不含演示口令 | 快捷填充只在 `vite dev` 可见；生产构建必须移除明文 | `pnpm build` 后 `grep -RInE 'admin123|merchant123|新演示口令' dist` 无结果；生产页面无快捷填充 |
| 2 | 重置或删除演示账号 | `data.sql` 的账号口令在仓库历史中公开 | `SELECT username FROM users WHERE username IN ('admin','merchant','user1')` 为空，或口令已改且仅限内部；审计复用这三个口令的账号 |
| 3 | 生产 profile 全部环境变量就位 | 缺任一必填变量会启动失败（fail-fast，属预期） | `SPRING_PROFILES_ACTIVE=prod`；启动日志 profile 为 prod、无 `Could not resolve placeholder`；未设置 `SPRING_SQL_INIT_MODE` |
| 4 | 生产库已执行建表脚本 | `ddl-auto=validate` 不会自动建表 | `docs/sql/00-schema.sql` 执行成功，应用能启动；存量库另执行 05、06 |
| 5 | Redis 已部署且 `IDEMPOTENCY_STORE=redis` | `memory` 模式多实例去重失效 | 下两单同 `X-Request-Id`，第二次返回同一订单；`redis-cli keys 'idem:checkout:*'` 有键 |
| 6 | 生产未加载演示数据 | 默认 profile 已改为不加载，但部署参数可能被覆盖 | 启动日志 profile 为 `prod`；`users` 表无 `admin/merchant`；未执行 `data.sql` |
| 7 | 旧产物/旧镜像已清理 | 旧 `dist` 与旧镜像层仍含明文口令 | 删除并重新构建 `frontend/mall/dist`；不把旧前端镜像作为回滚目标 |

## 二、部署顺序

```bash
# 1) 建库 + 建表
mysql -u root -p -e "CREATE DATABASE kr_mall DEFAULT CHARACTER SET utf8mb4;"
mysql -u root -p kr_mall < docs/sql/00-schema.sql

# 2) 从旧库迁移时，额外执行一次数据修复（仅需一次）
mysql -u root -p kr_mall < docs/sql/03-fix-seed-encoding.sql   # 修复历史乱码
mysql -u root -p kr_mall < docs/sql/04-backfill-user-status.sql # 回填 users.status
mysql -u root -p kr_mall < docs/sql/05-refactor-migration.sql   # 索引、乐观锁列、唯一约束
mysql -u root -p kr_mall < docs/sql/06-review-unique.sql        # 评价唯一索引（先查重）
mysql -u root -p kr_mall < docs/sql/07-token-version.sql        # 服务端令牌吊销列
mysql -u root -p kr_mall < docs/sql/08-refund.sql               # 退款申请表（可重复执行）
mysql -u root -p kr_mall < docs/sql/09-return-refund.sql        # 退货字段（存量库）
mysql -u root -p kr_mall < docs/sql/10-notification.sql         # 站内通知表（可重复执行）

# 3) 后端（环境变量见下）
export SPRING_PROFILES_ACTIVE=prod
java -jar target/mall-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod

# 4) 前端（生产构建不含演示口令）
pnpm install --frozen-lockfile && pnpm run build
grep -RInE --include='*.js' 'admin123|merchant123' dist && { echo 'FAIL: 产物含演示口令'; exit 1; } || echo 'OK: 产物无演示口令'
# 产物 dist/ 交给 Nginx，配置见 docs/deploy.md
```

必填环境变量：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`（≥32 字节）、`CORS_ALLOWED_ORIGINS`。
建议：`REDIS_HOST`、`IDEMPOTENCY_STORE=redis`、`ORDER_PENDING_TIMEOUT_MINUTES=30`。

## 三、上线后冒烟（5 分钟）

```bash
BASE=https://mall.example.com/api

# 1 公开浏览
curl -s "$BASE/products" | head -c 200
curl -s "$BASE/products?keyword=KR" | head -c 200          # 中文搜索应有结果

# 2 未登录必须 401
curl -s -o /dev/null -w '%{http_code}\n' "$BASE/cart"        # 期望 401

# 3 登录（用真实账号）
TOKEN=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"...","password":"..."}' | sed 's/.*"token":"\([^"]*\)".*/\1/')

# 4 加购 → 下单（PENDING）→ 取消（库存回补）
curl -s -X POST "$BASE/cart" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":1}'
curl -s -X POST "$BASE/orders/checkout" -H "Authorization: Bearer $TOKEN" \
  -H "X-Request-Id: $(uuidgen)" -H 'Content-Type: application/json' -d '{"addressId":1}'

# 5 埋点：任意响应都应带 X-Request-Id，日志可按该值检索
curl -sI "$BASE/products" | grep -i x-request-id
```

## 四、回滚预案

| 场景 | 动作 |
|---|---|
| 应用启动失败 | 查日志中 `Could not resolve placeholder` / `Schema-validation`；补齐变量或表结构 |
| 新版本逻辑异常 | 保留旧 jar，`systemctl restart` 回退；数据库无破坏性变更（仅新增 2 列 + 索引） |
| 幂等/下单异常 | 临时 `IDEMPOTENCY_STORE=memory` 仅限单机；多实例不可用此方案 |
| 数据误修 | 修复前备份在 `_backup/`（seed 表、cart_items） |

数据库回滚（仅当必须）：

```sql
ALTER TABLE orders DROP INDEX idx_orders_checkout_no;
ALTER TABLE orders DROP COLUMN user_coupon_id, DROP COLUMN checkout_no;
ALTER TABLE cart_items DROP INDEX uk_cart_user_product;
```

## 五、已知遗留（不阻断上线，需排期）

| 优先级 | 项 | 影响 | 建议排期 |
|---|---|---|---|
| 已解决 | 已发货/已完成订单不支持退款 | 现已支持退货退款：商家同意、买家填物流单号、确认收货后退款 | — |
| 已解决 | 登录限流为进程内实现 | 生产可切换 Redis 共享计数（AUTH_THROTTLE_STORE=redis） | — |
| 已解决 | 退款流程缺失 | 未发货订单可申请退款，商家/平台审核后回补库存与券 | — |
| 已解决 | 商家入驻无审核 | 新注册商家待审核，管理员通过后才能使用商家后台 | — |
| 已解决 | 超时关单单实例 | Redis 调度锁保证多实例下只有一个实例扫描 | — |
| 已解决 | 无服务端 token 吊销 | 登出后旧 token 立即失效（token_version） | — |
| 已解决 | 登录无限流/无口令强度 | 已加失败限流与 8 位字母数字规则 | — |
| 已解决 | 评价不校验购买 | 评价必须关联本人已支付订单，且同订单同商品唯一 | — |
| 已解决 | 领券中心不过滤已抢光 | 接口返回 claimed/soldOut，前端置灰 | — |
| 已解决 | 加购不校验商品上下架 | 加购时已校验 active | — |
| 已解决 | 订单列表 N+1 | 订单视图两段式批量装配 | — |

## 六、开发库清理（可选，勿在生产执行）

历次回归产生了 `qa_* / fin_* / fx_* / fy_* / fz_* / r_* / st_*` 测试账号与其订单。
确认不再需要这些数据后，可在开发库执行：

```sql
-- 仅删除测试账号及其数据；执行前请自行备份
DELETE oi FROM order_items oi JOIN orders o ON oi.order_id = o.id
  JOIN users u ON o.user_id = u.id
 WHERE u.username REGEXP '^(qa|fin|fx|fy|fz|r|st)_';
DELETE o FROM orders o JOIN users u ON o.user_id = u.id
 WHERE u.username REGEXP '^(qa|fin|fx|fy|fz|r|st)_';
DELETE c FROM cart_items c JOIN users u ON c.user_id = u.id
 WHERE u.username REGEXP '^(qa|fin|fx|fy|fz|r|st)_';
DELETE a FROM addresses a JOIN users u ON a.user_id = u.id
 WHERE u.username REGEXP '^(qa|fin|fx|fy|fz|r|st)_';
DELETE uc FROM user_coupons uc JOIN users u ON uc.user_id = u.id
 WHERE u.username REGEXP '^(qa|fin|fx|fy|fz|r|st)_';
DELETE FROM users WHERE username REGEXP '^(qa|fin|fx|fy|fz|r|st)_';
```
