package com.jun.common.web.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * @author likaijun
 * https://github.com/likaijunAi
 * l@xsocket.cn
 * created at 2024/7/7 13:19
 **/
@ConfigurationProperties("jun.web.security")
class JunWebSecurityProperties {

    var jwtEnable:Boolean?=null
    var basicEnable:Boolean?=null
    var signatureEnable:Boolean?=null
    var customEnable:Boolean?=null
    var rateLimitEnable:Boolean?=null

    var jwt: List<JunJwtProperties>? = null
    var basic: List<JunBasicProperties>? = null
    var signature: List<JunSignatureProperties>? = null
    var custom: List<JunCustomProperties>? = null
    var rateLimit: List<JunRateLimitProperties>? = null

    var errorNoToken: ErrorCode = ErrorCode(4011, "请登录")
    var errorTokenExpired: ErrorCode = ErrorCode(4012, "登录已过期")
    var errorTokenInvalid: ErrorCode = ErrorCode(4013, "登录已失效")
    var errorTokenPermission: ErrorCode = ErrorCode(4014, "没有访问权限")
    var errorRateLimit: ErrorCode = ErrorCode(4291, "请求过于频繁，请稍后再试")
    var errorBlacklist: ErrorCode = ErrorCode(4292, "访问已被限制，请稍后再试")

    class ErrorCode(var code: Int, var msg: String?)
}