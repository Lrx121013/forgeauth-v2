package com.lrxstudio.forgeauth.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.BarChart
import com.lrxstudio.forgeauth.ui.theme.Tokens
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lrxstudio.forgeauth.ui.screens.add.AddScreen
import com.lrxstudio.forgeauth.ui.screens.cloud.CloudScreen
import com.lrxstudio.forgeauth.ui.screens.home.HomeScreen
import com.lrxstudio.forgeauth.ui.screens.lock.LockScreen
import com.lrxstudio.forgeauth.ui.screens.recycle.RecycleScreen
import com.lrxstudio.forgeauth.ui.screens.settings.SettingsScreen
import com.lrxstudio.forgeauth.ui.screens.stats.StatsScreen
import com.lrxstudio.forgeauth.ui.screens.wizard.WizardScreen
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel

/**
 * 导航图（§2.2）：lock → wizard → home → {add, settings, recycle, stats, cloud}。
 * 锁态/向导态由快照流驱动自动跳转；扫码页为外部 Activity，回调走参数。
 */
object Routes {
    const val LOCK = "lock"; const val WIZARD = "wizard"; const val HOME = "home"
    const val ADD = "add"; const val SETTINGS = "settings"; const val RECYCLE = "recycle"
    const val STATS = "stats"; const val CLOUD = "cloud"
}

@Composable
fun ForgeNavHost(
    vm: ForgeViewModel,
    prefilledUri: String? = null,
    biometricAvailable: Boolean = false,
    onBiometric: () -> Unit = {},
    onScan: () -> Unit = {},
    onImportFlow: () -> Unit = {},
    onExportEncrypted: () -> Unit = {},
    onExportPlain: () -> Unit = {},
    onExportUris: () -> Unit = {},
    onMnemonic: () -> Unit = {},
    onReset: () -> Unit = {},
    onChangePin: () -> Unit = {},
    onAccountBiometric: (com.lrxstudio.forgeauth.core.OtpAccount) -> Unit = {},
    // 主题直通参数（VM 外由 MainActivity collect）
    themeKind: com.lrxstudio.forgeauth.data.ThemeKind = com.lrxstudio.forgeauth.data.ThemeKind.LUMEN,
    darkMode: String = "system", accent: Int = 1, animIdx: Int = 0, langIdx: Int = 0,
    onTheme: (com.lrxstudio.forgeauth.data.ThemeKind) -> Unit = {},
    onDark: (String) -> Unit = {}, onAccent: (Int) -> Unit = {},
    onAnim: (Int) -> Unit = {}, onLang: (Int) -> Unit = {},
) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val nav = rememberNavController()

    // 全局相位路由：锁定 > 未完成向导 > 主页
    LaunchedEffect(snap.locked, snap.settings.wizardDone) {
        when {
            snap.locked -> nav.navigate(Routes.LOCK) { popUpTo(0) }
            !snap.settings.wizardDone -> nav.navigate(Routes.WIZARD) { popUpTo(0) }
            else -> nav.navigate(Routes.HOME) { popUpTo(0) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = nav, startDestination = Routes.LOCK) {
            composable(Routes.LOCK) {
                LockScreen(vm, onBiometric, biometricAvailable)
            }
            composable(Routes.WIZARD) {
                WizardScreen(vm, onDone = { nav.navigate(Routes.HOME) }, onImportFlow = onImportFlow)
            }
            composable(Routes.HOME) {
                HomeScreen(
                    vm = vm,
                    onScan = onScan,
                    onManualAdd = { nav.navigate(Routes.ADD) },
                    onOpenAccount = { a -> ctx.let { c -> vm.copyCode(c, a) } },
                    onRecycleBin = { nav.navigate(Routes.RECYCLE) },
                    onBiometricForAccount = onAccountBiometric,
                )
            }
            composable(Routes.ADD) { AddScreen(vm, prefilledUri, onDone = { nav.popBackStack() }, onScan = onScan) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm = vm, themeKind = themeKind, darkMode = darkMode, accent = accent,
                    animIdx = animIdx, langIdx = langIdx,
                    onTheme = onTheme, onDark = onDark, onAccent = onAccent, onAnim = onAnim, onLang = onLang,
                    onBackupExport = { enc -> if (enc) onExportEncrypted() else onExportPlain() },
                    onBackupImport = onImportFlow, onUriExport = onExportUris,
                    onCloud = { nav.navigate(Routes.CLOUD) },
                    onMnemonic = onMnemonic, onReset = onReset, onPinChange = onChangePin,
                )
            }
            composable(Routes.RECYCLE) { RecycleScreen(vm) }
            composable(Routes.STATS) { StatsScreen(vm) }
            composable(Routes.CLOUD) { CloudScreen(vm) }
        }
        // 右上悬浮入口：设置 / 统计（伪装视图同样可见，内容由 SettingsFilter 精简）
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(Tokens.s2),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Tokens.s1),
        ) {
            androidx.compose.material3.IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Settings,
                    stringResource(com.lrxstudio.forgeauth.R.string.settings_title))
            }
            androidx.compose.material3.IconButton(onClick = { nav.navigate(Routes.STATS) }) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.BarChart,
                    stringResource(com.lrxstudio.forgeauth.R.string.stats_title))
            }
        }
    }
}



