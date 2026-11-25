# Docker 使用与排障

## 开发栈

`docker-compose.yml` 起 4 个常驻服务，外加 1 个按需运行的测试容器。

| 服务 | 容器 | 宿主端口 | 说明 |
|---|---|---|---|
| mysql | `kr-mysql-dev` | 13306 | 首次启动由 Flyway 建表 |
| redis | `kr-redis-dev` | 16379 | 幂等存储、调度锁、登录限流 |
| backend | `kr-backend-dev` | 18088、15005 | `mvn spring-boot:run`，源码 bind mount + devtools |
| frontend | `kr-frontend-dev` | 15173 | Vite dev server，`/api` 代理到 backend |
| backend-test | 一次性 | — | `profiles: ["tools"]`，独立的 target 卷 |

宿主端口统一在默认端口前加 `1`（一期项目），容器内仍是标准端口。
所有端口都只绑 `127.0.0.1`；容器之间用服务名互访（`mysql:3306`、`backend:8088`），不受宿主映射影响。

## 为什么依赖放在命名卷里

Windows 宿主对 node_modules 这类小文件密集型目录的 bind mount 性能很差，
所以 `node_modules`、pnpm store、Maven 仓库、`target/` 都用命名卷，
只有源码走 bind mount。改代码宿主上改，容器立刻可见。

## 常见操作

```bash
docker compose up -d --build                 # 起栈
docker compose restart backend               # 改了 yml / pom 后重启
docker compose exec -T backend mvn -q compile   # 只编译，devtools 会重启应用
docker compose --profile tools run --rm backend-test        # 跑测试
docker exec kr-frontend-dev pnpm install     # 前端依赖变化后
docker exec -it kr-mysql-dev mysql -uroot -proot kr_mall    # 进库
docker compose down                          # 停止，保留数据
docker compose down -v                       # 停止并删除数据卷（会丢库！）
```

## 排障表

| 现象 | 原因与处理 |
|---|---|
| `Bind for 127.0.0.1:xxxxx failed: port is already allocated` | 宿主端口被占用。`docker ps` 找到占用者，或改 `docker-compose.yml` 的端口映射 |
| 后端启动报 `Migrations have failed validation` | 迁移脚本被改过但数据库已执行过。开发环境可以删卷重建：`docker compose down -v` |
| 后端报 `Schema-validation: missing column ...` | 实体改了但没写迁移。补 `db/migration/V{n}__xxx.sql`，不要开 `ddl-auto=update` |
| 前端 node_modules 报错 | `docker exec kr-frontend-dev pnpm install --force` |
| 中文乱码 | 容器已设 `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`；宿主脚本输出乱码时设 `PYTHONIOENCODING=utf-8` |
| Maven 下载很慢 | 首次启动要下全量依赖；`backend/mall/.mvn/settings.xml` 已配阿里云镜像 |

## 首次启动要多久

冷启动（空的 Maven 卷 + 空的前端 node_modules）约 3-6 分钟，主要耗在依赖下载。
镜像与依赖缓存之后，`up -d` 通常 20 秒内可用。
