package com.lrxstudio.forgeauth.ui.state

import androidx.compose.runtime.mutableStateMapOf
import com.lrxstudio.forgeauth.core.Otp
import com.lrxstudio.forgeauth.core.OtpAccount
import com.lrxstudio.forgeauth.core.OtpType
import com.lrxstudio.forgeauth.core.TemplateConfig
import com.lrxstudio.forgeauth.core.TemplateKind

/**
 * 码生成引擎（§2.2）：账目 id → (code, nextRefreshSec) 的派生缓存 + HOTP 步进。
 * TEMPLATE 出文本而非数字码；UI 用 openable 判定是否显示"打开"按钮。
 */
class CodeEngine {

    data class Snapshot(val code: String, val remaining: Int, val openable: Boolean)

    private val cache = mutableStateMapOf<String, Snapshot>()

    fun current(a: OtpAccount): Snapshot? = cache[a.id]

    /** 每秒由 UI ticker 驱动重算变化项；返回是否有更新。 */
    fun refresh(accounts: List<OtpAccount>, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val nowSec = nowMillis / 1000L
        var changed = false
        for (a in accounts.filter { it.deletedAt == 0L }) {
            val snap = try {
                when (a.type) {
                    OtpType.TEMPLATE -> {
                        val t = a.template ?: TemplateConfig(TemplateKind.TEXT)
                        val text = Otp.renderTemplate(a, nowSec)
                        Snapshot(text, periodRemain(a.period, nowSec), t.kind == TemplateKind.URL)
                    }
                    else -> Snapshot(Otp.codeFor(a, nowSec), Otp.secondsRemaining(a, nowMillis), false)
                }
            } catch (_: Exception) {
                Snapshot("—————", 0, false)
            }
            if (cache[a.id]?.code != snap.code || cache[a.id]?.remaining != snap.remaining) {
                cache[a.id] = snap; changed = true
            }
        }
        return changed
    }

    /** HOTP +1：返回带新 counter 的账户副本（落盘归 ViewModel）。 */
    fun stepHotp(a: OtpAccount): OtpAccount = a.copy(counter = a.counter + 1)

    private fun periodRemain(period: Int, nowSec: Long): Int = period - (nowSec % period).toInt()
}
