package com.lrxstudio.forgeauth.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 语义令牌层（源文档 §7.1）——三主题共用，切换不重建数据层。
 * 全部数值落数；禁止"合适/舒适"类描述。任何屏不得绕过本文件写魔法数。
 */
object Tokens {

    // ---- 尺寸 ----
    val fabSize = 56.dp
    val touchMin = 44.dp                    // WCAG 2.5.5 触控目标
    val rowHeight = 64.dp                   // 主屏行高
    val groupHeader = 48.dp
    val searchBar = 48.dp
    val topBar = 56.dp
    val keypadKey = 72.dp                   // 数字键 72×72
    val emptyArt = 96.dp                    // 空状态插画位 96×96
    val segmentHeight = 36.dp               // 段控件高（外层热区 ≥44）
    val revealButton = 44.dp                // 生物按钮
    val ringDiameter = 20.dp
    val ringStroke = 2.dp
    val widgetCardW = 160.dp
    val widgetCardH = 80.dp

    // ---- 字阶 ----
    val fontCaption = 12.sp
    val fontBody = 14.sp
    val fontSubtitle = 16.sp
    val fontTitle = 20.sp
    val fontHeadline = 24.sp
    val fontCode = 32.sp                    // 码字等宽
    val codeFontFamily = "ui-monospace"     // TextStyle 侧映射 FontFamily.Monospace

    // ---- 间距：4px 基数 ----
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp                          // 内边距常用
    val s4 = 16.dp
    val s6 = 24.dp
    val s8 = 32.dp

    // ---- 圆角 ----
    val dialogCorner = 16.dp
    fun cardCorner(skin: Skin): Dp = (8 * skin.radiusFactor).dp   // 令牌 8px × 皮肤系数

    enum class Skin(val radiusFactor: Float) { MATERIAL(1f), LUMEN(1.75f), MUIX(2.5f) }  // 8/14/20
}

/** 六色强调色板（§5.3 accent 索引）。 */
object Accents {
    val colors = listOf(
        0xFF6C8CFF.toInt(), // 靛蓝（Lumen 次强调同系）
        0xFF34E0C8.toInt(), // 薄荷光
        0xFF3482FF.toInt(), // HyperOS keyColor
        0xFF6750A4.toInt(), // Material primary
        0xFFFF7A5C.toInt(),
        0xFFBFA7FF.toInt(),
    )
}
