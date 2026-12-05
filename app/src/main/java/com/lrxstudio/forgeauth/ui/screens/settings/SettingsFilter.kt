package com.lrxstudio.forgeauth.ui.screens.settings

/**
 * 伪装库设置页过滤（源文档 §5.2：过滤逻辑单列，页面禁止散落 if）。
 * 精简页隐藏：双PIN/隐藏库、回收站、助记词、重置抹除。
 */
enum class SettingsSection { APPEARANCE, LANGUAGE, SECURITY, BACKUP, ABOUT, DECOY_ENTRY }

object SettingsFilter {
    /** decoy 视图下可见的分组白名单。 */
    fun visible(fakeView: Boolean): List<SettingsSection> =
        if (!fakeView) SettingsSection.entries.toList()
        else listOf(SettingsSection.APPEARANCE, SettingsSection.LANGUAGE, SettingsSection.ABOUT)

    /** 安全组内的条目级过滤（伪装视图仅留改 PIN 基础项）。 */
    fun securityItems(fakeView: Boolean): List<String> =
        if (!fakeView) listOf("pin", "biometric", "per_account_default", "clipboard_timeout",
            "flag_secure", "decoy", "mnemonic")
        else listOf("pin", "biometric")
}
