package com.jun.common.web.resolver

import com.jun.common.core.cache.JunCache
import com.jun.common.web.config.JunRateLimitProperties
import org.slf4j.LoggerFactory
import kotlin.math.ceil

/**
 * 基于 JunCache 的限流实现：滑动窗口计数（当前窗口 + 上一窗口加权），多实例共享配额。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
open class JunCacheRateLimitResolver(
    private val junCache: JunCache,
    private val config: JunRateLimitProperties
) : RateLimitResolver {

    private val log = LoggerFactory.getLogger(this::class.java)

    override fun acquire(key: String): RateLimitResolver.Result {
        val windowSeconds = resolveWindowSeconds()
        val windowMillis = windowSeconds * 1000
        val now = System.currentTimeMillis()
        val windowId = now / windowMillis
        val elapsedMillis = now % windowMillis
        val limit = config.capacity.coerceAtLeast(1).toLong()

        val prefix = "jun:rate-limit:${config.name ?: "rateLimit"}:$key:"
        val currentCount = try {
            junCache.increment("$prefix$windowId", 1L, windowSeconds * 2L + 1L)
        } catch (e: Exception) {
            log.warn("JunCache rate limit failed, key={}", key, e)
            null
        }
        if (currentCount == null) {
            log.warn("JunCache rate limit unavailable, key={}", key)
            return RateLimitResolver.Result(true, 0L)
        }

        val previousCount = try {
            junCache.getObject<Long>("${prefix}${windowId - 1}", Long::class.java) ?: 0L
        } catch (e: Exception) {
            log.warn("JunCache rate limit read previous window failed, key={}", key, e)
            0L
        }

        val estimated = currentCount.toDouble() + previousCount * (1.0 - elapsedMillis.toDouble() / windowMillis)
        return if (estimated <= limit.toDouble()) {
            RateLimitResolver.Result(true, 0L)
        } else {
            val retry = retryAfterSeconds(currentCount, previousCount, elapsedMillis, windowMillis, limit)
            RateLimitResolver.Result(false, retry)
        }
    }

    private fun retryAfterSeconds(
        currentCount: Long,
        previousCount: Long,
        elapsedMillis: Long,
        windowMillis: Long,
        limit: Long
    ): Long {
        val remainingMillis = windowMillis - elapsedMillis
        val maxRetry = ceil(remainingMillis / 1000.0).toLong().coerceAtLeast(1L)
        if (previousCount <= 0L || currentCount >= limit) return maxRetry

        val available = limit - currentCount
        val targetMillis = windowMillis * (1.0 - available.toDouble() / previousCount.toDouble())
        if (targetMillis <= elapsedMillis.toDouble()) return maxRetry

        return ceil((targetMillis - elapsedMillis) / 1000.0).toLong()
            .coerceIn(1L, maxRetry)
    }

    private fun resolveWindowSeconds(): Long {
        return config.windowSeconds
            ?.takeIf { it > 0 }
            ?: run {
                val refillPerSecond = config.refillPerSecond
                if (refillPerSecond > 0) {
                    ceil(config.capacity.coerceAtLeast(1) / refillPerSecond).toLong().coerceAtLeast(1L)
                } else {
                    60L
                }
            }
    }
}
