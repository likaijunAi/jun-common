package com.jun.common.core.db.mybatis

import com.baomidou.mybatisplus.core.toolkit.StringUtils
import com.jun.common.core.util.AesUtil
import org.apache.ibatis.type.JdbcType
import org.apache.ibatis.type.StringTypeHandler
import java.sql.CallableStatement
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.SQLException

/**
 * @author leolee
 * https://github.com/likaijunAi
 * l@xsocket.cn
 * create 2026/12/16 16:46
 **/
class EncryptStringTypeHandler(private val encryptKey:String): StringTypeHandler() {

    @Throws(SQLException::class)
    override fun setNonNullParameter(ps: PreparedStatement, i: Int, parameter: String?, jdbcType: JdbcType?) {
        if (parameter == null) {
            ps.setString(i, null)
            return
        }
        val result = AesUtil.encrypt(parameter, encryptKey)
        ps.setString(i, result)
    }

    @Throws(SQLException::class)
    override fun getNullableResult(rs: ResultSet, columnName: String?): String? {
        val string = rs.getString(columnName)?.let {
            AesUtil.decrypt(it, encryptKey)
        }
        return if (StringUtils.isBlank(string)) null else string
    }

    @Throws(SQLException::class)
    override fun getNullableResult(rs: ResultSet, columnIndex: Int): String? {
        val string = rs.getString(columnIndex)?.let {
            AesUtil.decrypt(it, encryptKey)
        }
        return if (StringUtils.isBlank(string)) null else string
    }

    @Throws(SQLException::class)
    override fun getNullableResult(cs: CallableStatement, columnIndex: Int): String? {
        val string = cs.getString(columnIndex)?.let {
            AesUtil.decrypt(it, encryptKey)
        }
        return if (StringUtils.isBlank(string)) null else string
    }
}