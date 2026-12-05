package com.lrxstudio.forgeauth.ui.state

import com.lrxstudio.forgeauth.data.SettingsStore
import kotlinx.coroutines.flow.Flow

/** data.SettingsStore → ui.state.UiSettings 的适配（依赖倒置，§2.2）。 */
class DataSettingsBridge(private val s: SettingsStore) : UiSettings {
    override val maskCodes: Flow<Boolean> = s.maskCodes
    override val revealOnTap: Flow<Boolean> = s.revealOnTap
    override val autoCopy: Flow<Boolean> = s.autoCopy
    override val clipboardTimeout: Flow<Int> = s.clipboardTimeout
    override val decoyEnabled: Flow<Boolean> = s.decoyEnabled
    override val pinMode: Flow<String> = s.pinMode
    override val langOverride: Flow<String> = s.langOverride
}
