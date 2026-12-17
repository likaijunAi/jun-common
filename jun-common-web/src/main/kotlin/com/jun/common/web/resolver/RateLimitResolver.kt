package com.jun.common.web.resolver

/**
 * 请求限流判定器，可由业务方实现并替换默认本地令牌桶实现。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
interface RateLimitResolver : Resolver {

    /**
     * 尝试获取一个请求配额。
     *
     * @param key 限流标识（由 Filter 根据 keyType 生成）
     * @return 是否放行，以及被拒时的重试等待秒数
     */
    fun acquire(key: String): Result

    data class Result(val allowed: Boolean, val retryAfterSeconds: Long)
}
