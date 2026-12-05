package com.lrxstudio.forgeauth.ui.screens.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.core.Accounts
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.core.OtpAlgorithm
import com.lrxstudio.forgeauth.core.OtpType
import com.lrxstudio.forgeauth.core.OtpUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lrxstudio.forgeauth.core.TemplateConfig
import com.lrxstudio.forgeauth.core.TemplateKind
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.Segmented
import com.lrxstudio.forgeauth.ui.theme.Tokens

/**
 * 添加页（§7.3-4）：扫码入口由外层（CaptureActivity）负责；本页 = 手输表单。
 * 非法 Base32/URI → 行内红字不提交；粘贴 otpauth 自动识别（findFirst）。
 */
@Composable
fun AddScreen(
    vm: ForgeViewModel,
    prefilledUri: String? = null,
    onDone: () -> Unit,
    onScan: () -> Unit,
) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var label by remember { mutableStateOf("") }
    var issuer by remember { mutableStateOf("") }
    var secret by remember(prefilledUri) { mutableStateOf("") }
    var typeIdx by remember { mutableIntStateOf(0) }
    var digits by remember { mutableStateOf("6") }
    var period by remember { mutableStateOf("30") }
    var advanced by remember { mutableStateOf(false) }
    var algIdx by remember { mutableIntStateOf(0) }
    var icon by remember { mutableStateOf("🔑") }
    var colorHex by remember { mutableStateOf("") }
    var requireUnlock by remember { mutableStateOf(snap.settings.perAccountLockDefault) }
    var decoyVisible by remember { mutableStateOf(false) }
    // TEMPLATE 编辑器
    var tplKind by remember { mutableIntStateOf(0) }
    var tplPattern by remember { mutableStateOf("{code}") }
    var tplMd5Input by remember { mutableStateOf("{secret}{code}") }
    var tplOutLen by remember { mutableStateOf("6") }

    // URI 粘贴自动填充
    LaunchedEffect(secret) {
        OtpUri.findFirst(secret)?.let { u ->
            runCatching { OtpUri.parse(u) }.onSuccess { p ->
                label = p.label; issuer = p.issuer; secret = p.secret
                typeIdx = when (p.type) { OtpType.TOTP -> 0; OtpType.HOTP -> 1; OtpType.STEAM -> 2; else -> 3 }
                digits = p.digits.toString(); period = p.period.toString()
                algIdx = when (p.algorithm) { OtpAlgorithm.SHA1 -> 0; OtpAlgorithm.SHA256 -> 1; else -> 2 }
            }
        }
    }

    val types = listOf(OtpType.TOTP, OtpType.HOTP, OtpType.STEAM, OtpType.TEMPLATE)
    val type = types[typeIdx]
    val errors = Accounts.validate(label, secret, type, digits.toIntOrNull() ?: 6,
        period.toIntOrNull() ?: 30, if (type == OtpType.TEMPLATE) TemplateConfig(TemplateKind.entries[tplKind]) else null)

    Column(Modifier.fillMaxSize().padding(Tokens.s4).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Tokens.s3)) {

        Text(stringResource(R.string.add_title), fontSize = Tokens.fontTitle)
        Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_scan_btn))
        }
        OutlinedTextField(label, { label = it }, label = { Text(stringResource(R.string.field_label)) }, singleLine = true)
        OutlinedTextField(issuer, { issuer = it }, label = { Text(stringResource(R.string.field_issuer)) }, singleLine = true)
        OutlinedTextField(secret, { secret = it }, label = { Text(stringResource(R.string.field_secret)) },
            isError = errors.any { e -> e.startsWith("err_secret") || e.contains("illegal") },
            singleLine = true)
        Segmented(options = listOf(stringResource(R.string.type_totp),stringResource(R.string.type_hotp),stringResource(R.string.type_steam),stringResource(R.string.type_template)), selected = typeIdx, onSelect = { typeIdx = it })

        if (type != OtpType.STEAM) {
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.s3)) {
                OutlinedTextField(digits, { digits = it.filter(Char::isDigit).take(1).ifEmpty { "6" } },
                    label = { Text(stringResource(R.string.field_digits)) }, modifier = Modifier.weight(1f))
                OutlinedTextField(period, { period = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.field_period)) }, modifier = Modifier.weight(1f))
            }
        } else {
            Text(stringResource(R.string.steam_fixed_note), fontSize = Tokens.fontCaption,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (type == OtpType.TEMPLATE) {
            Text(stringResource(R.string.template_editor), fontSize = Tokens.fontSubtitle)
            Segmented(options = listOf("URL","TEXT","MD5"), selected = tplKind, onSelect = { tplKind = it })
            if (TemplateKind.entries[tplKind] == TemplateKind.MD5) {
                OutlinedTextField(tplMd5Input, { tplMd5Input = it }, label = { Text(stringResource(R.string.tpl_md5_input)) })
                OutlinedTextField(tplOutLen, { tplOutLen = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.tpl_out_len)) })
            } else {
                OutlinedTextField(tplPattern, { tplPattern = it }, label = { Text(stringResource(R.string.tpl_pattern)) })
            }
        }

        // 高级：算法 + 图标颜色
        Row(Modifier.fillMaxWidth().clickable { advanced = !advanced }) {
            Text(stringResource(R.string.advanced), fontSize = Tokens.fontSubtitle)
        }
        if (advanced) {
            Segmented(options = listOf("SHA1","SHA256","SHA512"), selected = algIdx, onSelect = { algIdx = it })
            OutlinedTextField(icon, { icon = it.take(4) }, label = { Text(stringResource(R.string.field_icon)) })
            OutlinedTextField(colorHex, { colorHex = it.take(7) }, label = { Text(stringResource(R.string.field_color)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = requireUnlock, onCheckedChange = { requireUnlock = it })
            Text(stringResource(R.string.field_require_unlock))
            Spacer(Modifier.width(Tokens.s4))
            Checkbox(checked = decoyVisible, onCheckedChange = { decoyVisible = it })
            Text(stringResource(R.string.field_decoy_visible))
        }

        // 行内红字（每 key → 资源文案；含字符与位置的原始错误直接展示）
        errors.forEach { e ->
            val text = when (e) {
                "err_label_empty" -> stringResource(R.string.err_label_empty)
                "err_secret_empty" -> stringResource(R.string.err_secret_empty)
                "err_secret_invalid" -> stringResource(R.string.err_secret_invalid)
                "err_digits_range" -> stringResource(R.string.err_digits_range)
                "err_period_range" -> stringResource(R.string.err_period_range)
                "err_template_missing" -> stringResource(R.string.err_template_missing)
                else -> e    // Base32 非法字符消息自带字符与位置
            }
            Text(text, fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.error)
        }

        Button(enabled = errors.isEmpty(), onClick = {
            val acc = Accounts.new(
                label = label, secret = secret, issuer = issuer, type = type,
                digits = digits.toIntOrNull() ?: 6, period = period.toIntOrNull() ?: 30,
                algorithm = OtpAlgorithm.entries[algIdx],
                template = if (type == OtpType.TEMPLATE) TemplateConfig(
                    TemplateKind.entries[tplKind],
                    pattern = tplPattern.ifBlank { "{code}" },
                    md5Input = tplMd5Input.ifBlank { "{secret}{code}" },
                    outLength = tplOutLen.toIntOrNull() ?: 6,
                ) else null,
                decoyVisible = decoyVisible, requireUnlock = requireUnlock,
            ).getOrElse { return@Button }
            vm.upsert(acc.copy(icon = icon.ifBlank { acc.icon }, color = colorHex))
            onDone()
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_save)) }
    }
}


