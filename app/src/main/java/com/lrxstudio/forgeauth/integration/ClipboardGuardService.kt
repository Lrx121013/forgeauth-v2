package com.lrxstudio.forgeauth.integration

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.lrxstudio.forgeauth.R

/**
 * 剪贴板自毁前台服务（源文档 §5.2 / §8）：复制码后 N 秒清空（30/60/120/关）。
 * specialUse：API 34+ 传类型、33 以下不传（§8 原文）。
 */
class ClipboardGuardService : Service() {

    private var pending: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        val delaySec = intent?.getIntExtra(EXTRA_DELAY, DEFAULT) ?: DEFAULT
        val clip = getSystemService(ClipboardManager::class.java)
        val token = intent?.getStringExtra(EXTRA_TOKEN)
        pending?.let { mainHandler.removeCallbacks(it) }
        if (delaySec <= 0) return START_NOT_STICKY
        val r = Runnable {
            // 只清自己写的那条（token 比对），避免误清用户别处复制的内容
            runCatching {
                if (clip != null && (token == null || clip.primaryClip?.description?.extras
                        ?.getString(EXTRA_TOKEN) == token)) {
                    clip.setPrimaryClip(android.content.ClipData.newPlainText("", ""))
                }
            }
            stopSelf()
        }
        pending = r
        mainHandler.postDelayed(r, delaySec * 1000L)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pending?.let { mainHandler.removeCallbacks(it) }
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, getString(R.string.clipboard_channel), NotificationManager.IMPORTANCE_LOW))
            }
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_delete)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.clipboard_running))
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(9102, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(9102, n)
        }
    }

    companion object {
        const val EXTRA_DELAY = "delay_sec"
        const val EXTRA_TOKEN = "clip_token"
        const val DEFAULT = 60
        private const val CHANNEL = "forge_clipboard"

        /** 复制入口：写入带 token 的 clip 并拉起守护服务。 */
        fun copyCode(context: Context, label: String, code: String, timeoutSec: Int) {
            val token = System.nanoTime().toString()
            val clip = android.content.ClipData.newPlainText(label, code)
            clip.description.extras = android.os.PersistableBundle().apply { putString(EXTRA_TOKEN, token) }
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
            if (timeoutSec > 0) {
                val i = Intent(context, ClipboardGuardService::class.java)
                    .putExtra(EXTRA_DELAY, timeoutSec).putExtra(EXTRA_TOKEN, token)
                context.startForegroundService(i)
            }
        }
    }
}
