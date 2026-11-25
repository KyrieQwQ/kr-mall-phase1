# KR 商城 · 前端

Vue 3 + Vite + Element Plus 前端工程。完整说明（启动、环境变量、鉴权、部署）见仓库根目录的 [README](../../README.md)。

## 常用命令

```bash
npm install     # 安装依赖
npm run dev     # 开发服务器 http://localhost:15173（/api 代理到 localhost:18088）
npm run build   # 生产构建，产物在 dist/
npm run preview # 预览构建产物
```

## 关键文件

| 文件 | 作用 |
|---|---|
| `src/api/request.js` | Axios 封装：拆包 `Result`、附加 Bearer Token、401 统一跳登录 |
| `src/router/index.js` | 路由表与前置守卫（`meta.auth/admin/merchant`） |
| `src/stores/user.js` | Pinia 用户态，与 localStorage 同步；导出 `clearAuthStorage` |
| `.env.example` | 环境变量示例（`VITE_API_BASE_URL`） |

## 接口前缀

默认 `VITE_API_BASE_URL=/api`（同源反代）。生产不要在代码里写死后端地址，
由 Nginx/网关把 `/api` 转发到后端，配置示例见 [docs/deploy.md](../../docs/deploy.md)。
