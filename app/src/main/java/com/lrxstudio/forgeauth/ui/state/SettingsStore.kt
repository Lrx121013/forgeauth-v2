package com.lrxstudio.forgeauth.ui.state

import kotlinx.coroutines.flow.Flow

/**
 * UI 侧设置只读接口（源文档 §2.2：ui/state/SettingsStore.kt(接口)）。
 * 实现在 data.SettingsStore；UI 层经此解耦，便于 Fake 注入单测。
 */
interface UiSettings {
    val maskCodes: Flow<Boolean>
    val revealOnTap: Flow<Boolean>
    val autoCopy: Flow<Boolean>
    val clipboardTimeout: Flow<Int>
    val decoyEnabled: Flow<Boolean>
    val pinMode: Flow<String>
    val langOverride: Flow<String>
}
