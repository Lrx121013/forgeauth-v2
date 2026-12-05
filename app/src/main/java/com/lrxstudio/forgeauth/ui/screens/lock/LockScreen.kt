package com.lrxstudio.forgeauth.ui.screens.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.core.PinOutcome
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.BiometricButton
import com.lrxstudio.forgeauth.ui.theme.KeypadKey
import com.lrxstudio.forgeauth.ui.theme.Tokens
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 锁屏（§7.3-1）：数字键盘、生物按钮、失败计数与冷却文案、双 PIN 路由。
 * 6 态：默认/空(不适用)/loading(提交中)/错误(PIN 错)/锁定(冷却)/伪装(FAKE 成功→HOME 投影)。
 */
@Composable
fun LockScreen(vm: ForgeViewModel, onBiometric: () -> Unit, biometricAvailable: Boolean) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val wrongMsg = stringResource(R.string.lock_wrong_pin)

    Column(
        Modifier.fillMaxSize().padding(Tokens.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(Tokens.s8))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.lock_title), fontSize = Tokens.fontTitle,
                color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(Tokens.s4))
            // 输入掩码点
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s3)) {
                repeat(6) { i ->
                    Text(if (i < entry.length) "●" else "○",
                        fontSize = Tokens.fontHeadline,
                        color = if (i < entry.length) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
                }
            }
            Spacer(Modifier.height(Tokens.s3))
            when {
                busy -> Text(stringResource(R.string.state_loading), fontSize = Tokens.fontBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                error != null -> Text(error!!, fontSize = Tokens.fontBody,
                    color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                snap.cooldownMs > 0 -> Text(
                    stringResource(R.string.lock_cooldown, snap.cooldownMs / 1000),
                    fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.error)
                snap.failCount > 0 -> Text(
                    stringResource(R.string.lock_fails_hint, snap.failCount),
                    fontSize = Tokens.fontCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 键盘 3×4，键 72×72
        val keys = listOf("1","2","3","4","5","6","7","8","9","","0","⌫")
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.s3)) {
            keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s6)) {
                    row.forEach { k ->
                        when (k) {
                            "" -> Spacer(Modifier.height(Tokens.keypadKey))
                            "⌫" -> KeypadKey(k, onClick = { if (entry.isNotEmpty()) entry = entry.dropLast(1) })
                            else -> KeypadKey(k, onClick = { if (entry.length < 6 && !busy) entry += k })
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Tokens.s8)) {
            if (biometricAvailable) BiometricButton(onClick = onBiometric)
            KeypadKey("↵", onClick = {
                if (entry.length >= 4 && !busy) {
                    busy = true; error = null
                    vm.submitPin(entry) { outcome ->
                        busy = false
                        when (outcome) {
                            PinOutcome.REAL, PinOutcome.FAKE -> entry = ""   // 解锁由快照流驱动切页
                            PinOutcome.WRONG -> {
                                entry = ""
                                error = wrongMsg
                            }
                        }
                    }
                }
            })
        }
        Spacer(Modifier.height(Tokens.s6))
    }
}
