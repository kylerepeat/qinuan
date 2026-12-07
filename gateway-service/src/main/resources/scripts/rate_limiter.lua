-- =============================================================================
-- 网关令牌桶限流 Lua 脚本（技术方案 11.3.2：网关层按 IP/用户/账号维度限流）
-- 在 Redis 单线程内原子完成「按时间补充令牌 -> 判定 -> 扣减 -> 回写」，避免并发超发。
--
-- KEYS[1] 限流桶 Key（rate-limit:gateway:{route}:{dimension}:{id}）
-- ARGV[1] 桶容量 burstCapacity
-- ARGV[2] 令牌填充速率（个/秒）replenishRate
-- ARGV[3] 当前时间戳（毫秒）
-- ARGV[4] 本次请求消耗令牌数（固定 1）
-- ARGV[5] Key TTL（秒），空闲桶自动回收
--
-- 返回：{是否放行 1/0, 剩余令牌数}
-- =============================================================================
local capacity = tonumber(ARGV[1])
local refill_rate = tonumber(ARGV[2])
local now_ms = tonumber(ARGV[3])
local requested = tonumber(ARGV[4])
local ttl_seconds = tonumber(ARGV[5])

local bucket = redis.call('HMGET', KEYS[1], 'tokens', 'updatedAt')
local tokens = tonumber(bucket[1])
local updated_at = tonumber(bucket[2])

if tokens == nil then
    tokens = capacity
    updated_at = now_ms
end

local elapsed_seconds = math.max(0, now_ms - updated_at) / 1000.0
tokens = math.min(capacity, tokens + (elapsed_seconds * refill_rate))

local allowed = 0
if tokens >= requested then
    tokens = tokens - requested
    allowed = 1
end

redis.call('HMSET', KEYS[1], 'tokens', tokens, 'updatedAt', now_ms)
redis.call('EXPIRE', KEYS[1], ttl_seconds)

return { allowed, tokens }
