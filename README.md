# 七暖 APP 后端工程（qinuan）

七暖会员健康管理平台后端。本仓库当前交付**工程底座、核心公共包与统一接入网关**：统一父 POM、
本地基础设施 Docker Compose、配置中心样例、`qinuan-common` 公共包、`gateway-service` 接入网关，
以及一个可直接照抄的脚手架服务 `demo-sample-service`。后续业务服务基于本模板开发。

技术基线来自《[七暖 APP 技术方案文档](docs/七暖APP技术方案文档.pdf)》，本工程严格对齐其第 4 章技术栈与第 8 章接口规范。

---

## 1. 技术栈版本基线（父 POM 统一锁定，子模块禁止写版本号）

| 分类 | 选型 | 版本 |
| --- | --- | --- |
| JDK | Java | 17 |
| 应用框架 | Spring Boot | 3.2.12 |
| 微服务治理 | Spring Cloud | 2023.0.5 |
| 服务注册发现 | Spring Cloud Consul（Consul 1.20） | 4.1.3（BOM 锁定） |
| 配置中心 | Spring Cloud Config | 4.1.5（BOM 锁定） |
| 持久化 | MyBatis + MySQL | mybatis-spring-boot 3.0.4 / MySQL 8.0 |
| 缓存 | Redis | 7.x |
| 监控 | Micrometer + Prometheus + Grafana | 随 Boot 管理 |
| 构建 | Maven 多模块 | 3.6+ |

约束（技术方案 4.8）：**不引入 Spring Cloud Alibaba / Nacos / Eureka**；Consul 只做服务发现，
配置统一走 Spring Cloud Config，不使用 Consul KV。

---

## 2. 模块结构

```
qinuan
├── pom.xml                       # 父 POM：统一锁定全部版本与插件
├── .mvn/settings.xml             # 项目级 Maven 镜像配置（阿里云，不污染全局 settings）
├── qinuan-common/                # 核心公共包（统一响应/异常/分页/requestId/Web 基线）
├── qinuan-config-server/         # Spring Cloud Config 配置中心（注册到 Consul）
├── gateway-service/              # 统一接入网关（Spring Cloud Gateway，WebFlux 响应式）
├── demo-sample-service/          # 脚手架模板服务，后续业务服务照此创建
├── config-repo/                  # 配置仓库样例（公共配置 + 服务私有 + 环境隔离）
└── docker/                       # 本地基础设施与应用编排
    ├── docker-compose.base.yml   # Consul / MySQL / Redis
    ├── docker-compose.dev.yml    # config-server / gateway / demo-service / 可选监控栈
    ├── mysql/init/               # 数据库初始化（一服务一库）
    └── prometheus/               # 指标采集配置
```

### gateway-service 网关能力（技术方案 6.2.1 / 6.5 / 8.5 / 11.3）

- **只做接入治理**：路由转发、鉴权、限流、风控、CORS、链路透传；不写业务、不连 MySQL、不做资源权限判断。
- **WebFlux 隔离**：引入 `qinuan-common` 时排除 `spring-boot-starter-web`，全栈为 Netty + WebFlux；
  common 的 Servlet 自动装配因条件守卫自动休眠，仅复用 `R`/`ErrorCode`/`BizException` 等纯 POJO。
- **四类入口**（URI 前缀隔离，路由从 Config Server 下发支持热更新）：
  `/api/app/v1`（App/APP 域）、`/api/admin/v1`（运营后台/ADMIN 域）、
  `/api/dealer/v1`（分销商/DEALER 域）、`/api/open/v1`（公开与三方回调，白名单 + 防重放）。
- **鉴权**：JWT（HS256/RS256，nimbus 本地验签）+ Redis 会话存在性 + jti 黑名单 + 令牌版本；
  三套身份域跨域访问直接 403（GW-405）；白名单放行登录/验证码/健康检查/开放回调。
- **治理**：Redis Lua 令牌桶限流（IP/USER/GLOBAL 三维度，路由级参数覆盖）、
  静态 + Redis 动态 IP 黑白名单、`X-Timestamp`/`X-Nonce` 时间戳窗口与防重放、
  `/internal/**` 外部访问统一 403。
- Redis 故障支持 fail-open（dev 默认）/ fail-closed（prod 建议）策略，安全决策点集中可配。

### qinuan-common 提供的能力（业务服务引入即自动生效）

- `R<T>`：统一响应结构 `code/message/requestId/data/timestamp`（对齐 8.1.5）。
- `PageRequest` / `PageResult`：统一分页 `pageNo/pageSize/total/records`。
- `ErrorCode` / `CommonErrorCode` / `BizException`：错误码抽象、SYS 通用码、业务异常。
- `GlobalExceptionHandler`：业务异常、参数校验、404、未捕获异常统一映射（对齐 8.6.6）。
- `RequestIdFilter` + MDC：`X-Request-Id` 生成/透传，日志与响应体全链路一致（对齐 8.5.6）。
- `JacksonConfig`：ISO-8601 时间、Asia/Shanghai 时区、忽略未知字段。
- `BaseEntity`：通用审计字段（对齐 7.4.2）。
- 通过 `AutoConfiguration.imports` 自动装配，业务方零配置接入。

### demo-sample-service 的 DDD 分层

```
com.qinuan.demo
├── interfaces      # 接入层：Controller（/api/app/v1、/internal）
├── application     # 应用层：命令/查询/DTO、应用服务（事务边界）
├── domain          # 领域层：模型、领域服务、仓储端口、领域错误码
└── infrastructure  # 基础设施层：仓储实现、配置属性、（后续）MyBatis Mapper
```

---

## 3. 本地快速开始

### 3.1 前置条件

- JDK 17、Maven 3.6+
- Docker Desktop（用于启动 Consul/MySQL/Redis；纯离线调试见 3.4）

### 3.2 一键启动完整本地环境（推荐）

```bash
# 1) 启动基础设施
cd docker
docker compose -f docker-compose.base.yml up -d

# 2) 启动配置中心与示例服务（首次会构建镜像）
docker compose -f docker-compose.base.yml -f docker-compose.dev.yml up -d --build

# 可选：附带 Prometheus + Grafana
docker compose -f docker-compose.base.yml -f docker-compose.dev.yml --profile monitoring up -d --build
```

启动后：

| 组件 | 地址 |
| --- | --- |
| Consul UI | http://localhost:8500 |
| Config Server | http://localhost:8888 |
| **gateway-service（统一入口）** | **http://localhost:9000** |
| 示例服务（联调下游） | http://localhost:8081 |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 （admin / qinuan_grafana） |

### 3.3 不用 Docker，直接在 IDE / 命令行跑

> 部分网络无法直连 Maven Central，请使用项目级 settings：所有 `mvn` 命令加 `-s .mvn/settings.xml`。

完整链路（需先自行准备 Consul/MySQL/Redis）用 `dev` profile；**纯本机离线调试用 `local` profile**，
会关闭服务发现与配置中心，无需任何外部中间件：

```bash
mvn -s .mvn/settings.xml clean package
java -jar demo-sample-service/target/demo-sample-service.jar --spring.profiles.active=local
```

### 3.4 跑测试

```bash
mvn -s .mvn/settings.xml clean verify
```

测试为 Web 切片测试（`@WebMvcTest`），不依赖数据库/Consul，离线可跑。

---

## 4. 脚手架接口演示（五类响应范式）

服务启动后（以 local 模式为例，端口 8081）：

| 场景 | 请求 | 期望结果 |
| --- | --- | --- |
| 正常返回 | `GET /api/app/v1/demo/items/1001` | 200 + `code=SUCCESS` |
| 分页 | `GET /api/app/v1/demo/items?pageNo=1&pageSize=10` | data 内含 `pageNo/pageSize/total/records` |
| 业务报错 | `GET /api/app/v1/demo/items/9999` | 404 + `DEMO-001` |
| 业务冲突 | 重复 `POST /api/app/v1/demo/items` 同名 | 409 + `DEMO-002` |
| 参数校验 | `POST` 体 `{"name":""}` | 400 + `SYS-400` + 字段提示 |
| 未捕获异常 | `GET /api/app/v1/demo/errors/unexpected` | 500 + `SYS-500`，响应不含堆栈 |
| 健康检查 | `GET /actuator/health` | `UP`，含 liveness/readiness 分组 |
| 配置下发 | `GET /api/app/v1/demo/config` | 返回 Config Server 下发的 `qinuan.demo.*` |
| 内部接口 | `GET /internal/demo/items/1001` | 结构与外部接口一致 |

创建示例：

```bash
curl -X POST http://localhost:8081/api/app/v1/demo/items \
  -H "Content-Type: application/json" \
  -d '{"name":"血压计","category":"device","remark":"演示"}'
```

---

## 4.5 网关联调（gateway-service，端口 9000）

完整环境（Consul + Config Server + Redis + demo）启动后，所有外部请求经网关进入：

| 场景 | 请求 | 期望结果 |
| --- | --- | --- |
| 健康检查（白名单） | `GET http://localhost:9000/actuator/health` | 200 `UP` |
| 无令牌访问受保护接口 | `GET http://localhost:9000/api/app/v1/demo/items` | 401 `GW-401` |
| 伪造/过期令牌 | 带非法 `Authorization: Bearer ...` | 401 `GW-402` |
| 跨身份域访问 | ADMIN 令牌访问 `/api/app/v1/**` | 403 `GW-405` |
| 内部接口外部访问 | `GET http://localhost:9000/internal/demo/items/1` | 403 `GW-406` |
| 触发限流 | 高频请求带 `rate-limit-key` 的路由 | 429 `GW-429` |
| 下游不可达 | 下游实例未注册/宕机 | 503 `GW-503` |
| 正常透传 | 合法 APP 令牌访问 App 入口 | 转发至 demo，回包保持 `R` 结构 |

鉴权通过后网关向下游透传身份头（下游用于资源权限复核）：
`X-Identity-Domain`、`X-User-Id`、`X-Username`、`X-Token-Version`、`X-Request-Id`、`X-Client-Ip`。

Redis Key 约定（与认证服务共同遵守）：

| Key | 用途 |
| --- | --- |
| `session:{APP\|ADMIN\|DEALER}:{subjectId}` | 登录会话 JSON，认证服务写、网关只读 |
| `auth:blacklist:{jti}` | 登出/吊销令牌黑名单 |
| `security:nonce:{domain}:{nonce}` | 防重放随机数占位（TTL 与时间窗口对齐） |
| `security:ip:blacklist` / `security:ip:whitelist` | 动态 IP 名单（Set，运维 SADD/SREM 热更新） |
| `rate-limit:gateway:{route}:{维度}:{id}` | 令牌桶限流计数 |

---

## 5. 新增一个业务服务怎么做（照抄清单）

1. 复制 `demo-sample-service` 目录，改 artifactId / 端口 / `spring.application.name`，并登记到父 POM `<modules>`。
2. 保持引入 `qinuan-common`、Consul discovery、Config client、actuator 四个依赖。
3. 按 `interfaces / application / domain / infrastructure` 四层写代码，错误码用「模块前缀 + 编号」枚举实现 `ErrorCode`。
4. 在 `config-repo/` 增加 `<服务名>.yml` 与 `<服务名>-dev.yml`；在 `docker/mysql/init` 增加独立库（一服务一库）。
5. 落库时：删除 `application.yml` 里的 DataSource/MyBatis 自动装配排除项，用 Mapper 实现领域仓储接口。
6. 在 `docker/docker-compose.dev.yml` 增加一个 service，健康检查指向 `/actuator/health`。

---

## 6. 配置与密钥治理

- 配置按 `application[-profile].yml`（公共）与 `<服务名>[-profile].yml`（私有）组织，profile 隔离环境（6.4.2 / 13.4.2）。
- 数据库/Redis/第三方密钥**只允许环境变量注入**，仓库内仅留占位与本地默认值（13.4.3）；`.env` 已在 `.gitignore`。
- Config Server 本地默认 `native` 后端读 `config-repo`；测试/生产切 `git` profile，用 `CONFIG_GIT_*` 环境变量接入 Git 仓库。

---

## 7. 现状与边界

- 已交付：父 POM 版本基线、`qinuan-common`、Config Server、本地 Compose、配置仓库样例、demo 脚手架及其测试与 README；
  **`gateway-service` 统一接入网关**（四类入口路由、JWT+Redis 会话/黑名单、三身份域隔离、Redis 限流、
  IP 黑白名单、时间戳防重放、CORS、响应式异常处理，共 35 个离线单元/切片测试）。
- 网关不连 MySQL、不写业务逻辑；会话数据由认证服务写 Redis，网关只读。
- demo 使用内存仓储，免数据库即可演示完整调用链；MyBatis/MySQL 依赖与配置已预置，落库路径见第 5 节。
- 联调路由：网关 `app-demo-sample` 等四条路由已指向 `lb://demo-sample-service`，
  完整环境启动后经 `http://localhost:9000/api/app/v1/demo/**` 即可打通网关到 demo 的调用链。
- 纯本机离线调试：`java -jar gateway-service/target/gateway-service.jar --spring.profiles.active=local`，
  关闭 Consul/Config/Redis 强依赖，仅做 JWT 本地校验。
