package com.jun.common.web.filter

import com.jun.common.core.web.GsonFactory
import com.jun.common.core.web.Resp
import com.jun.common.web.config.JunRateLimitProperties
import com.jun.common.web.config.JunWebSecurityProperties
import com.jun.common.web.resolver.RateLimitResolver
import com.jun.common.web.resolver.ResolverManager
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory

/**
 * 请求限流 Filter，通过 RateLimitResolver 判定，超限时返回 HTTP 429。
 *
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 */
class JunRateLimitFilter(
    private val resolverManager: ResolverManager,
    private val securityProperties: JunWebSecurityProperties,
    private val rateLimitProperties: JunRateLimitProperties
) : SecurityFilter(rateLimitProperties) {

    private val log = LoggerFactory.getLogger(this::class.java)
    private var resolver: RateLimitResolver? = null

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        if ("OPTIONS".equals(request.method, ignoreCase = true)) {
            filterChain.doFilter(request, response)
            return
        }

        val requestUri = request.requestURI
        if (!shouldFilter(requestUri)) {
            filterChain.doFilter(request, response)
            return
        }

        val currentResolver = resolver ?: resolverManager.createResolver(rateLimitProperties).also {
            resolver = it as? RateLimitResolver
        }
        if (currentResolver !is RateLimitResolver) {
            log.warn("RateLimitResolver is not found, name={}", rateLimitProperties.name)
            filterChain.doFilter(request, response)
            return
        }

        val key = resolveKey(request)
        val result = currentResolver.acquire(key)
        if (!result.allowed) {
            log.warn("Rate limit exceeded, key={}, method={}, uri={}", key, request.method, requestUri)
            reject(response, result.retryAfterSeconds)
            return
        }

        filterChain.doFilter(request, response)
    }

    private fun resolveKey(request: HttpServletRequest): String {
        val identity = when (rateLimitProperties.keyType) {
            JunRateLimitProperties.KeyType.HEADER ->
                rateLimitProperties.headerName?.let { request.getHeader(it) }
                    ?.takeIf { it.isNotBlank() }
                    ?: getClientIp(request)
                    ?: "unknown"

            JunRateLimitProperties.KeyType.USER ->
                request.getAttribute(JunWebRequestTraceFilter.VERIFY_USER_ID)?.toString()
                    ?: getClientIp(request)
                    ?: "unknown"

            JunRateLimitProperties.KeyType.IP -> getClientIp(request) ?: "unknown"
        }
        return if (rateLimitProperties.includeUri) {
            "$identity|${request.method}|${request.requestURI}"
        } else {
            identity
        }
    }

    private fun reject(response: HttpServletResponse, retryAfterSeconds: Long) {
        val error = securityProperties.errorRateLimit
        val code = rateLimitProperties.code ?: error.code
        val msg = rateLimitProperties.msg ?: error.msg

        response.status = 429
        response.contentType = "application/json;charset=UTF-8"
        if (retryAfterSeconds > 0) {
            response.setHeader("Retry-After", retryAfterSeconds.toString())
        }
        response.writer.write(GsonFactory.defaultGson.toJson(Resp.fail<String?>(msg, code)))
    }
}
