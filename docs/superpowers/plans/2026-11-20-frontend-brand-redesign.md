# 买家侧四页 UI 迁移 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 ProductDetail / Cart / Orders / Profile 从旧赛博暗色风迁移到 KR 品牌设计系统，并适配后端新增的店铺名、评价统计、可评价订单、领券状态字段。

**Architecture:** 四页加入 brand surface 白名单，沿用现有 token 与 Element Plus 变量桥接；每页按自身内容组织信息，不复制同构卡片。业务调用与路由行为保持不变，只增加评价选单与评分统计的展示。

**Tech Stack:** Vue 3、Vite 5、Pinia、Vue Router、Element Plus、@vueuse/motion。

**Spec:** `docs/superpowers/specs/2026-11-20-frontend-brand-redesign-design.md`

## Global Constraints

- 前端构建在 Docker 中执行：`docker exec kr-frontend-dev pnpm build`。
- 提交在容器内 git：仓库根挂载到 `/repo`，使用 `GIT_CONFIG_COUNT` 注入 safe.directory 与身份（同后端计划）。
- 只改 UI 与展示层；接口调用、参数、路由守卫、下单/支付/取消/领券行为不变。
- 金额/数量统一 `tabular-nums`；不使用 monospace 作为装饰。
- 所有动效尊重 `prefers-reduced-motion`；不做每卡 hover 抬升。
- 文案说人话，删除 `// CART`、`接入商品`、`授权加入购物车`、`价格指数` 等旧标签。
- 新页面根节点使用 `.container`（已由 `base.css` 提供宽度与移动端边距）。

## Review Focus

- 浅色/深色主题下，四页的文字、边框、输入框都可读，无残留 `#00f2fe` / `#0a0a0c` 等旧色。Task 6 检查。
- 购物车在 375px 下底部结算条不遮挡内容，桌面端摘要栏 sticky 不越界。Task 3 检查。
- 评价表单没有可评价订单时禁用并给出原因；有订单时提交携带 `orderId`。Task 2 覆盖。
- 订单在「待支付」筛选下支付后正常离开列表，不因高亮逻辑延迟刷新。Task 4 覆盖。
- 领券中心的 claimed / soldOut 与后端一致，刷新后保持。Task 5 覆盖。

---

### Task 1: 主题与表面机制扩展

**Files:**
- Modify: `frontend/mall/src/composables/useTheme.js`
- Modify: `frontend/mall/index.html`
- Modify: `frontend/mall/src/styles/element.css`（仅在必要时补充 brand 通用规则）

**Interfaces:**
- Produces: `isBrandPath(path)` 对 `/product/<id>`、`/cart`、`/orders`、`/profile` 返回 true

- [ ] **Step 1: 扩展 brand 路径**

`BRAND_PATHS` 改为 `Set` 加前缀判断：

```js
const BRAND_PATHS = new Set(['/', '/login'])
const BRAND_PREFIXES = ['/product/']

export function isBrandPath(path) {
  const normalized = (path || '/').replace(/\/+$/, '') || '/'
  return BRAND_PATHS.has(normalized)
    || BRAND_PREFIXES.some((prefix) => normalized.startsWith(prefix))
}
```

- [ ] **Step 2: 同步 index.html 内联脚本**

```js
var surface = (path === '/' || path === '/login' || path === '/cart'
  || path === '/orders' || path === '/profile'
  || path.indexOf('/product/') === 0) ? 'brand' : 'legacy'
```

- [ ] **Step 3: 构建验证**

Run: `docker exec kr-frontend-dev pnpm build`
Expected: `✓ built in ...`，无报错。

- [ ] **Step 4: 提交**

```bash
# commit -m "feat(frontend): 四页切到品牌 surface"
```

---

### Task 2: ProductDetail 重写

**Files:**
- Modify: `frontend/mall/src/views/ProductDetail.vue`
- Modify: `frontend/mall/src/api/user.js`

**Interfaces:**
- Produces: `listReviewableOrders(productId) -> GET /user-actions/reviews/orders`
- Consumes: 详情字段 `reviewCount`、`avgRating`；评价提交体必须含 `orderId`

- [ ] **Step 1: 补 API**

```js
export const listReviewableOrders = (productId) =>
  request.get('/user-actions/reviews/orders', { params: { productId } })
```

- [ ] **Step 2: 重写模板与样式**

结构：返回按钮 → 左图右信息（价格、卖家、库存、数量、加购）→ 评价区（均分/总数、列表、写评价选单）。加载态用骨架；商品不存在给返回入口。库存为 0 禁用加购，≤5 提示「仅剩 N 件」。
写评价：登录后加载可评价订单；无订单时禁用并提示「购买并支付后可评价」；提交携带所选 `orderId`，成功后刷新评价列表、统计与可评价订单。

- [ ] **Step 3: 构建并检查页面**

Run: `docker exec kr-frontend-dev pnpm build`
Run: `curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:5173/product/1`
Expected: 构建成功；页面 200。

- [ ] **Step 4: 提交**

```bash
# commit -m "feat(frontend): 重写商品详情页"
```

---

### Task 3: Cart 重写

**Files:**
- Modify: `frontend/mall/src/views/Cart.vue`

**Interfaces:**
- Consumes: 购物车快照 `product.shopName`；结算响应 `orders`
- Produces: 无新 API

- [ ] **Step 1: 重写布局**

桌面两栏：左侧行式明细（缩略图、名称/店铺、数量、小计、删除）+ 地址 + 优惠券；右侧 sticky 摘要（总价、优惠、应付、提交）。移动端摘要变底部固定条。
空态：一句话 + 「去逛逛」；失效商品行加 warning 底色；错误态保留重试。

- [ ] **Step 2: 构建并检查响应式**

Run: `docker exec kr-frontend-dev pnpm build`
Expected: 构建成功。用浏览器宽度 375/768/1280 检查无横向滚动（人工）。

- [ ] **Step 3: 提交**

```bash
# commit -m "feat(frontend): 重写购物车为收银台布局"
```

---

### Task 4: Orders 重写

**Files:**
- Modify: `frontend/mall/src/views/Orders.vue`

**Interfaces:**
- Consumes: `ORDER_STATUS` 常量、订单分页接口
- Produces: 无新 API

- [ ] **Step 1: 重写模板**

胶囊状态筛选（与 Home chip 同语言）；订单卡含单号/时间/状态徽标、四节点进度条（已取消替换为说明）、商品行、底部金额与操作。支付/取消行为不变；成功后仅在卡片仍在列表时高亮边框。

- [ ] **Step 2: 构建验证**

Run: `docker exec kr-frontend-dev pnpm build`
Expected: 构建成功。

- [ ] **Step 3: 提交**

```bash
# commit -m "feat(frontend): 重写订单页并加入状态进度"
```

---

### Task 5: Profile 重写

**Files:**
- Modify: `frontend/mall/src/views/Profile.vue`

**Interfaces:**
- Consumes: 领券中心 `claimed` / `soldOut`；`route.query.tab`
- Produces: 无新 API

- [ ] **Step 1: 重写布局**

左侧身份卡（首字母头像、昵称、角色、地址数、可领券数）；右侧胶囊 tabs（地址 / 领券中心）。地址为行式列表 + 新增弹窗；票券卡片显示面值、门槛、剩余量，按 `claimed` / `soldOut` 置灰。手机号展示时脱敏。`tab=coupon` 时初始进入领券中心。

- [ ] **Step 2: 构建验证**

Run: `docker exec kr-frontend-dev pnpm build`
Expected: 构建成功。

- [ ] **Step 3: 提交**

```bash
# commit -m "feat(frontend): 重写个人中心与票券"
```

---

### Task 6: 登录页口令提示与全局检查

**Files:**
- Modify: `frontend/mall/src/views/Login.vue`
- Modify: `frontend/mall/src/styles/legacy.css`（只确认不污染 brand）

**Interfaces:**
- Consumes: 后端口令规则 8 位且含字母数字

- [ ] **Step 1: 注册表单提示与校验**

注册模式下，密码输入框下方显示「至少 8 位，需包含字母和数字」；提交前用 `/^(?=.*[A-Za-z])(?=.*\d).{8,72}$/` 校验并提示。登录模式不校验强度。

- [ ] **Step 2: 全局旧色与旧文案扫描**

Run: `grep -RnE '#00f2fe|#4facfe|// (CART|ORDERS|PROFILE|PRODUCT DATA)|接入商品|授权加入购物车|价格指数|仓库库存' frontend/mall/src/views/{Cart,Orders,Profile,ProductDetail}.vue frontend/mall/src/components`
Expected: 无结果。

- [ ] **Step 3: 构建**

Run: `docker exec kr-frontend-dev pnpm build`
Expected: 成功；dist 中无演示口令（沿用上线检查）。

- [ ] **Step 4: 提交**

```bash
# commit -m "feat(frontend): 注册口令提示与全局清理"
```

---

### Task 7: 端到端走查

**Files:** 无代码改动，必要时修小问题。

- [ ] **Step 1: 启动栈检查**

Run: `docker compose ps`
Expected: backend / frontend / mysql / redis 均为 healthy/running。

- [ ] **Step 2: 冒烟**

用演示账号或临时账号走：首页 → 详情 → 加购 → 购物车（选地址/券）→ 结算 → 订单支付 → 评价 → 个人中心领券。确认浅色/深色、移动端、reduced-motion。

- [ ] **Step 3: 提交修复（如有）**

```bash
# commit -m "fix(frontend): 走查问题修正"
```
