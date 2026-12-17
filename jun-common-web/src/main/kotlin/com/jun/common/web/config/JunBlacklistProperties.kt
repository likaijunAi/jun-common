package com.jun.common.web.config

/**
 * 黑名单配置，嵌套在 jun.web.security.rate-limit[*].blacklist 下。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
open class JunBlacklistProperties : JunSecurityProperties() {

    /**
     * 是否启用黑名单。
     */
    var enable: Boolean = false

    /**
     * 存储实现：LOCAL（默认本地内存）/ JUN_CACHE（基于 JunCache，多实例共享）。
     */
    var store: Store = Store.LOCAL

    /**
     * 进入黑名单的判定规则，按配置顺序匹配，首条命中生效。
     */
    var rules: List<Rule> = emptyList()

    class Rule {
        var name: String? = null

        /**
         * 统计窗口内的违规次数阈值。
         */
        var threshold: Int = 5

        /**
         * 违规统计窗口秒数。
         */
        var windowSeconds: Long = 60

        /**
         * 命中后封禁秒数。
         */
        var banSeconds: Long = 300
    }

    enum class Store {
        LOCAL, JUN_CACHE
    }
}
