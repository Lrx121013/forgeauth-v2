package com.lrxstudio.forgeauth.integration

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.lrxstudio.forgeauth.MainActivity
import com.lrxstudio.forgeauth.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地崩溃捕获（源文档 §8）：写 getExternalFilesDir(crash)/ + 高优先级通知，绝不联网。
 * Application.onCreate 第一行 install（早于任何 DI）。
 */
object CrashReporter {

    private const val CHANNEL = "forge_crash"

    fun install(context: Context) {
        val app = context.applicationContext
        ensureChannel(app)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { report(app, thread, error) }
            prev?.uncaughtException(thread, error)
        }
    }

    private fun report(app: Context, thread: Thread, error: Throwable) {
        val dir = File(app.getExternalFilesDir(null), "crash").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.append("time=$stamp\nthread=${thread.name}\n")
        sb.append("device=${Build.MANUFACTURER} ${Build.MODEL} api=${Build.VERSION.SDK_INT}\n---\n")
        var e: Throwable? = error
        while (e != null) {
            sb.append(e.toString()).append('\n')
            e.stackTrace.take(40).forEach { sb.append("\tat $it\n") }
            e = e.cause
            if (e != null) sb.append("Caused by:\n")
        }
        File(dir, "crash-$stamp.txt").writeText(sb.toString())
        notify(app, "ForgeAuth ${app.getString(R.string.crash_title)}")
    }

    private fun ensureChannel(app: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = app.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, app.getString(R.string.crash_channel), NotificationManager.IMPORTANCE_HIGH))
            }
        }
    }

    private fun notify(app: Context, title: String) {
        val pi = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(app.getString(R.string.crash_text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        app.getSystemService(NotificationManager::class.java)?.notify(9101, n)
    }
}
