package com.lrxstudio.forgeauth.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.ui.state.CodeEngine
import com.lrxstudio.forgeauth.ui.theme.CountdownRing
import com.lrxstudio.forgeauth.ui.theme.Tokens
import kotlin.math.ceil

/**
 * 主屏账目行（§7.3-3）：emoji｜label+issuer｜码 32px + 环 20px；行高 64。
 * 点按行为 = 显形/复制按设置；长按 = 多选。requireUnlock 的账目先走生物验证回调。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountRow(
    account: OtpAccount,
    snap: CodeEngine.Snapshot?,
    maskedGlobal: Boolean,
    revealOnTap: Boolean,
    autoCopy: Boolean,
    selected: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var revealed by remember(account.id) { mutableStateOf(false) }
    val showMasked = maskedGlobal && !revealed
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Tokens.rowHeight)
            .combinedClickable(onClick = {
                if (revealOnTap && showMasked) revealed = true else { revealed = false; onTap() }
            }, onLongClick = onLongPress)
            .then(if (selected) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) else Modifier)
            .padding(horizontal = Tokens.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(account.icon, fontSize = Tokens.fontHeadline)
        Spacer(Modifier.width(Tokens.s3))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(account.label, fontSize = Tokens.fontSubtitle,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                if (account.issuer.isNotBlank())
                    Text(account.issuer, fontSize = Tokens.fontBody,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (account.pinned) Text("📌", fontSize = Tokens.fontCaption)
            Spacer(Modifier.width(Tokens.s2))
            val code = snap?.code.orEmpty().ifBlank { "——————" }
            com.lrxstudio.forgeauth.ui.theme.CodeText(code, masked = showMasked)
            if (account.type == com.lrxstudio.forgeauth.core.OtpType.HOTP) {
                TextButtonSmall(stringResource(R.string.hotp_step)) { onTap() }
            } else if (snap != null && account.period in 10..120) {
                CountdownRing(fraction = ceil(snap.remaining.toFloat() / account.period))
            }
        }
    }
}

@Composable
private fun TextButtonSmall(text: String, onClick: () -> Unit) {
    Box(Modifier.width(Tokens.touchMin).height(Tokens.touchMin)
        .combinedClickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text("+1", fontSize = Tokens.fontBody, color = MaterialTheme.colorScheme.primary)
    }
}
