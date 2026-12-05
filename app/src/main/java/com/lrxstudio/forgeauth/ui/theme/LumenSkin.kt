package com.lrxstudio.forgeauth.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Lumen 自研柔光科技风（源文档 §7.2，默认主题）。
 * 深炭蓝 #0C1116 底 / 卡片 #161D26；薄荷光 #34E0C8 主强调；靛蓝辉光 #6C8CFF 次强调。
 * 亮模式 = 雾白底 + 同色系深调。
 */
object LumenSkin {

    data class Palette(
        val bg: Color, val surface: Color, val glowPrimary: Color,
        val glowSecondary: Color, val onBg: Color, val onSurfaceDim: Color,
    )

    val dark = Palette(
        bg = Color(0xFF0C1116), surface = Color(0xFF161D26),
        glowPrimary = Color(0xFF34E0C8), glowSecondary = Color(0xFF6C8CFF),
        onBg = Color(0xFFE8F0EC), onSurfaceDim = Color(0xFF9FB3AC),
    )
    val light = Palette(
        bg = Color(0xFFF2F5F4), surface = Color(0xFFFFFFFF),
        glowPrimary = Color(0xFF0FA98F), glowSecondary = Color(0xFF4560C9),
        onBg = Color(0xFF12222A), onSurfaceDim = Color(0xFF5C7078),
    )

    /** 码区渐变辉光 brush。 */
    fun codeGlow(p: Palette, accentIndex: Int) = Brush.linearGradient(
        listOf(p.glowPrimary, Accents.colors[accentIndex % Accents.colors.size].let { Color(it) }),
    )

    /**
     * 倒计时环呼吸动画（§7.2）：强 anim=HIGH→1.6s / ON→3.2s / LOW→6.4s / OFF→静止 1f。
     * 返回 alpha 因子 [0.75..1]。
     */
    @androidx.compose.runtime.Composable
    fun breathAlpha(level: AnimLevelForSkin): Float = when (level) {
        AnimLevelForSkin.OFF -> 1f
        else -> {
            val dur = when (level) {
                AnimLevelForSkin.HIGH -> 1600
                AnimLevelForSkin.ON -> 3200
                AnimLevelForSkin.LOW -> 6400
                AnimLevelForSkin.OFF -> 3200
            }
            val t = rememberInfiniteTransition(label = "lumen-breath")
            t.animateFloat(0.75f, 1f,
                infiniteRepeatable(tween(dur, easing = LinearEasing), RepeatMode.Reverse),
                label = "a").value
        }
    }
}

enum class AnimLevelForSkin { ON, LOW, HIGH, OFF }
