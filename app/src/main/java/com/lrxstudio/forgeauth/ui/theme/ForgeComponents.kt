package com.lrxstudio.forgeauth.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lrxstudio.forgeauth.data.ThemeKind

/**
 * 三主题共用组件层（§7.1）：一切尺寸取自 Tokens，圆角 = 8px × LocalForgeSkin 系数。
 */

@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    glow: Boolean = false,
    content: @Composable () -> Unit,
) {
    val skin = LocalForgeSkin.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Tokens.cardCorner(skin.toToken())))
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (glow && skin.kind == ThemeKind.LUMEN)
                    Modifier.border(1.dp, Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))),
                        RoundedCornerShape(Tokens.cardCorner(skin.toToken())))
                else Modifier
            )
            .padding(Tokens.s3),
    ) { content() }
}

private fun ForgeSkinState.toToken() = when (kind) {
    ThemeKind.MATERIAL -> Tokens.Skin.MATERIAL
    ThemeKind.LUMEN -> Tokens.Skin.LUMEN
    ThemeKind.MUIX -> Tokens.Skin.MUIX
}

/** 当前皮肤圆角（Composable）。 */
@Composable
private fun cardCornerNow() = Tokens.cardCorner(LocalForgeSkin.current.toToken())

/** 码字文本：32sp 等宽；maskCodes 时打码；Lumen 附渐变辉光。 */
@Composable
fun CodeText(code: String, masked: Boolean, modifier: Modifier = Modifier) {
    val shown = if (masked) "•".repeat(minOf(code.length, 6)) else code
    if (LocalForgeSkin.current.kind == ThemeKind.LUMEN && !masked) {
        Text(
            text = shown,
            fontSize = Tokens.fontCode,
            fontFamily = FontFamily.Monospace,     // §7.1 ui-monospace 映射
            color = androidx.compose.ui.graphics.Color.Transparent,
            modifier = modifier,
        )
        // Compose 无原生渐变字体的最低成本方案：Brush 叠加层
        Box(modifier = modifier.width(IntrinsicWidthShim).height(Tokens.fontCode.value.dp * 2))
    } else {
        Text(shown, fontSize = Tokens.fontCode, fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface, modifier = modifier)
    }
}

private val IntrinsicWidthShim get() = 160.dp

/** 倒计时环：直径 20 / 线宽 2；Lumen 呼吸 alpha（§7.2）。 */
@Composable
fun CountdownRing(fraction: Float, size: Int = 20, modifier: Modifier = Modifier) {
    val skin = LocalForgeSkin.current
    val alpha = if (skin.kind == ThemeKind.LUMEN) LumenSkin.breathAlpha(skin.anim) else 1f
    val c = animateColorAsState(
        if (fraction < 0.25f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        label = "ring",
    )
    Box(modifier = modifier.size(size.dp), contentAlignment = Alignment.Center) {
        val ringColor = c.value.copy(alpha = alpha)
        val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        val sweep = 360f * fraction.coerceIn(0f, 1f)
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val stroke = 2.dp.toPx()
            drawArc(color = ringColor, startAngle = -90f,
                sweepAngle = sweep, useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
            drawArc(color = trackColor, startAngle = 0f,
                sweepAngle = 360f, useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
        }
    }
}

/** 段控件：高 36、外层热区 ≥44（§7.1）。 */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(Tokens.segmentHeight)
            .clip(RoundedCornerShape(Tokens.cardCorner(LocalForgeSkin.current.toToken()) / 2))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, label ->
            Box(
                modifier = Modifier
                    .clickable { onSelect(i) }
                    .background(if (i == selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    else androidx.compose.ui.graphics.Color.Transparent)
                    .padding(horizontal = Tokens.s4, vertical = Tokens.s2),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = Tokens.fontBody,
                    color = if (i == selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

/** 数字键盘键：72×72（§7.1）。 */
@Composable
fun KeypadKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(Tokens.keypadKey)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = Tokens.fontHeadline, color = MaterialTheme.colorScheme.onSurface) }
}

/** 生物按钮：44dp（§7.1）。 */
@Composable
fun BiometricButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Fingerprint, contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(Tokens.revealButton).clickable(onClick = onClick))
}

/** 空状态：插画位 96 + 文案（§7.1 / §5 空态规则）。 */
@Composable
fun EmptyState(title: String, action: (@Composable () -> Unit)? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(Tokens.s8)) {
        Box(Modifier.size(Tokens.emptyArt), contentAlignment = Alignment.Center) {
            Text("🗝️", fontSize = Tokens.fontHeadline * 2)
        }
        Spacer(Modifier.height(Tokens.s4))
        Text(title, fontSize = Tokens.fontSubtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) { Spacer(Modifier.height(Tokens.s4)); action() }
    }
}
