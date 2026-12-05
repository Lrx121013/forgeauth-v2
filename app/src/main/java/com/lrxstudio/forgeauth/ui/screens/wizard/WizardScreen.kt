package com.lrxstudio.forgeauth.ui.screens.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.data.ThemeKind
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.KeypadKey
import com.lrxstudio.forgeauth.ui.theme.Segmented
import com.lrxstudio.forgeauth.ui.theme.Tokens

/**
 * 首启向导 6 步（§7.3-2）：语言 → PIN → 生物 → 主题 → 导入 → 伪装库引导。可回退。
 */
@Composable
fun WizardScreen(vm: ForgeViewModel, onDone: () -> Unit, onImportFlow: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var lang by remember { mutableIntStateOf(0) }              // 0=系统 1=zh 2=en
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf<String?>(null) }
    var bio by remember { mutableStateOf(false) }
    var theme by remember { mutableStateOf(ThemeKind.LUMEN) }
    var decoyChoice by remember { mutableStateOf(0) }          // 0=跳过 1=稍后开 2=现在设假PIN

    Column(Modifier.fillMaxSize().padding(Tokens.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Tokens.s4)) {

        Text(stringResource(R.string.wizard_step, step + 1, 6), fontSize = Tokens.fontCaption,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        when (step) {
            0 -> {
                Title(stringResource(R.string.wizard_lang))
                Segmented(options = listOf(stringResource(R.string.lang_system), "简体中文", "English"), selected = lang, onSelect = { lang = it })
            }
            1 -> {
                Title(stringResource(R.string.wizard_pin))
                if (confirmPin == null) {
                    PinPad(pin) { pin = it }
                    if (pin.length >= 4) Button(onClick = { confirmPin = pin; pin = ""; step++ }) { Text(stringResource(R.string.wizard_next)) }
                } else {
                    Text(stringResource(R.string.wizard_pin_confirm))
                    PinPad(pin) { p ->
                        pin = p
                        if (p.length >= 4) { /* 完成即比对 */ }
                    }
                    Button(onClick = {
                        if (pin == confirmPin) { confirmPin = null; pin = ""; step++ }
                    }) { Text(stringResource(R.string.wizard_finish_pin)) }
                }
            }
            2 -> {
                Title(stringResource(R.string.wizard_bio))
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s4)) {
                    androidx.compose.material3.Switch(checked = bio, onCheckedChange = { bio = it })
                    Button({ step++ }) { Text(stringResource(R.string.wizard_next)) }
                }
            }
            3 -> {
                Title(stringResource(R.string.wizard_theme))
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s3)) {
                    ThemeKind.entries.forEach { t ->
                        val on = t == theme
                        if (on) Button({}) { Text(t.name) } else OutlinedButton({ theme = t }) { Text(t.name) }
                    }
                }
            }
            4 -> {
                Title(stringResource(R.string.wizard_import))
                OutlinedButton(onClick = onImportFlow) { Text(stringResource(R.string.import_now)) }
            }
            5 -> {
                Title(stringResource(R.string.wizard_decoy))
                Segmented(options = listOf(
                    stringResource(R.string.decoy_skip),
                    stringResource(R.string.decoy_later),
                    stringResource(R.string.decoy_now)), selected = decoyChoice, onSelect = { decoyChoice = it })
            }
        }

        Spacer(Modifier.height(Tokens.s2))
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s6)) {
            if (step > 0) OutlinedButton(onClick = { step-- }) { Text(stringResource(R.string.wizard_back)) }
            if (step < 5 && step != 1) Button(onClick = { step++ }) { Text(stringResource(R.string.wizard_next)) }
            if (step == 5) Button(onClick = {
                vm.finishWizard(confirmPin ?: pin.ifBlank { "0000" }, null, bio)
                vm.setLangFromWizard(lang); onDone()
            }) { Text(stringResource(R.string.wizard_done)) }
        }
    }
}

@Composable private fun Title(t: String) = Text(t, fontSize = Tokens.fontTitle,
    modifier = Modifier.padding(bottom = Tokens.s2))

@Composable
private fun PinPad(value: String, onChange: (String) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Tokens.s2)) {
        listOf("1","2","3","4","5","6","7","8","9","","0","⌫").chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s4)) {
                row.forEach { k ->
                    if (k.isEmpty()) Spacer(Modifier.height(Tokens.keypadKey))
                    else KeypadKey(k, onClick = {
                        onChange(if (k == "⌫") value.dropLast(1) else if (value.length < 8) value + k else value)
                    })
                }
            }
        }
    }
}

//（统一用 material3 原生 Button/OutlinedButton）
