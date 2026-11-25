# Docker 运行手册

本文档记录KR 商城的容器化开发与生产部署方式。宿主机本地开发方式（`mvnw spring-boot:run` + `npm run dev`）仍然可用，未受影响。

---

## 1. 前置条件

| 项 | 要求 |
|---|---|
| Docker Desktop | 已安装并以 WSL 2 引擎运行（本项目在 `D:\work\aiTool\path\DockerDesktop`） |
| WSL 2 | 已启用 |
| 网络 | 已配置镜像加速（见第 2 节）；否则 `docker pull` 会超时 |
| 端口 | 3306 / 6379 / 8088 / 5005 / 5173 空闲（生产额外用 8080） |

### 镜像加速

编辑 `C:\Users\<用户名>\.docker\daemon.json`（或 Docker Desktop → Settings → Docker Engine）：

```json
{
  "registry-mirrors": [
    "https://docker.m.daocloud.io",
    "https://docker.1ms.run"
  ]
}
```

Apply & Restart 后验证：

```bash
docker pull alpine:3.20
```

### 数据目录放到 D 盘

Docker Desktop → Settings → Resources → Advanced → **Disk image location**，选择
`D:\work\aiTool\path\DockerDesktop\data\DockerDesktopWSL`，Apply & Restart。
（该设置只能通过 GUI 修改；手动编辑 `settings-store.json` 不生效。）

---

## 2. 开发环境

### 启动 / 停止

```bash
cd /d/work/project/kr-mall

docker compose up -d --build     # 首次构建并启动（约 3-8 分钟，取决于网络）
docker compose ps                # 查看状态
docker compose down              # 停止容器，保留数据
```

启动后：

| 服务 | 地址 |
|---|---|
| 前端（Vite HMR） | http://localhost:25173 |
| 后端 API | http://localhost:28088 |
| JDWP 调试端口 | localhost:5005 |
| MySQL | 127.0.0.1:3306（root / root） |
| Redis | 127.0.0.1:6379 |

演示账号见 `README.md`（仅 `dev` profile）；数据库由 Hibernate 自动建表，`data.sql` 由 `application-dev.yml` 显式开启后才幂等插入。开发 compose 已设置 `SPRING_PROFILES_ACTIVE=dev`。

### 常用命令

```bash
docker compose logs --tail=200 backend     # 查看后端日志（-f 会阻塞终端）
docker compose logs --tail=200 frontend
docker compose exec -T backend bash        # 进入后端容器（-T：无 TTY 环境必须加）
docker compose exec -T backend mvn -q compile
docker compose exec -T mysql mysql -uroot -proot kr_mall -e "SELECT COUNT(*) FROM products"
docker compose restart backend             # 重启后端
```

### 后端热更新

1. 修改 `backend/mall/src/...` 下的源码（Windows 侧改动容器立即可见）；
2. 重新编译：

   ```bash
   docker compose exec -T backend mvn -q compile
   ```

3. `spring-boot-devtools` 监测到 `target/classes` 变化后自动重启（约 2–5 秒），
   日志出现 `Restarting due to ... class path` 即生效；
4. 兜底方式：`docker compose restart backend`（`spring-boot:run` 会重新编译，10–25 秒）。

> `application.yml`、`application-dev.yml`、`data.sql` 等资源文件同样通过 `mvn compile` 复制到 `target/classes` 后触发重启。

### 前端热更新

Vite dev server 自带 HMR，保存 `.vue` / `.js` 文件后浏览器自动更新。
容器内因 Windows bind mount 的 inotify 不可靠，已通过 `VITE_USE_POLLING=true` 开启轮询。

新增依赖后需要重新安装：

```bash
docker compose exec -T frontend pnpm install
```

### 运行测试

```bash
docker compose --profile tools run --rm backend-test
```

测试使用 H2 内存库，不依赖 MySQL / Redis。

### IDE 远程调试

IDEA：Run → Edit Configurations → Remote JVM Debug → Host `localhost`、Port `5005`。
VS Code：`launch.json` 中使用 `"type": "java", "request": "attach", "hostName": "localhost", "port": 5005`。
（5005 只在 127.0.0.1 上监听，不暴露到局域网。）

---

## 3. 生产部署

```bash
cd /d/work/project/kr-mall
cp .env.prod.example .env.prod     # 修改：强口令、JWT_SECRET、CORS_ALLOWED_ORIGINS
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

> **务必带 `--env-file .env.prod`**：不带时 compose 会回退读取开发用的 `.env`
> （root/root 与开发 JWT_SECRET），等于用开发口令起生产。

- 只有前端映射宿主端口（默认 8080，可用 `HTTP_PORT` 修改）；
- MySQL 首次启动自动执行 `docs/sql/00-schema.sql`（仅数据卷为空时）；
- 后端使用 `prod` profile：`ddl-auto=validate`、不加载演示数据、必须配置 Redis；
- 后端容器以非 root（UID 1001）运行。

### 数据备份与升级

```bash
# 备份
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T mysql \
  mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" kr_mall > backup-$(date +%F).sql

# 升级镜像（保留数据）
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build

# 危险：删除数据卷（会清空数据库与 Redis）
docker compose -f docker-compose.prod.yml --env-file .env.prod down -v
```

---

## 4. 排障

| 现象 | 原因 / 处理 |
|---|---|
| `docker` 命令找不到 | 当前终端未刷新 PATH：`export PATH="/d/work/aiTool/path/DockerDesktop/resources/bin:$PATH"`，或重开终端 |
| 容器里目录为空、找不到 `pom.xml` | D 盘 bind mount 未生效；确认 Docker Desktop 文件共享包含 D 盘 |
| 拉镜像超时 | 镜像加速未生效或源不可用；`docker info` 检查 Registry Mirrors，必要时换 `docker.xuanyuan.me` |
| `docker compose exec` 报 "the input device is not a TTY" | 加 `-T` |
| 命令里的 `/app` 被改写成 `X:/app` | Git Bash 的 MSYS 路径转换；命令前加 `MSYS_NO_PATHCONV=1` |
| 后端启动失败 `JWT 密钥未配置/长度不足` | `.env` 中 `JWT_SECRET` 缺失或少于 32 字节 |
| 后端连不上 MySQL | 等待 mysql 健康（首次初始化较慢）；`docker compose logs mysql` |
| 前端 502 / 接口 404 | `docker compose logs backend` 确认后端已启动；确认 `VITE_PROXY_TARGET` 指向 `http://backend:8088` |
| HMR 不生效 | 确认 `VITE_USE_POLLING=true`；必要时 `docker compose restart frontend` |
| MySQL 数据想重置 | `docker compose down -v`（**会清空数据**），再 `up -d` |
| 构建很慢 / 内存不足 | 串行构建 `backend`、`frontend`；可在 `C:\Users\<用户名>\.wslconfig` 调整 WSL 内存 |

> 高频写目录（Maven 仓库、`target`、`node_modules`）存放在 named volume 中，
> Windows 资源管理器和 IDE 里看不到，这是为了绕开 Windows 文件系统的小文件性能问题。
