# =====================================================================
# 生产镜像：多阶段构建
#   构建阶段：Maven + JDK 17 打包
#   运行阶段：JRE 17（Alpine），非 root 用户，仅含 jar
# =====================================================================

# ---------- 构建阶段 ----------
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /build

# 阿里云 Maven 镜像（国内网络环境）
COPY .mvn/settings.xml /root/.m2/settings.xml

# 先复制 pom 预下载依赖，源码变更时可复用该层缓存
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- 运行阶段 ----------
FROM eclipse-temurin:17-jre-alpine

# tzdata：Alpine 默认没有时区数据，否则 -Duser.timezone=Asia/Shanghai 无效
RUN apk add --no-cache tzdata \
 && addgroup -S -g 1001 app \
 && adduser -S -u 1001 -G app app

ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8

WORKDIR /app
COPY --from=build --chown=app:app /build/target/*.jar /app/app.jar

# 非 root 运行，降低容器逃逸后的影响面
USER app

EXPOSE 8088

# MaxRAMPercentage 跟随容器内存限制，避免 JVM 按宿主机内存分配堆
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-Duser.timezone=Asia/Shanghai", "-jar", "/app/app.jar"]
