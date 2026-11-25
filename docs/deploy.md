# 生产部署说明（第 4 批补充）

## 0. 容器化部署（推荐）

仓库根目录已提供生产 compose 与镜像定义，宿主机无需安装 Java / MySQL / Redis：

```bash
cp .env.prod.example .env.prod     # 填写强口令、JWT_SECRET、CORS_ALLOWED_ORIGINS
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

- 后端镜像多阶段构建，运行阶段为非 root（UID 1001）；
- 前端镜像为 Nginx，已内置下文的反代与 SPA 路由配置（`frontend/mall/nginx.conf`）；
- MySQL 首次启动（数据卷为空时）自动执行 `docs/sql/00-schema.sql` 建表；
- 仅前端映射宿主端口（默认 8080，可用 `HTTP_PORT` 修改），后端/数据库只在容器网络内可达；
- 数据备份、升级与排障见 [docker.md](docker.md)。

下文的手工部署方式仍适用于不使用容器的环境。

---

## 1. 拓扑

开发环境靠 Vite 的 `server.proxy` 把 `/api` 转发到 `localhost:8088`，**该代理只在 dev server 生效**，构建产物里没有它。
生产环境必须由反向代理（Nginx / 网关）承担同样的职责，否则前端所有请求 404。

```
浏览器 ──▶ Nginx :80 ──┬─ /            → 前端静态文件 dist/
                       └─ /api/        → 后端 Spring Boot :8088
```

## 2. Nginx 参考配置

```nginx
server {
    listen 80;
    server_name mall.example.com;

    # 前端静态资源（vite build 产物）
    root /var/www/kr-mall/dist;
    index index.html;

    # history 路由：刷新 /orders 这类路径不能 404
    location / {
        try_files $uri $uri/ /index.html;
    }

    # 接口反向代理
    location /api/ {
        proxy_pass         http://127.0.0.1:8088/api/;
        proxy_set_header   Host              $host;
        proxy_set_header   X-Real-IP         $remote_addr;
        proxy_set_header   X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header   X-Forwarded-Proto $scheme;
        proxy_read_timeout 30s;
    }
}
```

> 前端默认 `baseURL = /api`（同源），因此**不需要**在代码里写死后端地址。
> 若前后端不同域，构建时设置 `VITE_API_BASE_URL=https://api.example.com/api`，
> 并同时在后端 `CORS_ALLOWED_ORIGINS` 中加入前端域名。

## 3. 首次部署：先建表

生产 profile 使用 `ddl-auto=validate`，不会自动建表：

```bash
mysql -u <user> -p kr_mall < docs/sql/00-schema.sql
```

生产**禁止**设置 `SPRING_SQL_INIT_MODE=always`：默认与 `prod` profile 都是 `never`，`data.sql`（演示账号/商品）不会执行。如需初始化数据，使用 `docs/sql/` 下的迁移脚本。

之后的表结构变更一律以增量 SQL 追加到 `docs/sql/`，不要依赖 Hibernate 自动改表。

## 4. 环境变量清单（后端）

完整清单与生产启动命令见根目录 [README「生产部署」](../README.md#生产部署)。

| 变量 | 必填 | 说明 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | **是** | 生产必须为 `prod` |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | **是** | 数据库连接（prod profile 无默认值，缺失即启动失败） |
| `JWT_SECRET` | **是** | HS256 密钥，≥32 字节；缺失或过短会启动失败 |
| `JWT_EXPIRATION` | 否 | Token 有效期（毫秒），默认 7200000（2 小时） |
| `CORS_ALLOWED_ORIGINS` | **是** | 允许的前端来源，逗号分隔；prod profile 无默认值 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` / `REDIS_DATABASE` | 建议 | 下单幂等使用 |
| `IDEMPOTENCY_STORE` | 否 | `redis`（生产 profile 默认，必须）/ `memory`（仅单机开发） |
| `IDEMPOTENCY_TTL_SECONDS` | 否 | 幂等键 TTL，默认 1800 |
| `ORDER_PENDING_TIMEOUT_MINUTES` | 否 | 未支付订单保留时长，默认 30 分钟 |
| `ORDER_TIMEOUT_SCAN_INTERVAL_MS` | 否 | 超时扫描间隔，默认 60000 |
| `SERVER_PORT` | 否 | 监听端口，默认 8088 |

## 4. 前端

| 变量 | 说明 |
|---|---|
| `VITE_API_BASE_URL` | 接口前缀，默认 `/api`（同源反代）。见 `frontend/mall/.env.example` |

## 5. 上线前检查

1. `JWT_SECRET` 已设置为强随机值（不要用仓库里的历史值）；
2. 已部署 Redis，且 `IDEMPOTENCY_STORE=redis`（`memory` 只适合单机调试）；
3. `CORS_ALLOWED_ORIGINS` 是真实域名，不含 `*`；
4. 反代已配置，`/api/**` 可达，刷新深链接不 404；
5. 未支付订单超时关单任务已生效（日志出现「超时关单完成」）；
6. 生产关闭 `spring.jpa.show-sql` 与 `ddl-auto=update`（对照 README「生产配置差异」）；
7. 启动日志 profile 为 `prod`，且未执行 `data.sql`；生产库 `users` 表无 `admin` / `merchant` / `user1`；
8. 前端生产构建产物已用 `grep` 确认无演示口令，旧 `dist` 与旧镜像已清理。
