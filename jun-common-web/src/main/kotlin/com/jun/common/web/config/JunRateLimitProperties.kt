package com.jun.common.web.config

/**
 * 请求限流规则配置，作为 jun.web.security.rate-limit 列表中的单项。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
open class JunRateLimitProperties : JunSecurityProperties() {

    /**
     * 令牌桶容量（突发请求上限），至少为 1。
     */
    var capacity: Int = 60

    /**
     * 每秒补充的令牌数，0 表示不补充。
     */
    var refillPerSecond: Double = 10.0

    /**
     * 限流维度：IP / HEADER / USER。
     * USER 依赖前置鉴权 Filter 写入 VERIFY_USER_ID 属性。
     */
    var keyType: KeyType = KeyType.IP

    /**
     * keyType=HEADER 时读取的请求头名称。
     */
    var headerName: String? = null

    /**
     * 是否按 HTTP 方法与 URI 进一步细分限流桶。
     */
    var includeUri: Boolean = false

    /**
     * 覆盖全局 errorRateLimit 的业务错误码。
     */
    var code: Int? = null

    /**
     * 覆盖全局 errorRateLimit 的错误提示。
     */
    var msg: String? = null

    /**
     * 限流存储实现：LOCAL（默认本地令牌桶）/ JUN_CACHE（基于 JunCache 的固定窗口计数）。
     */
    var store: Store = Store.LOCAL

    /**
     * JUN_CACHE 模式的固定窗口秒数；为空时按 capacity / refillPerSecond 推导。
     */
    var windowSeconds: Long? = null

    /**
     * 黑名单配置，默认关闭。
     */
    var blacklist: JunBlacklistProperties = JunBlacklistProperties()

    enum class KeyType {
        IP, HEADER, USER
    }

    enum class Store {
        LOCAL, JUN_CACHE
    }
}
