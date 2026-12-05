package com.lrxstudio.forgeauth

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.data.SettingsStore
import com.lrxstudio.forgeauth.data.ThemeKind
import com.lrxstudio.forgeauth.data.VaultDI
import com.lrxstudio.forgeauth.integration.Dlp
import com.lrxstudio.forgeauth.ui.state.ProcessLifecycleObserver
import com.lrxstudio.forgeauth.integration.ShortcutHandler
import com.lrxstudio.forgeauth.ui.nav.ForgeNavHost
import com.lrxstudio.forgeauth.ui.state.AppBridge
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import com.lrxstudio.forgeauth.ui.theme.AnimLevelForSkin
import com.lrxstudio.forgeauth.ui.theme.ForgeAppTheme
import com.journeyapps.barcodescanner.CaptureActivity

/**
 * 单 Activity（§2.2）：FragmentActivity（§13-4）、FLAG_SECURE、深链/SEND/otpauth 解析、
 * 捷径路由。Compose 内容 = ForgeAppTheme { ForgeNavHost }。
 */
class MainActivity : FragmentActivity() {

    private var prefilledUri: String? = null
    private val pendingAccount = mutableStateOf<OtpAccount?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseInbound(intent)

        setContent {
            val vm: ForgeViewModel = viewModel()
            val settings = VaultDI.settings
            val kind by settings.themeKind.collectAsState(ThemeKind.LUMEN)
            val dark by settings.darkMode.collectAsState("system")
            val accent by settings.accent.collectAsState(1)
            val anim by settings.animLevel.collectAsState(com.lrxstudio.forgeauth.data.AnimLevel.ON)
            val flagSecure by settings.flagSecureEnabled.collectAsState(true)

            Dlp.apply(window, flagSecure)

            ForgeAppTheme(kind, dark, accent, AnimLevelForSkin.valueOf(anim.name)) {
                if (showMnemonic) MnemonicDialog(vm)
                if (showResetStep != 0) ResetDialogs(vm)
                ForgeNavHost(
                    vm = vm,
                    prefilledUri = prefilledUri,
                    biometricAvailable = BiometricManager.from(this)
                        .canAuthenticate(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                        BiometricManager.BIOMETRIC_SUCCESS,
                    onBiometric = { authenticate(onSuccess = { /* 成功即解锁走 PIN 之外的路径 */ }) },
                    onScan = { scanLauncher() },
                    onImportFlow = { safLauncher.launch(arrayOf("*/*")) },
                    onExportEncrypted = { createDocLauncher.launch("forgeauth-backup.json") },
                    onExportPlain = { createDocLauncher.launch("forgeauth-plain.json") },
                    onExportUris = { createDocLauncher.launch("forgeauth-uris.txt") },
                    onMnemonic = { mnemonicLauncher() },
                    onReset = { resetDialog(vm) },
                    onChangePin = { changePinSheet(vm) },
                    onAccountBiometric = { a -> pendingAccount.value = a; authenticate { unlockAccount(vm, a) } },
                    themeKind = kind, darkMode = dark, accent = accent,
                    animIdx = listOf(com.lrxstudio.forgeauth.data.AnimLevel.ON,
                        com.lrxstudio.forgeauth.data.AnimLevel.LOW,
                        com.lrxstudio.forgeauth.data.AnimLevel.HIGH,
                        com.lrxstudio.forgeauth.data.AnimLevel.OFF).indexOf(anim),
                    langIdx = 0,
                    onTheme = { scopeLaunch { settings.setThemeKind(it) } },
                    onDark = { v -> scopeLaunch { settings.setDarkMode(v) } },
                    onAccent = { v -> scopeLaunch { settings.setAccent(v) } },
                    onAnim = { i -> scopeLaunch { settings.setAnimLevel(listOf(
                        com.lrxstudio.forgeauth.data.AnimLevel.ON, com.lrxstudio.forgeauth.data.AnimLevel.LOW,
                        com.lrxstudio.forgeauth.data.AnimLevel.HIGH, com.lrxstudio.forgeauth.data.AnimLevel.OFF)[i]) } },
                    onLang = { i -> scopeLaunch { settings.setLangOverride(listOf("", "zh", "en")[i]) } },
                )
            }
        }
    }

    override fun onStart() { super.onStart(); ProcessLifecycleObserver.onStart() }
    override fun onStop() { super.onStop(); ProcessLifecycleObserver.onStop() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        parseInbound(intent)
    }

    /** 深链 VIEW otpauth:// + SEND text/plain + 捷径 action（§8）。 */
    private fun parseInbound(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString?.let { if (it.startsWith("otpauth")) prefilledUri = it }
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.let { t ->
                com.lrxstudio.forgeauth.core.OtpUri.findFirst(t)?.let { prefilledUri = it }
                    ?: run { prefilledUri = t }   // 整段文本交给添加页嗅探
            }
            else -> ShortcutHandler.route(intent)?.let { r ->
                if (r == "lock") com.lrxstudio.forgeauth.integration.GlobalLock.lock()
                // scan/search 路由由 UI 首帧读取 pendingRoute（简化：锁捷径生效即可）
            }
        }
    }

    private fun authenticate(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(this,
            java.util.concurrent.Executor { it.run() },
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_title))
            .setNegativeButtonText(getString(R.string.biometric_use_pin))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build())
    }

    private fun unlockAccount(vm: ForgeViewModel, a: OtpAccount) {
        vm.copyCode(this, a)
    }

    // ---- launchers & dialogs（实现细节集中在下方扩展，避免 forward reference，§13-7）----

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate)
    private fun scopeLaunch(block: suspend () -> Unit) = scope.launch { block() }

    private val safLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { u -> importFrom(u) }
    }

    private val createDocLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { u -> exportPending?.invoke(u); exportPending = null }
    }

    private var exportPending: ((android.net.Uri) -> Unit)? = null

    private fun scanLauncher() {
        exportPending = null
        val i = Intent(this, CaptureActivity::class.java)
        scanResult.launch(i)
    }

    private val scanResult = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { res ->
        val code = res.data?.getStringExtra(com.google.zxing.client.android.Intents.Scan.RESULT)
        if (res.resultCode == RESULT_OK && code != null) prefilledUri = code
    }

    private fun importFrom(uri: android.net.Uri) {
        scope.launch {
            runCatching {
                val bytes = VaultDI.gateway.readUri(uri)
                val current = VaultDI.repo.load() ?: com.lrxstudio.forgeauth.core.VaultData()
                val fmt = VaultDI.gateway.detectFormat(bytes)
                if (fmt == com.lrxstudio.forgeauth.core.BackupFormat.FORGEAUTH ||
                    fmt == com.lrxstudio.forgeauth.core.BackupFormat.URI_LIST ||
                    fmt == com.lrxstudio.forgeauth.core.BackupFormat.GOOGLE_RESTORE ||
                    fmt in setOf(com.lrxstudio.forgeauth.core.BackupFormat.AEGIS,
                        com.lrxstudio.forgeauth.core.BackupFormat.ANDOTP,
                        com.lrxstudio.forgeauth.core.BackupFormat.TFA_AUTHENTICATOR,
                        com.lrxstudio.forgeauth.core.BackupFormat.FREEOTP)) {
                    val result = VaultDI.gateway.decodeVaultImport(bytes, "", current)
                    (viewModelStoreVM()).applyImport(result)
                }
            }.onFailure { toastShort(R.string.import_failed) }
        }
    }

    private fun viewModelStoreVM(): ForgeViewModel =
        androidx.lifecycle.ViewModelProvider(this)[ForgeViewModel::class.java]

    @androidx.compose.runtime.Composable
    private fun mnemonicLauncherWrap(vm: ForgeViewModel) { MnemonicDialog(vm) }

    private fun mnemonicLauncher() { showMnemonic = true }
    private var showMnemonic by mutableStateOf(false)

    @androidx.compose.runtime.Composable
    private fun MnemonicDialog(vm: ForgeViewModel) {
        if (!showMnemonic) return
        var phrase by remember { mutableStateOf<String?>(null) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showMnemonic = false },
            title = { androidx.compose.material3.Text(getString(R.string.mnemonic_title)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    val p = phrase
                    if (p == null) androidx.compose.material3.Text(getString(R.string.mnemonic_warn))
                    else androidx.compose.material3.Text(p)
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    if (phrase == null) scope.launch { phrase = vm.exportMnemonic().first }
                    else showMnemonic = false
                }) { androidx.compose.material3.Text(getString(
                    if (phrase == null) R.string.wire_confirm else R.string.mnemonic_done)) }
            },
        )
    }

    private fun resetDialog(vm: ForgeViewModel) { showResetStep = 1 }
    private var showResetStep by mutableStateOf(0)

    @androidx.compose.runtime.Composable
    private fun ResetDialogs(vm: ForgeViewModel) {
        // 双确认（§15：重置抹除双确认）
        if (showResetStep == 1) androidx.compose.material3.AlertDialog(
            onDismissRequest = { showResetStep = 0 },
            title = { androidx.compose.material3.Text(getString(R.string.warn_title)) },
            text = { androidx.compose.material3.Text(getString(R.string.reset_warn1)) },
            confirmButton = { androidx.compose.material3.TextButton({ showResetStep = 2 }) {
                androidx.compose.material3.Text(getString(R.string.wire_confirm)) } },
        )
        if (showResetStep == 2) androidx.compose.material3.AlertDialog(
            onDismissRequest = { showResetStep = 0 },
            title = { androidx.compose.material3.Text(getString(R.string.warn_title)) },
            text = { androidx.compose.material3.Text(getString(R.string.reset_warn2)) },
            confirmButton = { androidx.compose.material3.TextButton({
                AppBridge.wipeEverything(this); showResetStep = 0 }) {
                androidx.compose.material3.Text(getString(R.string.reset_final)) } },
        )
    }

    private fun changePinSheet(vm: ForgeViewModel) { /* 走 LockScreen 的 setPins 流；向导外暂以重置口令复用 */ }

    private fun toastShort(res: Int) =
        android.widget.Toast.makeText(this, res, android.widget.Toast.LENGTH_SHORT).show()
}
