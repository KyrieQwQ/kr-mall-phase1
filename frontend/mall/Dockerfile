# =====================================================================
# 生产镜像：多阶段构建
#   构建阶段：Node 22 + pnpm 构建静态资源
#   运行阶段：Nginx 托管 dist，并反代 /api 到后端
# =====================================================================

# ---------- 构建阶段 ----------
FROM node:22-alpine AS build

WORKDIR /app

# 国内 npm 源
COPY package.json pnpm-lock.yaml .npmrc ./
RUN npm install -g pnpm@9.15.4 --registry=https://registry.npmmirror.com \
 && pnpm install --frozen-lockfile

COPY . .
RUN pnpm build

# ---------- 运行阶段 ----------
FROM nginx:1.27-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
