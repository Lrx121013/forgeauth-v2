package com.lrxstudio.forgeauth.integration

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.lrxstudio.forgeauth.MainActivity
import com.lrxstudio.forgeauth.R

/**
 * QS 磁贴「锁定保险库」（源文档 §8）：点击 → GlobalLock.lock() + 拉起锁屏。
 * startActivityAndCollapse 用 PendingIntent 重载（API 34+；§13 要求先解 sources 再写）。
 * 个别 ROM 拉不起 Activity 属正常，锁仍生效。
 */
class ForgeTileService : TileService() {

    override fun onStartListening() {
        qsTile?.let {
            it.label = getString(R.string.tile_label)
            it.state = if (GlobalLock.state.value) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            it.updateTile()
        }
    }

    override fun onClick() {
        GlobalLock.lock()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this, 1,
                Intent(this, MainActivity::class.java)
                    .setAction(ACTION_LOCK)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            runCatching { startActivityAndCollapse(pi) }
        }
        onStartListening()
    }

    companion object { const val ACTION_LOCK = "com.lrxstudio.forgeauth.LOCK" }
}
