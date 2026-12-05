package com.lrxstudio.forgeauth.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lrxstudio.forgeauth.R
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.ui.state.ForgeViewModel
import com.lrxstudio.forgeauth.ui.theme.CardSurface
import com.lrxstudio.forgeauth.ui.theme.EmptyState
import com.lrxstudio.forgeauth.ui.theme.Tokens

/**
 * 主屏（§7.3-3）：搜索栏 48 + 分组（默认展开当天/首组）+ 账目行 + FAB(点按扫码/长按手输)
 * + 多选条（删除/移组/加锁/导出）+ 回收站入口。伪装视图只投影 decoyVisible 条目。
 */
@Composable
fun HomeScreen(
    vm: ForgeViewModel,
    onScan: () -> Unit,
    onManualAdd: () -> Unit,
    onOpenAccount: (OtpAccount) -> Unit,
    onRecycleBin: () -> Unit,
    onBiometricForAccount: (OtpAccount) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var multiMode by remember { mutableStateOf(false) }

    val live = snap.vault.accounts.filter { it.deletedAt == 0L }
        .let { if (snap.fakeView) it.filter { a -> a.decoyVisible } else it }
    val q = snap.query.trim()
    val filtered = if (q.isEmpty()) live else live.filter {
        it.label.contains(q, true) || it.issuer.contains(q, true)
    }.sortedWith(compareByDescending<OtpAccount> { it.pinned }.thenBy { it.sortOrder })

    Scaffold(
        floatingActionButton = {
            // FAB 56×56；点按=扫码，长按=手输/导入
            FloatingActionButton(
                onClick = onScan,
                modifier = Modifier.size(Tokens.fabSize),
            ) { Icon(Icons.Outlined.Add, stringResource(R.string.add_scan)) }
        },
        topBar = {
            Column(Modifier.padding(Tokens.s3)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = snap.query,
                        onValueChange = vm::setSearch,
                        modifier = Modifier.weight(1f).height(Tokens.searchBar),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    )
                    Spacer(Modifier.width(Tokens.s1))
                    IconButton(onClick = onRecycleBin) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.recycle_bin))
                    }
                }
                if (multiMode && snap.selected.isNotEmpty()) MultiSelectBar(vm) { multiMode = false }
            }
        },
    ) { pad ->
        Column(modifier.fillMaxSize().padding(pad)) {
            if (live.isEmpty() && q.isEmpty()) {
                EmptyState(stringResource(R.string.home_empty)) {
                    androidx.compose.material3.Button(onClick = onManualAdd) {
                        Text(stringResource(R.string.add_first))
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = Tokens.fabSize)) {
                    for ((group, accounts) in grouped(filtered, snap.vault)) {
                        item {
                            Text(group.ifEmpty { stringResource(R.string.group_ungrouped) }, fontSize = Tokens.fontSubtitle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(Tokens.groupHeader)
                                    .padding(horizontal = Tokens.s3),
                                maxLines = 1)
                        }
                        items(accounts, key = { it.id }) { a ->
                            AccountRow(
                                account = a,
                                snap = vm.codeEngine.current(a),
                                maskedGlobal = snap.settings.maskCodes,
                                revealOnTap = snap.settings.revealOnTap,
                                autoCopy = snap.settings.autoCopy,
                                selected = a.id in snap.selected,
                                onTap = {
                                    if (a.requireUnlock) onBiometricForAccount(a)
                                    else if (snap.settings.autoCopy) onOpenAccount(a)
                                    else onOpenAccount(a)
                                },
                                onLongPress = {
                                    multiMode = true
                                    vm.select(a.id, a.id !in snap.selected)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 无组 → "全部"；有组按 order 排；未分组兜底组名取资源在调用侧映射。 */
private fun grouped(list: List<OtpAccount>, vault: com.lrxstudio.forgeauth.core.VaultData): List<Pair<String, List<OtpAccount>>> {
    if (vault.groups.isEmpty()) return listOf("" to list)
    val byGroup = list.groupBy { it.groupId }
    val out = ArrayList<Pair<String, List<OtpAccount>>>()
    vault.groups.sortedBy { it.order }.forEach { g -> byGroup[g.id]?.let { out.add(g.name to it) } }
    byGroup[""]?.let { out.add("" to it) }   // 未分组（空串键）放最后
    return out
}

@Composable
private fun MultiSelectBar(vm: ForgeViewModel, exit: () -> Unit) {
    CardSurface(Modifier.fillMaxWidth().padding(vertical = Tokens.s1)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.s2)) {
            Text("${vm.snapshot.value.selected.size}", fontSize = Tokens.fontSubtitle)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { vm.softDelete(vm.snapshot.value.selected); vm.clearSelection(); exit() }) {
                Icon(Icons.Outlined.Delete, stringResource(R.string.action_delete))
            }
            IconButton(onClick = {
                vm.snapshot.value.selected.forEach { id -> vm.patch(id) { it.copy(requireUnlock = !it.requireUnlock) } }
                vm.clearSelection(); exit()
            }) { Icon(Icons.Outlined.Lock, stringResource(R.string.action_lock)) }
            IconButton(onClick = { vm.clearSelection(); exit() }) {
                Icon(Icons.Outlined.Search, stringResource(R.string.action_cancel))
            }
        }
    }
}
