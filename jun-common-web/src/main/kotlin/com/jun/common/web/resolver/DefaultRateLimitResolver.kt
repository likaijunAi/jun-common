package com.jun.common.web.resolver

import com.jun.common.web.config.JunRateLimitProperties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil

/**
 * 默认限流实现：单 JVM 本地令牌桶。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
open class DefaultRateLimitResolver(private val config: JunRateLimitProperties) : RateLimitResolver {

    private data class Bucket(var tokens: Double, var lastRefillMillis: Long, var lastAccessMillis: Long)

    companion object {
        private const val CLEANUP_INTERVAL_MS = 60_000L
        private const val IDLE_BUCKET_TTL_MS = 300_000L // 5 minutes
    }

    private val buckets = ConcurrentHashMap<String, Bucket>()
    private val lastCleanup = AtomicLong(System.currentTimeMillis())

    override fun acquire(key: String): RateLimitResolver.Result {
        val now = System.currentTimeMillis()
        cleanupIfNeeded(now)

        val capacity = config.capacity.coerceAtLeast(1).toDouble()
        val refillPerSecond = config.refillPerSecond.coerceAtLeast(0.0)

        var allowed = false
        val bucket = buckets.compute(key) { _, existing ->
            val current = existing ?: Bucket(capacity, now, now)
            current.lastAccessMillis = now

            if (refillPerSecond > 0) {
                val elapsed = now - current.lastRefillMillis
                when {
                    elapsed < 0 -> current.lastRefillMillis = now
                    elapsed > 0 -> {
                        val newTokens = current.tokens + (elapsed / 1000.0 * refillPerSecond)
                        current.tokens = newTokens.coerceAtMost(capacity)
                        current.lastRefillMillis = now
                    }
                }
            }

            if (current.tokens >= 1.0) {
                current.tokens -= 1.0
                allowed = true
            }
            current
        }!!

        val retry = calculateRetry(allowed, bucket.tokens, refillPerSecond)
        return RateLimitResolver.Result(allowed, retry)
    }

    private fun calculateRetry(allowed: Boolean, tokens: Double, refillPerSecond: Double): Long {
        if (allowed) return 0L
        if (refillPerSecond <= 0) {
            return IDLE_BUCKET_TTL_MS / 1000
        }
        val needed = 1.0 - tokens
        return ceil(needed / refillPerSecond).toLong().coerceAtLeast(1L)
    }

    private fun cleanupIfNeeded(now: Long) {
        val previous = lastCleanup.get()
        if (now - previous < CLEANUP_INTERVAL_MS) return
        if (!lastCleanup.compareAndSet(previous, now)) return

        val capacity = config.capacity.coerceAtLeast(1).toDouble()
        val refillPerSecond = config.refillPerSecond.coerceAtLeast(0.0)
        val refillTtl = if (refillPerSecond > 0) {
            (ceil(capacity / refillPerSecond) * 2 * 1000).toLong()
        } else {
            IDLE_BUCKET_TTL_MS
        }
        val idleTtl = maxOf(IDLE_BUCKET_TTL_MS, refillTtl)

        val iterator = buckets.entries.iterator()
        while (iterator.hasNext()) {
            val bucket = iterator.next().value
            if (now - bucket.lastAccessMillis <= idleTtl) continue
            if (refillPerSecond <= 0) continue

            val elapsed = maxOf(0L, now - bucket.lastRefillMillis)
            val refilled = (bucket.tokens + elapsed / 1000.0 * refillPerSecond).coerceAtMost(capacity)
            if (refilled >= capacity - 1e-9) {
                iterator.remove()
            }
        }
    }
}