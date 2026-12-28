package com.guardrails.agent.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.script.RedisScript
import org.springframework.data.redis.serializer.GenericToStringSerializer
import org.springframework.stereotype.Service

/**
 * Распределённый ограничитель скорости запросов (rate limiter).
 *
 * Использует Redis с Lua-скриптом для атомарной проверки и увеличения
 * счётчиков. Работает корректно при нескольких инстансах приложения.
 */
@Service
class RateLimiter(
    redisTemplate: RedisTemplate<String, String>
) {
    private val scriptExecutor: RedisTemplate<String, String> = run {
        val template = redisTemplate
        template.valueSerializer = GenericToStringSerializer(Long::class.java)
        template
    }

    @Value("\${guardrails.rate-limit.requests-per-minute:60}") private var requestsPerMinute: Int = 60
    @Value("\${guardrails.rate-limit.burst-size:10}") private var burstSize: Int = 10

    private val luaScript: RedisScript<Long> = RedisScript.of(
        """
            local windowKey = KEYS[1]
            local burstKey = KEYS[2]
            local now = tonumber(ARGV[1])
            local windowDuration = tonumber(ARGV[2])
            local maxRequests = tonumber(ARGV[3])
            local burstSize = tonumber(ARGV[4])

            local windowStart = tonumber(redis.call('GET', windowKey .. ':start') or '0')
            if (now - windowStart) > windowDuration then
                redis.call('SET', windowKey, 1)
                redis.call('SET', windowKey .. ':start', now)
                redis.call('EXPIRE', windowKey, 61)
                redis.call('SET', burstKey, 1)
                redis.call('EXPIRE', burstKey, 61)
                return 1
            end

            local burst = tonumber(redis.call('GET', burstKey) or '0')
            if burst >= burstSize then return 0 end
            redis.call('INCR', burstKey)

            local count = tonumber(redis.call('GET', windowKey) or '0')
            if count >= maxRequests then return 0 end
            redis.call('INCR', windowKey)

            return 1
        """.trimIndent(),
        Long::class.java
    )

    /**
     * Проверяет, разрешён ли запрос для данного ключа.
     */
    fun tryAcquire(key: String): Boolean {
        val windowKey = "rate:window:$key"
        val burstKey = "rate:burst:$key"
        val now = System.currentTimeMillis()

        val result = scriptExecutor.execute(
            luaScript,
            listOf(windowKey, burstKey),
            now.toString(), WINDOW_DURATION_MS.toString(), requestsPerMinute.toString(), burstSize.toString()
        )

        return result == 1L
    }

    /**
     * Возвращает текущую конфигурацию.
     */
    fun getConfig(): Map<String, Any> = mapOf(
        "requests_per_minute" to requestsPerMinute,
        "burst_size" to burstSize,
        "storage" to "redis"
    )

    companion object {
        private const val WINDOW_DURATION_MS = 60_000L
    }
}
