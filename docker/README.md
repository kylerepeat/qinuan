# 本地基础设施与应用编排

对应技术方案 13.1.4：按「基础层 + 环境层」拆分 Compose 文件。

## 文件说明

| 文件 | 作用 |
| --- | --- |
| `docker-compose.base.yml` | 基础组件：Consul、MySQL 8.0、Redis 7（含健康检查与持久卷） |
| `docker-compose.dev.yml` | 应用：config-server、gateway-service、demo-sample-service，以及可选 Prometheus/Grafana |
| `mysql/init/01_init_databases.sql` | MySQL 首次初始化，创建示例逻辑库（一服务一库，技术方案 7.3.2） |
| `prometheus/prometheus.yml` | 指标抓取配置 |

## 启动步骤

```bash
# 在本目录（docker/）下执行

# 1. 仅基础设施
docker compose -f docker-compose.base.yml up -d

# 2. 基础设施 + 应用
docker compose -f docker-compose.base.yml -f docker-compose.dev.yml up -d --build

# 3. 叠加监控栈（Prometheus + Grafana）
docker compose -f docker-compose.base.yml -f docker-compose.dev.yml --profile monitoring up -d --build
```

## 环境变量

默认值已可用于本地开发；需要自定义时在本目录创建 `.env` 文件（已被 `.gitignore` 忽略，禁止提交），
可用字段见根目录 `.env.example`。

## 访问入口

- Consul：http://localhost:8500 （服务注册与健康检查可视化）
- Config Server：http://localhost:8888
- gateway-service（统一入口）：http://localhost:9000
- demo-sample-service：http://localhost:8081（联调时经网关访问，见根 README 第 4 节）
- Grafana：http://localhost:3000（admin / qinuan_grafana）

## 停止与清理

```bash
# 停止容器（保留数据卷）
docker compose -f docker-compose.base.yml -f docker-compose.dev.yml down

# 连同数据卷一起清理（慎用，会清空 MySQL/Redis/Consul 数据）
docker compose -f docker-compose.base.yml down -v
```

## 生产环境说明

本目录面向本地/开发环境。生产按技术方案 13.2 单独维护 prod 编排，敏感配置全部通过环境变量或
挂载文件注入，禁止把密钥写入仓库或镜像。
