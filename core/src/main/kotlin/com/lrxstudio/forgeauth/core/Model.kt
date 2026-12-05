package com.lrxstudio.forgeauth.core

import kotlinx.serialization.Serializable

enum class OtpType { TOTP, HOTP, STEAM, TEMPLATE }

enum class OtpAlgorithm { SHA1, SHA256, SHA512 }

enum class TemplateKind { URL, TEXT, MD5 }

/** 自定义模板码配置（源文档 §3）。 */
@Serializable
data class TemplateConfig(
    val kind: TemplateKind,
    /** URL/TEXT 输出模板，占位符 {code} {otp} {time} {label} {counter} */
    val pattern: String = "{code}",
    /** MD5 输入模板（先替换再取 MD5 hex） */
    val md5Input: String = "{secret}{code}",
    /** MD5 输出截断长度 */
    val outLength: Int = 6,
)

/** 单个验证器账目。字段与语义严格照抄源文档 §3，全部 @Serializable。 */
@Serializable
data class OtpAccount(
    val id: String,
    val label: String,
    val issuer: String = "",
    /** Base32 文本（STEAM 同） */
    val secret: String,
    val type: OtpType = OtpType.TOTP,
    /** STEAM 固定 SHA1 */
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    /** 5–8；STEAM 恒 5（C-14） */
    val digits: Int = 6,
    /** 10–120 秒 */
    val period: Int = 30,
    /** HOTP 计数器 */
    val counter: Long = 0,
    val icon: String = "🔑",
    val color: String = "",
    val groupId: String = "",
    val pinned: Boolean = false,
    val sortOrder: Int = 0,
    /** 逐账目二次锁 */
    val requireUnlock: Boolean = false,
    /** 伪装库可见 */
    val decoyVisible: Boolean = false,
    val template: TemplateConfig? = null,
    val copyCount: Int = 0,
    val lastUsedAt: Long = 0,
    val createdAt: Long = 0,
    /** 非 0 → 回收站；30 天后清理 */
    val deletedAt: Long = 0,
)

@Serializable
data class VaultGroup(
    val id: String,
    val name: String,
    val order: Int = 0,
)

@Serializable
data class VaultData(
    val schema: Int = 1,
    val accounts: List<OtpAccount> = emptyList(),
    val groups: List<VaultGroup> = emptyList(),
    val updatedAt: Long = 0,
)
