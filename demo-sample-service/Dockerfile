# =============================================================================
# demo-sample-service 多阶段镜像（技术方案 13.1.2），结构与 config-server 一致，
# 后续新增业务服务时复制本文件并替换服务名即可。
# =============================================================================

# ---- 构建阶段 ----
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY .mvn/ .mvn/
COPY pom.xml ./
COPY qinuan-common/pom.xml qinuan-common/
COPY demo-sample-service/pom.xml demo-sample-service/
RUN mvn -s .mvn/settings.xml -B -pl demo-sample-service -am dependency:go-offline
COPY qinuan-common/src qinuan-common/src
COPY demo-sample-service/src demo-sample-service/src
RUN mvn -s .mvn/settings.xml -B -pl demo-sample-service -am clean package -DskipTests

# ---- 运行阶段 ----
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone
COPY --from=builder /build/demo-sample-service/target/demo-sample-service.jar app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
EXPOSE 8081
