package com.lrxstudio.forgeauth.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * 类型安全设置层（源文档 §5.3 键表全量）。
 * ⚠️ §13-6：DataStore 同名多实例直接崩 —— 四个 store 名字互不相同，且各只建一个实例。
 */

// 属性式委托，进程内单例
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("forge_settings")
private val Context.pinStore: DataStore<Preferences> by preferencesDataStore("forge_pin")
private val Context.lockStore: DataStore<Preferences> by preferencesDataStore("forge_lock")

enum class ThemeKind { MATERIAL, MUIX, LUMEN }
enum class WidgetMode { PLAIN, MASKED }
enum class AnimLevel { ON, LOW, HIGH, OFF }

class SettingsStore(private val context: Context) {

    object Keys {
        val themeKind = stringPreferencesKey("themeKind")
        val darkMode = stringPreferencesKey("darkMode")
        val accent = intPreferencesKey("accent")
        val animLevel = stringPreferencesKey("animLevel")
        val maskCodes = booleanPreferencesKey("maskCodes")
        val revealOnTap = booleanPreferencesKey("revealOnTap")
        val autoCopy = booleanPreferencesKey("autoCopy")
        val clipboardTimeout = intPreferencesKey("clipboardTimeout")
        val flagSecureEnabled = booleanPreferencesKey("flagSecureEnabled")
        val pinMode = stringPreferencesKey("pinMode")
        val decoyEnabled = booleanPreferencesKey("decoyEnabled")
        val perAccountLockDefault = booleanPreferencesKey("perAccountLockDefault")
        val langOverride = stringPreferencesKey("langOverride")
        val widgetMode = stringPreferencesKey("widgetMode")
        val biometricEnabled = booleanPreferencesKey("biometricEnabled")
        val wizardDone = booleanPreferencesKey("wizardDone")
        // pin store 独立
        val realPin = stringPreferencesKey("realPin")
        val fakePin = stringPreferencesKey("fakePin")
        val pinSaltReal = stringPreferencesKey("pinSaltReal")
        val pinSaltFake = stringPreferencesKey("pinSaltFake")
        val failCount = intPreferencesKey("failCount")
        val cooldownUntil = longPreferencesKey("cooldownUntil")
        // lock store
        val locked = booleanPreferencesKey("locked")
    }

    private fun <T> Flow<Preferences>.get(key: Preferences.Key<T>, default: T): Flow<T> =
        map { it[key] ?: default }

    // ---- 读流（每项类型安全 Flow + setter）----
    val themeKind: Flow<ThemeKind> = prefs().get(Keys.themeKind, ThemeKind.LUMEN.name).map { runCatching { ThemeKind.valueOf(it) }.getOrDefault(ThemeKind.LUMEN) }
    val darkMode: Flow<String> = prefs().get(Keys.darkMode, "system")
    val accent: Flow<Int> = prefs().get(Keys.accent, 0)                       // 6 色板索引
    val animLevel: Flow<AnimLevel> = prefs().get(Keys.animLevel, AnimLevel.ON.name).map { runCatching { AnimLevel.valueOf(it) }.getOrDefault(AnimLevel.ON) }
    val maskCodes: Flow<Boolean> = prefs().get(Keys.maskCodes, true)          // §5.3 默认 true
    val revealOnTap: Flow<Boolean> = prefs().get(Keys.revealOnTap, false)
    val autoCopy: Flow<Boolean> = prefs().get(Keys.autoCopy, true)
    val clipboardTimeout: Flow<Int> = prefs().get(Keys.clipboardTimeout, 60)  // 30/60/120/0关
    val flagSecureEnabled: Flow<Boolean> = prefs().get(Keys.flagSecureEnabled, true)
    val pinMode: Flow<String> = prefs().get(Keys.pinMode, "reset")            // reset|mnemonic
    val decoyEnabled: Flow<Boolean> = prefs().get(Keys.decoyEnabled, false)
    val perAccountLockDefault: Flow<Boolean> = prefs().get(Keys.perAccountLockDefault, false)
    val langOverride: Flow<String> = prefs().get(Keys.langOverride, "")       // ""=跟随系统
    val widgetMode: Flow<WidgetMode> = prefs().get(Keys.widgetMode, WidgetMode.PLAIN.name).map { runCatching { WidgetMode.valueOf(it) }.getOrDefault(WidgetMode.PLAIN) }
    val biometricEnabled: Flow<Boolean> = prefs().get(Keys.biometricEnabled, false)
    val wizardDone: Flow<Boolean> = prefs().get(Keys.wizardDone, false)

    fun prefs(): Flow<Preferences> = context.settingsStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    suspend fun setThemeKind(v: ThemeKind) = context.settingsStore.edit { it[Keys.themeKind] = v.name }
    suspend fun setDarkMode(v: String) = context.settingsStore.edit { it[Keys.darkMode] = v }
    suspend fun setAccent(v: Int) = context.settingsStore.edit { it[Keys.accent] = v }
    suspend fun setAnimLevel(v: AnimLevel) = context.settingsStore.edit { it[Keys.animLevel] = v.name }
    suspend fun setMaskCodes(v: Boolean) = context.settingsStore.edit { it[Keys.maskCodes] = v }
    suspend fun setRevealOnTap(v: Boolean) = context.settingsStore.edit { it[Keys.revealOnTap] = v }
    suspend fun setAutoCopy(v: Boolean) = context.settingsStore.edit { it[Keys.autoCopy] = v }
    suspend fun setClipboardTimeout(v: Int) = context.settingsStore.edit { it[Keys.clipboardTimeout] = v }
    suspend fun setFlagSecure(v: Boolean) = context.settingsStore.edit { it[Keys.flagSecureEnabled] = v }
    suspend fun setPinMode(v: String) = context.settingsStore.edit { it[Keys.pinMode] = v }
    suspend fun setDecoyEnabled(v: Boolean) = context.settingsStore.edit { it[Keys.decoyEnabled] = v }
    suspend fun setPerAccountLockDefault(v: Boolean) = context.settingsStore.edit { it[Keys.perAccountLockDefault] = v }
    suspend fun setLangOverride(v: String) = context.settingsStore.edit { it[Keys.langOverride] = v }
    suspend fun setWidgetMode(v: WidgetMode) = context.settingsStore.edit { it[Keys.widgetMode] = v.name }
    suspend fun setBiometricEnabled(v: Boolean) = context.settingsStore.edit { it[Keys.biometricEnabled] = v }
    suspend fun setWizardDone(v: Boolean) = context.settingsStore.edit { it[Keys.wizardDone] = v }

    // ---- pin store（§5.2：真/假 PIN PBKDF2 哈希 + 失败计数同步落盘）----
    fun pinPrefs(): Flow<Preferences> = context.pinStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    /** ⚠️ §13-6：edit{} 里对类字段无 smart cast——先落非空局部变量再双写。 */
    suspend fun writePinHashes(realHash: String, realSalt: String, fakeHash: String?, fakeSalt: String?) {
        val rh = realHash; val rs = realSalt
        context.pinStore.edit { p ->
            p[Keys.realPin] = rh
            p[Keys.pinSaltReal] = rs
            if (fakeHash != null && fakeSalt != null) {
                val fh = fakeHash; val fs = fakeSalt
                p[Keys.fakePin] = fh
                p[Keys.pinSaltFake] = fs
            } else {
                p.remove(Keys.fakePin)
                p.remove(Keys.pinSaltFake)
            }
        }
    }

    suspend fun recordFailureSync(count: Int, cooldownUntil: Long) {
        val c = count; val u = cooldownUntil
        context.pinStore.edit { p ->
            p[Keys.failCount] = c
            p[Keys.cooldownUntil] = u
        }
    }

    suspend fun clearFailures() {
        context.pinStore.edit { p ->
            p.remove(Keys.failCount)
            p.remove(Keys.cooldownUntil)
        }
    }

    // ---- lock store（GlobalLock 冷启动也锁）----
    fun lockPrefs(): Flow<Preferences> = context.lockStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val locked: Flow<Boolean> = lockPrefs().get(Keys.locked, true)

    suspend fun setLocked(v: Boolean) {
        val x = v
        context.lockStore.edit { it[Keys.locked] = x }
    }
}
