package com.lrxstudio.forgeauth.ui.screens.cloud

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.collectAsState
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.core.SyncConflict
import com.lrxstudio.forgeauth.data.cloud.CloudDI
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.CardSurface
import com.lrxstudio.forgeauth.ui.theme.Tokens
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 云服务页（§7.3-8 / §9.3）：开关、登录态、手动推送/拉取（冲突弹确认）、反馈提交。
 * push/pull 的 v1 恒为本机密文 base64 —— 端到端红线在 VM→repo.currentDek() 一侧保证。
 */
@Composable
fun CloudScreen(vm: ForgeViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val enabled by CloudDI.prefs.cloudEnabled.collectAsState(false)
    val session by CloudDI.prefs.session.collectAsState(null)
    var showAuth by remember { mutableStateOf(false) }
    var forcePull by remember { mutableStateOf<Long?>(null) }
    var feedbackCat by remember { mutableStateOf("bug") }
    var feedbackText by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(Tokens.s4), verticalArrangement = Arrangement.spacedBy(Tokens.s3)) {
        Text(stringResource(R.string.cloud_title), fontSize = Tokens.fontHeadline)
        if (!CloudDI.enabled) {
            CardSurface(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cloud_disabled_hint), fontSize = Tokens.fontBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.cloud_enable), Modifier.weight(1f))
            Switch(checked = enabled, enabled = CloudDI.enabled,
                onCheckedChange = { v -> scope.launch { CloudDI.prefs.setEnabled(v) } })
        }
        Text(if (session != null) stringResource(R.string.cloud_signed_in_as) else stringResource(R.string.cloud_signed_out),
            fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (session == null) Button(enabled = CloudDI.enabled, onClick = { showAuth = true }) {
            Text(stringResource(R.string.cloud_signin))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s3)) {
            Button(enabled = CloudDI.enabled && session != null, onClick = {
                scope.launch {
                    val data = vm.repoLoad() ?: return@launch
                    val cipher = vm.encryptForCloud(data)   // vault.json 原文 base64
                    val out = CloudDI.sync.push(cipher, data.updatedAt)
                    toast(ctx, if (out.ok) R.string.cloud_pushed else R.string.cloud_failed)
                }
            }) { Text(stringResource(R.string.cloud_push)) }
            Button(enabled = CloudDI.enabled && session != null, onClick = {
                scope.launch {
                    val out = CloudDI.sync.pull()
                    if (!out.ok) { toast(ctx, R.string.cloud_failed); return@launch }
                    val local = vm.repoLoad()?.updatedAt ?: 0L
                    when {
                        out.cloudUpdatedAt > local -> applyPull(out.cloudCipherBase64, vm) { toast(ctx, R.string.cloud_pulled) }
                        forcePull == null && out.cloudUpdatedAt in 1..local -> forcePull = out.cloudUpdatedAt  // 旧数据：弹 force 确认
                        else -> toast(ctx, R.string.cloud_local_newer)
                    }
                }
            }) { Text(stringResource(R.string.cloud_pull)) }
        }
        if (forcePull != null) {
            CardSurface(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(Tokens.s2)) {
                    Text(stringResource(R.string.cloud_stale_warn), color = MaterialTheme.colorScheme.error)
                    Button(onClick = {
                        forcePull?.let { /* 强制下载同 pull 路径 */ }
                        scope.launch {
                            val out = CloudDI.sync.pull()
                            out.cloudCipherBase64?.let { applyPull(it, vm) { toast(ctx, R.string.cloud_pulled) } }
                        }
                        forcePull = null
                    }) { Text(stringResource(R.string.wire_confirm)) }
                }
            }
        }

        // 反馈（POST feedbacks，category 稳定键）
        Text(stringResource(R.string.feedback_title), fontSize = Tokens.fontSubtitle)
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s2)) {
            listOf("bug", "idea", "other").forEach { c ->
                val sel = c == feedbackCat
                if (sel) Button({ feedbackCat = c }) { Text(c) }
                else androidx.compose.material3.OutlinedButton({ feedbackCat = c }) { Text(c) }
            }
        }
        androidx.compose.material3.OutlinedTextField(feedbackText,
            { if (it.length <= 4000) feedbackText = it },
            label = { Text(stringResource(R.string.feedback_hint)) })
        Button(enabled = CloudDI.enabled && feedbackText.isNotBlank(), onClick = {
            scope.launch {
                val ok = CloudDI.http.post("/rest/v1/feedbacks",
                    org.json.JSONArray().put(org.json.JSONObject()
                        .put("content", feedbackText).put("category", feedbackCat)).toString()).status in 200..299
                toast(ctx, if (ok) R.string.feedback_sent else R.string.cloud_failed)
                if (ok) feedbackText = ""
            }
        }) { Text(stringResource(R.string.feedback_send)) }
    }

    if (showAuth) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showAuth = false },
            title = { Text(stringResource(R.string.cloud_signin)) },
            text = { CloudAuthSheet(onDone = { showAuth = false }) },
            confirmButton = {},
        )
    }
}

private suspend fun applyPull(b64: String?, vm: ForgeViewModel, done: () -> Unit) {
    if (b64 != null && vm.applyCloudCipher(b64)) done()
}

private fun toast(ctx: android.content.Context, res: Int) =
    Toast.makeText(ctx, res, Toast.LENGTH_SHORT).show()
