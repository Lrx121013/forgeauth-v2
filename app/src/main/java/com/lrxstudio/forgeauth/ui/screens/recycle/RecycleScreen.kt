package com.lrxstudio.forgeauth.ui.screens.recycle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.CardSurface
import com.lrxstudio.forgeauth.ui.theme.EmptyState
import com.lrxstudio.forgeauth.ui.theme.Tokens
import java.util.concurrent.TimeUnit

/** 回收站（§7.3-6）：30 天倒计时列表、恢复/彻底删除。伪装视图整页不可达（SettingsFilter 同源）。 */
@Composable
fun RecycleScreen(vm: ForgeViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val trashed = snap.vault.accounts.filter { it.deletedAt != 0L }
        .sortedByDescending { it.deletedAt }
    if (trashed.isEmpty()) {
        EmptyState(stringResource(R.string.recycle_empty))
        return
    }
    Column(Modifier.fillMaxSize().padding(Tokens.s4), verticalArrangement = Arrangement.spacedBy(Tokens.s2)) {
        Text(stringResource(R.string.recycle_title), fontSize = Tokens.fontTitle)
        trashed.forEach { a ->
            val daysLeft = (TimeUnit.MILLISECONDS.toDays(
                a.deletedAt + TimeUnit.DAYS.toMillis(ForgeViewModel.TRASH_DAYS) - System.currentTimeMillis()) + 1)
                .coerceAtLeast(0L)
            CardSurface(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.icon, fontSize = Tokens.fontHeadline)
                    Column(Modifier.weight(1f).padding(horizontal = Tokens.s3)) {
                        Text(a.label, fontSize = Tokens.fontSubtitle, maxLines = 1)
                        Text(stringResource(R.string.recycle_days_left, daysLeft),
                            fontSize = Tokens.fontCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.restore(a.id) }) { Text(stringResource(R.string.recycle_restore)) }
                    TextButton(onClick = { vm.purgeForever(a.id) }) {
                        Text(stringResource(R.string.recycle_purge), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
