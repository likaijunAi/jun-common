package com.jun.common.web.resolver

import com.jun.common.web.config.JunBlacklistProperties
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/**
 * 默认黑名单实现：单 JVM 内存，按配置规则统计违规次数并封禁。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
open class DefaultBlacklistManager(private val config: JunBlacklistProperties) : BlacklistManager {

    private class Violations(val timestamps: MutableList<Long>)

    private val violations = ConcurrentHashMap<String, Violations>()
    private val bans = ConcurrentHashMap<String, Long>()
    private val maxWindowMillis: Long by lazy {
        (config.rules.maxOfOrNull { it.windowSeconds.coerceAtLeast(1L) } ?: 60L) * 1000
    }

    override fun check(key: String): BlacklistManager.CheckResult {
        val now = System.currentTimeMillis()
        val expireAt = bans[key]
        if (expireAt == null) {
            cleanupViolations(key, now)
            return BlacklistManager.CheckResult(false, 0L)
        }
        if (expireAt <= now) {
            bans.remove(key, expireAt)
            violations.remove(key)
            return BlacklistManager.CheckResult(false, 0L)
        }
        val retry = ceil((expireAt - now) / 1000.0).toLong().coerceAtLeast(1L)
        return BlacklistManager.CheckResult(true, retry)
    }

    override fun record(key: String) {
        val now = System.currentTimeMillis()
        val entry = violations.computeIfAbsent(key) { Violations(mutableListOf()) }
        synchronized(entry.timestamps) {
            val timestamps = entry.timestamps
            timestamps.add(now)
            timestamps.removeAll { it < now - maxWindowMillis }

            val matched = config.rules.firstOrNull { rule ->
                val windowMillis = rule.windowSeconds.coerceAtLeast(1L) * 1000
                timestamps.count { it >= now - windowMillis } >= rule.threshold.coerceAtLeast(1)
            }
            if (matched != null) {
                bans[key] = now + matched.banSeconds.coerceAtLeast(1L) * 1000
                timestamps.clear()
            }
        }
    }

    private fun cleanupViolations(key: String, now: Long) {
        val entry = violations[key] ?: return
        synchronized(entry.timestamps) {
            if (entry.timestamps.isEmpty() || entry.timestamps.last() < now - maxWindowMillis) {
                violations.remove(key, entry)
            }
        }
    }
}
