# =============================================================================
# qinuan-config-server 多阶段镜像（技术方案 13.1.2）
# 构建阶段：Maven 编译打包；运行阶段：仅含 JRE 与产物，不含源码与构建缓存。
#
# 构建上下文为仓库根目录（见 docker-compose.dev.yml 的 context: ..）
# =============================================================================

# ---- 构建阶段 ----
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
# 先拷贝全量 POM 与公共配置，利用 Docker 层缓存预拉依赖
COPY .mvn/ .mvn/
COPY pom.xml ./
COPY qinuan-common/pom.xml qinuan-common/
COPY qinuan-config-server/pom.xml qinuan-config-server/
# 仅构建 config-server 及其依赖模块（common）
RUN mvn -s .mvn/settings.xml -B -pl qinuan-config-server -am dependency:go-offline
# 再拷贝源码打包
COPY qinuan-common/src qinuan-common/src
COPY qinuan-config-server/src qinuan-config-server/src
RUN mvn -s .mvn/settings.xml -B -pl qinuan-config-server -am clean package -DskipTests

# ---- 运行阶段 ----
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
# 容器内时区统一（技术方案 13.1.3）
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone
COPY --from=builder /build/qinuan-config-server/target/qinuan-config-server.jar app.jar
# 日志输出标准输出/错误，由 Docker 采集（13.1.3）
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
EXPOSE 8888
