# 配置仓库（config-repo）

Spring Cloud Config 的后端配置样例，落实技术方案 6.4.2 / 13.4.2 的组织方式。
本地由 config-server 以 `native` profile 直接读取本目录；测试/生产切换为 Git 后端后，
把本目录内容迁移到独立的配置 Git 仓库即可。

## 命名与加载规则

| 文件 | 加载范围 | 用途 |
| --- | --- | --- |
| `application.yml` | 所有服务、所有环境 | 平台公共基线（日志、actuator、Jackson） |
| `application-dev.yml` | 所有服务、dev profile | 开发环境 MySQL/Redis/Consul 连接 |
| `application-prod.yml` | 所有服务、prod profile | 生产占位（仅环境变量，无明文密钥） |
| `<服务名>.yml` | 指定服务、所有环境 | 服务私有默认配置 |
| `<服务名>-<profile>.yml` | 指定服务、指定环境 | 服务私有环境差异配置 |

优先级：服务私有配置 > 公共配置；带 profile 的配置 > 不带 profile 的配置。

## 当前样例

- `demo-sample-service.yml`：示例服务业务参数 `qinuan.demo.*`。
- `demo-sample-service-dev.yml`：dev 下覆盖欢迎语与数据源库名，演示 profile 隔离与覆盖优先级。
- `gateway-service.yml`：网关四类入口路由（app/admin/dealer/open）与 JWT、白名单、限流、IP 风控参数。
- `gateway-service-dev.yml`：dev 环境 fail-open、放宽限流阈值；
- `gateway-service-prod.yml`：生产样例，RS256、fail-closed、全量防重放，敏感值全部环境变量占位。

## 密钥红线（技术方案 13.4.3）

- 数据库密码、Redis 密码、JWT 密钥、第三方密钥**禁止明文入库**。
- 仓库内只允许出现 `${ENV_VAR:本地默认值}` 形式的占位；生产环境的默认值也不允许写。
- 密钥通过部署环境变量、挂载文件或加密配置注入。
