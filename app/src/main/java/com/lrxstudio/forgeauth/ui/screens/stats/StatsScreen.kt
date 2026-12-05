package com.lrxstudio.forgeauth.ui.screens.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.CardSurface
import com.lrxstudio.forgeauth.ui.theme.EmptyState
import com.lrxstudio.forgeauth.ui.theme.Segmented
import com.lrxstudio.forgeauth.ui.theme.Tokens
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.text.DateFormat
import java.util.Date

/** 统计（§7.3-7）：copyCount / lastUsed 两种排序视图。 */
@Composable
fun StatsScreen(vm: ForgeViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var mode by remember { mutableIntStateOf(0) }
    val live = snap.vault.accounts.filter { it.deletedAt == 0L }
    val sorted = when (mode) {
        0 -> live.sortedByDescending { it.copyCount }
        else -> live.sortedByDescending { it.lastUsedAt }
    }
    Column(Modifier.fillMaxSize().padding(Tokens.s4), verticalArrangement = Arrangement.spacedBy(Tokens.s2)) {
        Text(stringResource(R.string.stats_title), fontSize = Tokens.fontTitle)
        Segmented(options = listOf(stringResource(R.string.stats_by_copies), stringResource(R.string.stats_by_recent)),
            selected = mode, onSelect = { mode = it })
        if (live.none { it.copyCount > 0 || it.lastUsedAt > 0 }) {
            EmptyState(stringResource(R.string.stats_empty))
        } else {
            sorted.forEach { a ->
                CardSurface(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(a.icon, fontSize = Tokens.fontHeadline)
                        Column(Modifier.weight(1f).padding(horizontal = Tokens.s3)) {
                            Text(a.label, fontSize = Tokens.fontSubtitle, maxLines = 1)
                            Text(lastUsedText(a), fontSize = Tokens.fontCaption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${a.copyCount}", fontSize = Tokens.fontHeadline,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun lastUsedText(a: OtpAccount): String =
    if (a.lastUsedAt == 0L) stringResource(R.string.stats_never)
    else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(a.lastUsedAt))
