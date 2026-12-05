package com.lrxstudio.forgeauth.integration

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lrxstudio.forgeauth.MainActivity
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.core.VaultData
import com.lrxstudio.forgeauth.data.VaultDI
import com.lrxstudio.forgeauth.data.WidgetMode
import kotlinx.coroutines.flow.first

/**
 * 主屏 Glance Widget（源文档 §1.1 / §8 / §7.1：单码卡 160×80dp）。
 * ⚠️ glance 1.1.1 API 面（§13-5）：无 Arrangement；权重仅 defaultWeight()；
 *    Text 对齐走 TextStyle(textAlign)；刷新 = 顶层扩展 updateAll(context)。
 * 锁定态无条件打码（任何 widgetMode）；周期刷新不可行 → 点击拉起 App + 解锁后主动 updateAll。
 */
class ForgeWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot: com.lrxstudio.forgeauth.core.VaultData? = runCatching<VaultData?> { VaultDI.repo.load() }.getOrNull()
        val masked = GlobalLock.state.value ||
            (runCatching<WidgetMode> { VaultDI.settings.widgetMode.first() }.getOrDefault(WidgetMode.PLAIN) == WidgetMode.MASKED)
        // §13-5：glance 1.1.1 无 getAppWidgetSizes；经 AppWidgetManager 取 options 宽，空则 160dp 兜底（§8）
        val widthDp = runCatching {
            val mgr = android.appwidget.AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(android.content.ComponentName(context, ForgeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val opts = mgr.getAppWidgetOptions(ids[0])
                val minW = opts.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                if (minW > 0) minW else null
            } else null
        }.getOrNull() ?: 160

        provideContent {
            Content(
                accounts = snapshot?.accounts.orEmpty()
                    .filter { it.deletedAt == 0L }
                    .sortedWith(compareByDescending<OtpAccount> { it.pinned }.thenBy { it.sortOrder }),
                masked = masked,
                widthDp = widthDp,
            )
        }
    }

    @Composable
    private fun Content(accounts: List<OtpAccount>, masked: Boolean, widthDp: Int) {
        val bg = ColorProvider(0xFF161D26.toInt())
        val fg = ColorProvider(0xFFE8F0EC.toInt())
        val dim = ColorProvider(0xFF9FB3AC.toInt())
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(bg)
                .padding(if (widthDp >= 320) 16 else 12)
                .clickable(actionStartActivity(MainActivity::class.java)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (accounts.isEmpty()) {
                Text("ForgeAuth", style = TextStyle(color = dim), maxLines = 1)
            } else {
                val a = accounts.first()
                val code = if (masked) "•• •••" else runCatching<String> { OtpFor(a) }.getOrDefault("—————")
                Text(a.label, style = TextStyle(color = dim), maxLines = 1)
                Spacer(GlanceModifier.height(4))
                Text(
                    code,
                    style = TextStyle(color = fg, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
                )
                Spacer(GlanceModifier.height(4))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.issuer.ifEmpty { "ForgeAuth" },
                        style = TextStyle(color = dim),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1)
                }
            }
        }
    }

    companion object {
        /** App 解锁后 / 点击刷新统一入口（§8 原文用法）。 */
        suspend fun refresh(context: Context) = ForgeWidget().updateAll(context)
    }
}

private fun OtpFor(a: OtpAccount): String = com.lrxstudio.forgeauth.core.Otp.codeFor(a)
