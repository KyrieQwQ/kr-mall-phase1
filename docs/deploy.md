# 生产部署

## 拓扑

```
浏览器 ──> Nginx（frontend 容器，宿主 HTTP_PORT，默认 8080）
              ├─ /           静态文件（SPA，history 回退到 index.html）
              └─ /api/       反代 backend:8088
backend ──> mysql:3306 / redis:6379（仅容器网络内可达）
```

只有 `frontend` 映射宿主端口，其余服务不对外暴露。

## 部署步骤

```bash
cp .env.prod.example .env.prod     # 填强口令与 JWT_SECRET（>=32 字节，且与开发不同）
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

首次启动时：

1. MySQL 空数据卷初始化，创建 `kr_mall` 库；
2. 后端启动，**Flyway 依次执行 `db/migration` 下的迁移**建表；
3. `ddl-auto=validate` 校验实体与表结构一致，不一致直接启动失败（这是有意的 fail-fast）。

生产不加载 `data.sql`，演示账号与演示商品不会出现在生产库。

## 首次部署：创建管理员

生产库不加载演示数据，因此没有可用于登录后台的账号。在 `.env.prod` 里给出：

```
BOOTSTRAP_ADMIN_USERNAME=admin
BOOTSTRAP_ADMIN_PASSWORD=<8 位以上强口令>
```

后端启动时会检查：账号不存在则创建 ADMIN，已存在则跳过（可安全重复启动）。
日志里会打印 `已创建初始管理员 ...`。

**创建成功后请立刻从部署配置中删除这两个变量并重启**，然后登录后台改掉口令，或直接改库。

## 必须配置的环境变量

| 变量 | 说明 |
|---|---|
| `MYSQL_ROOT_PASSWORD` / `DB_PASSWORD` | 数据库口令 |
| `JWT_SECRET` | ≥32 字节随机串，**不能沿用开发值** |
| `REDIS_PASSWORD` | Redis 口令，生产强制 |
| `CORS_ALLOWED_ORIGINS` | 真实域名白名单，禁止 `*` |

`docker-compose.prod.yml` 里这些变量都是 `${VAR:?}`，缺失直接启动失败，不会带着空值运行。

## 升级

```bash
git pull
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

新版本若带迁移脚本，后端启动时自动执行；迁移失败则容器不会进入健康状态，旧容器仍可回滚运行。
升级前建议先 `docker exec kr-mysql-prod mysqldump ...` 备份。

## 健康检查

- backend：`GET /api/categories` 返回 200
- frontend：`GET /` 返回 200

```bash
curl -fsS http://127.0.0.1:${HTTP_PORT:-8080}/api/categories > /dev/null && echo ok
```

## 上线前检查

- [ ] `JWT_SECRET` 与开发环境不同
- [ ] `CORS_ALLOWED_ORIGINS` 只有真实域名
- [ ] 生产库里不存在 `admin` / `merchant` 演示账号
- [ ] 演示商品图已替换为自有图片（当前为 Pexels 授权素材，见 `docs/image-sources.md`）
- [ ] 备份策略与日志落盘已就位
