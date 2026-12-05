package com.lrxstudio.forgeauth.ui.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.data.cloud.CloudDI
import com.lrxstudio.forgeauth.data.cloud.GoTrueAuth
import com.lrxstudio.forgeauth.ui.theme.Tokens
import kotlinx.coroutines.launch

/**
 * 云登录面板（§7.3-8）：邮箱发码 → 6 位验证码。未配置时按钮置灰 + 指向教程（§9.3）。
 */
@Composable
fun CloudAuthSheet(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableStateOf(false) }
    val configured = CloudDI.enabled

    Column(Modifier.fillMaxWidth().padding(Tokens.s4), verticalArrangement = Arrangement.spacedBy(Tokens.s3)) {
        Text(stringResource(R.string.cloud_signin), fontSize = Tokens.fontSubtitle)
        if (!configured) Text(stringResource(R.string.cloud_not_configured),
            fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.error)
        OutlinedTextField(email, { email = it }, label = { Text(stringResource(R.string.cloud_email)) },
            singleLine = true, enabled = configured)
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s3)) {
            Button(enabled = configured && email.contains('@'), onClick = {
                scope.launch {
                    status = when (val r = CloudDI.auth.requestOtp(email)) {
                        is GoTrueAuth.Result.Ok -> { sent = true; null }
                        is GoTrueAuth.Result.Err -> r.message   // 错误 key，UI 侧映射文案
                    }
                }
            }) { Text(stringResource(R.string.cloud_send_code)) }
        }
        if (sent) {
            OutlinedTextField(otp, { o -> otp = o.filter(Char::isDigit).take(6) },
                label = { Text(stringResource(R.string.cloud_otp)) }, singleLine = true)
            Button(enabled = otp.length >= 6, onClick = {
                scope.launch {
                    when (val r = CloudDI.auth.verifyEmailOtp(otp)) {
                        is GoTrueAuth.Result.Ok -> onDone()
                        is GoTrueAuth.Result.Err -> status = r.message
                    }
                }
            }) { Text(stringResource(R.string.cloud_verify)) }
        }
        OutlinedButton(onClick = { scope.launch { CloudDI.auth.logout(); onDone() } }) {
            Text(stringResource(R.string.cloud_logout))
        }
        status?.let { key ->
            val text = cloudErrorText(key)
            Text(text, fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun cloudErrorText(key: String): String = when (key) {
    "cloud_unauthorized" -> stringResource(R.string.cloud_err_unauthorized)
    "cloud_rate_limited" -> stringResource(R.string.cloud_err_rate_limited)
    "cloud_server_error" -> stringResource(R.string.cloud_err_server)
    "cloud_no_session" -> stringResource(R.string.cloud_err_nosession)
    "cloud_not_signed_in" -> stringResource(R.string.cloud_err_nosession)
    else -> key
}
