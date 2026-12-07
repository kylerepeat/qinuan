# =============================================================================
# gateway-service 多阶段镜像（技术方案 13.1.2），结构与其它服务保持一致。
# 网关只含接入治理组件，不含 MySQL 驱动与任何业务依赖。
# 构建上下文为仓库根目录（见 docker-compose.dev.yml 的 context: ..）
# =============================================================================

# ---- 构建阶段 ----
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY .mvn/ .mvn/
COPY pom.xml ./
COPY qinuan-common/pom.xml qinuan-common/
COPY gateway-service/pom.xml gateway-service/
# 仅构建 gateway 及其依赖模块（common），预拉依赖利用 Docker 层缓存
RUN mvn -s .mvn/settings.xml -B -pl gateway-service -am dependency:go-offline
COPY qinuan-common/src qinuan-common/src
COPY gateway-service/src gateway-service/src
RUN mvn -s .mvn/settings.xml -B -pl gateway-service -am clean package -DskipTests

# ---- 运行阶段 ----
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone
COPY --from=builder /build/gateway-service/target/gateway-service.jar app.jar
# 日志输出标准输出/错误，由 Docker 采集（13.1.3）
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
EXPOSE 9000
