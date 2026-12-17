package com.jun.common.web.resolver

import com.jun.common.core.cache.JunCache
import com.jun.common.web.config.JunBlacklistProperties
import org.slf4j.LoggerFactory
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * 基于 JunCache 的黑名单实现：违规计数与封禁标记共享，多实例共享配额。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
open class JunCacheBlacklistManager(
    private val junCache: JunCache,
    private val config: JunBlacklistProperties
) : BlacklistManager {

    private val log = LoggerFactory.getLogger(this::class.java)
    private val prefix = "jun:blacklist:${config.name ?: "blacklist"}"

    override fun check(key: String): BlacklistManager.CheckResult {
        val banKey = banKey(key)
        return try {
            val expireAt = junCache.getObject<Long>(banKey, Long::class.java)
            val now = System.currentTimeMillis()
            if (expireAt == null || expireAt <= now) {
                if (expireAt != null) junCache.del(banKey)
                BlacklistManager.CheckResult(false, 0L)
            } else {
                val retry = ceil((expireAt - now) / 1000.0).toLong().coerceAtLeast(1L)
                BlacklistManager.CheckResult(true, retry)
            }
        } catch (e: Exception) {
            log.warn("JunCache blacklist check failed, key={}", key, e)
            BlacklistManager.CheckResult(false, 0L)
        }
    }

    override fun record(key: String) {
        val now = System.currentTimeMillis()
        try {
            config.rules.forEachIndexed { index, rule ->
                val windowSeconds = rule.windowSeconds.coerceAtLeast(1L)
                val windowId = now / (windowSeconds * 1000)
                val ruleName = rule.name ?: "r$index"
                val counterKey = "$prefix:$ruleName:$key:$windowId"
                val count = junCache.increment(counterKey, 1L, windowSeconds + 1L) ?: 0L
                if (count >= rule.threshold.coerceAtLeast(1).toLong()) {
                    val banSeconds = rule.banSeconds.coerceAtLeast(1L)
                    junCache.setObject(banKey(key), now + banSeconds * 1000, banSeconds, TimeUnit.SECONDS)
                    junCache.del(counterKey)
                    return
                }
            }
        } catch (e: Exception) {
            log.warn("JunCache blacklist record failed, key={}", key, e)
        }
    }

    private fun banKey(key: String) = "$prefix:ban:$key"
}
