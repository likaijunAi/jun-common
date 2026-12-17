package com.jun.common.web.resolver

/**
 * 黑名单管理器，可由业务方实现并注册 ResolverFactory Bean 替换默认实现。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
interface BlacklistManager : Resolver {

    /**
     * 判断 key 是否处于封禁状态。
     *
     * @return 是否封禁，以及剩余封禁秒数
     */
    fun check(key: String): CheckResult

    /**
     * 记录一次限流命中，由规则决定是否进入黑名单。
     */
    fun record(key: String)

    data class CheckResult(val blocked: Boolean, val retryAfterSeconds: Long)
}
