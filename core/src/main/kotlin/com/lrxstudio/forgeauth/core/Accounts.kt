package com.lrxstudio.forgeauth.core

/**
 * 图标/排序派生与账目工厂（UI 侧复用，保持 core 可单测）。
 */
object Accounts {

    /** 默认 emoji：按 label 首字符哈希取值集（§1.1 账目图标 / spec A-07）。 */
    private val ICONS = listOf("🔑", "🛡️", "📦", "🌐", "💼", "🎮", "📱", "🧭", "🔒", "✨", "🚀", "🍀")

    /** FNV-1a 32bit。⚠️ §13-7：字面量 2166136261 > Int.MAX，必须写成 Long 再 toInt()。 */
    fun fnv1a(s: String): Int {
        var h = 2166136261L.toInt()   // §13-7：字面量超 Int.MAX，先 Long 再收窄
        for (c in s) {
            h = ((h.toLong() and 0xFFFFFFFFL) xor c.code.toLong()).toInt()
            h = (h.toLong() * 16777619L).toInt()
        }
        return h
    }

    fun defaultIcon(label: String): String {
        if (label.isBlank()) return ICONS[0]
        return ICONS[(fnv1a(label.trim()).toLong() and 0x7FFFFFFFL).toInt() % ICONS.size]
    }

    /** 新建账目（校验集中在这里，供 add 页行内报错复用）。 */
    fun new(
        label: String,
        secret: String,
        issuer: String = "",
        type: OtpType = OtpType.TOTP,
        digits: Int = 6,
        period: Int = 30,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
        template: TemplateConfig? = null,
        decoyVisible: Boolean = false,
        requireUnlock: Boolean = false,
    ): Result<OtpAccount> {
        val problems = validate(label, secret, type, digits, period, template)
        if (problems.isNotEmpty()) return Result.failure(IllegalArgumentException(problems.joinToString("; ")))
        val now = System.currentTimeMillis()
        val effectiveDigits = if (type == OtpType.STEAM) 5 else digits          // C-14
        val effectiveAlg = if (type == OtpType.STEAM) OtpAlgorithm.SHA1 else algorithm
        return Result.success(
            OtpAccount(
                id = java.util.UUID.randomUUID().toString(),
                label = label.trim(),
                issuer = issuer.trim(),
                secret = Base32.decode(secret).let { Base32.encode(it) },  // 规范化大写
                type = type,
                algorithm = effectiveAlg,
                digits = effectiveDigits,
                period = period.coerceIn(10, 120),
                icon = defaultIcon(label.ifBlank { issuer }),
                template = template,
                decoyVisible = decoyVisible,
                requireUnlock = requireUnlock,
                createdAt = now,
            ),
        )
    }

    /** 返回本地化 key 列表（不返回文案，i18n 在 UI 层映射，D-22/F-02）。 */
    fun validate(
        label: String, secret: String, type: OtpType, digits: Int, period: Int, template: TemplateConfig?,
    ): List<String> {
        val out = ArrayList<String>()
        if (label.isBlank()) out.add("err_label_empty")
        if (secret.isBlank()) out.add("err_secret_empty") else try {
            if (Base32.decode(secret).isEmpty()) out.add("err_secret_empty")
        } catch (e: IllegalArgumentException) {
            out.add(e.message ?: "err_secret_invalid")
        }
        if (type != OtpType.STEAM && digits !in 5..8) out.add("err_digits_range")
        if (period !in 10..120) out.add("err_period_range")
        if (type == OtpType.TEMPLATE && template == null) out.add("err_template_missing")
        return out
    }
}
