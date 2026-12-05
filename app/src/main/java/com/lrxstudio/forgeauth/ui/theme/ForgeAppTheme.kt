package com.lrxstudio.forgeauth.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.lrxstudio.forgeauth.data.ThemeKind
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDark
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLight

/** 当前生效皮肤（组件层据此取 Tokens.cardCorner(skin)）。 */
data class ForgeSkinState(
    val kind: ThemeKind,
    val dark: Boolean,
    val accentIndex: Int,
    val anim: AnimLevelForSkin,
)

val LocalForgeSkin: ProvidableCompositionLocal<ForgeSkinState> =
    compositionLocalOf { ForgeSkinState(ThemeKind.LUMEN, true, 1, AnimLevelForSkin.ON) }

// Material M3 基准（§7.2：primary #6750A4 亮 / #D0BCFF 暗）
private val MatLight = lightColorScheme(primary = Color(0xFF6750A4), surface = Color(0xFFFFFBFE))
private val MatDark = darkColorScheme(primary = Color(0xFFD0BCFF), surface = Color(0xFF1C1B1F))

/**
 * 三主题接线总入口（源文档 §7.2）。
 * ⚠️ Miuix 0.9.4 稳定构造只有 MiuixTheme(colors = …)；强调色覆盖由组件层语义 token 绘制承担。
 */
@Composable
fun ForgeAppTheme(
    kind: ThemeKind = ThemeKind.LUMEN,
    darkMode: String = "system",
    accent: Int = 1,
    anim: AnimLevelForSkin = AnimLevelForSkin.ON,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (darkMode) { "light" -> false; "dark" -> true; else -> systemDark }
    val skin = ForgeSkinState(kind, dark, accent, anim)

    // 状态栏前景随模式反转
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val w = (view.context as Activity).window
            WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = !dark
        }
    }

    CompositionLocalProvider(LocalForgeSkin provides skin) {
        when (kind) {
            ThemeKind.MATERIAL -> MaterialTheme(
                colorScheme = if (dark) MatDark else MatLight, content = content)
            ThemeKind.MUIX -> {
                // 0.9.4：仅 colors 参数可用（lightColorScheme()/darkColorScheme()）
                val c = if (dark) miuixDark() else miuixLight()
                MiuixTheme(colors = c) {
                    // HyperOS 底：亮 #FFFFFF / 暗 #1C1C1E（§7.2），内容仍走语义 token
                    MaterialTheme(
                        colorScheme = if (dark) MatDark.copy(background = Color(0xFF1C1C1E), surface = Color(0xFF1C1C1E))
                        else MatLight.copy(background = Color(0xFFFFFFFF), surface = Color(0xFFFFFFFF)),
                        content = content)
                }
            }
            ThemeKind.LUMEN -> {
                val p = if (dark) LumenSkin.dark else LumenSkin.light
                MaterialTheme(
                    colorScheme = (if (dark) MatDark else MatLight).copy(
                        primary = p.glowPrimary, secondary = p.glowSecondary,
                        background = p.bg, surface = p.surface,
                        onBackground = p.onBg, onSurface = p.onBg),
                    content = content)
            }
        }
    }
}
