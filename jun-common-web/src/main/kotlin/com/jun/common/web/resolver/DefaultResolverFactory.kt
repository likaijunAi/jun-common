package com.jun.common.web.resolver

import com.jun.common.core.cache.JunCache
import com.jun.common.web.config.JunBasicProperties
import com.jun.common.web.config.JunBlacklistProperties
import com.jun.common.web.config.JunJwtProperties
import com.jun.common.web.config.JunRateLimitProperties
import com.jun.common.web.config.JunSecurityProperties
import com.jun.common.web.spring.ApplicationHolder
import org.slf4j.LoggerFactory

/**
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 * create 2026/11/20 14:54
 **/
open class DefaultResolverFactory : ResolverFactory {
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun createResolver(props: JunSecurityProperties): Resolver? = when (props) {
        is JunBasicProperties -> DefaultBasicResolver(props)
        is JunJwtProperties -> DefaultJwtResolver(props)
        is JunBlacklistProperties -> when (props.store) {
            JunBlacklistProperties.Store.JUN_CACHE -> {
                val junCache = ApplicationHolder.getBeanOrNull(JunCache::class.java)
                if (junCache != null) {
                    JunCacheBlacklistManager(junCache, props)
                } else {
                    logger.warn("JunCache bean is not found, fallback to local blacklist manager, name={}", props.name)
                    DefaultBlacklistManager(props)
                }
            }
            else -> DefaultBlacklistManager(props)
        }
        is JunRateLimitProperties -> when (props.store) {
            JunRateLimitProperties.Store.JUN_CACHE -> {
                val junCache = ApplicationHolder.getBeanOrNull(JunCache::class.java)
                if (junCache != null) {
                    JunCacheRateLimitResolver(junCache, props)
                } else {
                    logger.warn("JunCache bean is not found, fallback to local rate limit resolver, name={}", props.name)
                    DefaultRateLimitResolver(props)
                }
            }
            else -> DefaultRateLimitResolver(props)
        }
        else -> {
            logger.warn("Unknown security properties type: ${props.javaClass.name}")
            null
        }
    }
}