# 七暖 APP 后端工程（qinuan）

七暖会员健康管理平台后端。本仓库当前交付**工程底座与核心公共包**：统一父 POM、本地基础设施
Docker Compose、配置中心样例、`qinuan-common` 公共包，以及一个可直接照抄的脚手架服务
`demo-sample-service`。网关与具体业务服务在后续迭代按本模板开发。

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
├── demo-sample-service/          # 脚手架模板服务，后续业务服务照此创建
├── config-repo/                  # 配置仓库样例（公共配置 + 服务私有 + 环境隔离）
└── docker/                       # 本地基础设施与应用编排
    ├── docker-compose.base.yml   # Consul / MySQL / Redis
    ├── docker-compose.dev.yml    # config-server / demo-service / 可选监控栈
    ├── mysql/init/               # 数据库初始化（一服务一库）
    └── prometheus/               # 指标采集配置
```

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
| 示例服务 | http://localhost:8081 |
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

- 已交付：父 POM 版本基线、`qinuan-common`、Config Server、本地 Compose、配置仓库样例、demo 脚手架及其测试与 README。
- **未包含**：Spring Cloud Gateway 网关与具体业务微服务（按要求本期不动，后续基于本模板开发）。
- demo 使用内存仓储，免数据库即可演示完整调用链；MyBatis/MySQL 依赖与配置已预置，落库路径见第 5 节。
