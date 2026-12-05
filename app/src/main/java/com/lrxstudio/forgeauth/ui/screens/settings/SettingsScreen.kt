package com.lrxstudio.forgeauth.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.data.ThemeKind
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.Accents
import com.lrxstudio.forgeauth.ui.theme.CardSurface
import com.lrxstudio.forgeauth.ui.theme.Segmented
import com.lrxstudio.forgeauth.ui.theme.Tokens

/**
 * 设置页（§7.3-5）。伪装视图条目由 SettingsFilter 统一控制（页面不散落 if）。
 */
@Composable
fun SettingsScreen(
    vm: ForgeViewModel,
    themeKind: ThemeKind, darkMode: String, accent: Int, animIdx: Int, langIdx: Int,
    onTheme: (ThemeKind) -> Unit, onDark: (String) -> Unit, onAccent: (Int) -> Unit,
    onAnim: (Int) -> Unit, onLang: (Int) -> Unit,
    onBackupExport: (encrypted: Boolean) -> Unit,
    onBackupImport: () -> Unit,
    onUriExport: () -> Unit,
    onCloud: () -> Unit,
    onMnemonic: () -> Unit,
    onReset: () -> Unit,
    onPinChange: () -> Unit,
) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val fake = snap.fakeView
    var warnFlagSecure by remember { mutableStateOf(false) }
    var warnPlainExport by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Tokens.s4),
        verticalArrangement = Arrangement.spacedBy(Tokens.s3)) {

        Text(stringResource(R.string.settings_title), fontSize = Tokens.fontHeadline)

        if (SettingsSection.APPEARANCE in SettingsFilter.visible(fake)) {
            Section(R.string.sec_appearance) {
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s2)) {
                    ThemeKind.entries.forEach { t ->
                        CardSurface(Modifier.weight(1f).height(Tokens.touchMin).clickable { onTheme(t) }, glow = t == themeKind) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(t.name, fontSize = Tokens.fontBody,
                                    color = if (t == themeKind) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Segmented(
                    options = listOf(stringResource(R.string.dark_system), stringResource(R.string.dark_light), stringResource(R.string.dark_dark)),
                    selected = when (darkMode) { "light" -> 1; "dark" -> 2; else -> 0 },
                    onSelect = { onDark(listOf("system", "light", "dark")[it]) })
                // 6 色强调色板：热区 ≥44，圆点 24
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s2)) {
                    Accents.colors.forEachIndexed { i, c ->
                        Box(Modifier.size(Tokens.touchMin).clickable { onAccent(i) }, contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(24.dp)) {
                                drawCircle(Color(c))
                                if (i == accent) drawCircle(Color.White, style = Stroke(width = 2.dp.toPx()), radius = size.minDimension / 2 + 3.dp.toPx())
                            }
                        }
                    }
                }
                Segmented(
                    options = listOf(stringResource(R.string.anim_on), stringResource(R.string.anim_low), stringResource(R.string.anim_high), stringResource(R.string.anim_off)),
                    selected = animIdx, onSelect = onAnim)
            }
        }

        if (SettingsSection.LANGUAGE in SettingsFilter.visible(fake)) {
            Section(R.string.sec_language) {
                Segmented(options = listOf(stringResource(R.string.lang_system), "简体中文", "English"),
                    selected = langIdx, onSelect = onLang)
            }
        }

        Section(R.string.sec_security) {
            SettingsFilter.securityItems(fake).forEach { item ->
                when (item) {
                    "pin" -> RowItem(stringResource(R.string.set_pin), onPinChange)
                    "biometric" -> SwitchRow(stringResource(R.string.set_biometric), snap.settings.biometricEnabled) { vm.setBiometric(it) }
                    "per_account_default" -> SwitchRow(stringResource(R.string.set_per_account), snap.settings.perAccountLockDefault) { vm.setPerAccountDefault(it) }
                    "clipboard_timeout" -> Segmented(
                        options = listOf("30s", "60s", "120s", stringResource(R.string.clipboard_off)),
                        selected = listOf(30, 60, 120, 0).indexOf(snap.settings.clipboardTimeout).coerceAtLeast(0),
                        onSelect = { vm.setClipboardTimeout(listOf(30, 60, 120, 0)[it]) })
                    "flag_secure" -> SwitchRow(stringResource(R.string.set_flag_secure), true) { want ->
                        if (!want) warnFlagSecure = true
                    }
                    "decoy" -> SwitchRow(stringResource(R.string.set_decoy), snap.settings.decoyEnabled) { vm.setDecoyEnabled(it) }
                    "mnemonic" -> RowItem(stringResource(R.string.set_mnemonic), onMnemonic)
                }
            }
        }

        if (!fake) {
            Section(R.string.sec_backup) {
                RowItem(stringResource(R.string.backup_enc_export)) { onBackupExport(true) }
                RowItem(stringResource(R.string.backup_plain_export)) { warnPlainExport = true }
                RowItem(stringResource(R.string.backup_import), onBackupImport)
                RowItem(stringResource(R.string.backup_uri_export), onUriExport)
                RowItem(stringResource(R.string.cloud_entry), onCloud)
            }
            Section(R.string.sec_danger) {
                RowItem(stringResource(R.string.reset_wipe), onReset)
            }
        }

        Section(R.string.sec_about) {
            Text(stringResource(R.string.about_version, "2.0.0"), fontSize = Tokens.fontBody)
            Text("Lrxstudio · Lrx", fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("MIT License", fontSize = Tokens.fontCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.privacy_pledge), fontSize = Tokens.fontBody,
                modifier = Modifier.padding(top = Tokens.s2))
        }
    }

    if (warnFlagSecure) AlertDialog(
        onDismissRequest = { warnFlagSecure = false },
        title = { Text(stringResource(R.string.warn_title)) },
        text = { Text(stringResource(R.string.warn_flag_secure)) },
        confirmButton = { TextButton(onClick = { vm.setFlagSecure(false); warnFlagSecure = false }) { Text(stringResource(R.string.wire_confirm)) } },
        dismissButton = { TextButton(onClick = { warnFlagSecure = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (warnPlainExport) AlertDialog(
        onDismissRequest = { warnPlainExport = false },
        title = { Text(stringResource(R.string.warn_title)) },
        text = { Text(stringResource(R.string.warn_plain_export)) },
        confirmButton = { TextButton(onClick = { warnPlainExport = false; onBackupExport(false) }) { Text(stringResource(R.string.wire_confirm)) } },
        dismissButton = { TextButton(onClick = { warnPlainExport = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Section(titleRes: Int, content: @Composable () -> Unit) {
    CardSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.s3)) {
            Text(stringResource(titleRes), fontSize = Tokens.fontSubtitle, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun RowItem(text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(Tokens.rowHeight).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = Tokens.fontBody, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(Tokens.rowHeight), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), fontSize = Tokens.fontBody)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
