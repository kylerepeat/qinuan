-- =============================================================================
-- 七暖本地开发数据库初始化（仅容器首次初始化时自动执行）
-- 技术方案 7.3.2：一个服务一个独立库/schema，不共享业务表。
-- 这里先建示例服务逻辑库；后续每个业务服务新增独立库与账号授权。
-- =============================================================================

CREATE DATABASE IF NOT EXISTS qinuan_demo
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

-- 业务库账号由 MYSQL_USER/MYSQL_PASSWORD 环境变量创建（见 docker-compose.base.yml），
-- 此处授予其对示例库的全部权限。真实环境按最小权限原则逐库授权。
GRANT ALL PRIVILEGES ON qinuan_demo.* TO 'qinuan'@'%';

-- 预留：后续业务服务逻辑库命名与技术方案 7.3.2 保持一致，例如
-- CREATE DATABASE qinuan_user; CREATE DATABASE qinuan_order; ...

FLUSH PRIVILEGES;
