package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

enum class MonthlyQuotaMilestone(
    val thresholdPercent: Int,
    val severity: String,
    val titlePrefix: String
) {
    WARNING_80(
        thresholdPercent = 80,
        severity = "WARNING",
        titlePrefix = "เตือนโควตารายเดือนถึง 80%"
    ),
    CRITICAL_95(
        thresholdPercent = 95,
        severity = "CRITICAL",
        titlePrefix = "วิกฤต! โควตารายเดือนถึง 95%"
    )
}

object QuotaNotificationManager {
    private const val CHANNEL_ID_WARNING = "gemini_quota_alerts"
    private const val CHANNEL_ID_CRITICAL = "gemini_quota_alerts_critical"
    private const val PREFS_NAME = "gemini_pulse_alert_cooldown"
    private const val COOLDOWN_MS = 15 * 60 * 1000L
    private const val TAG = "QuotaNotify"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID_WARNING) == null) {
                val warningChannel = NotificationChannel(
                    CHANNEL_ID_WARNING,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                }
                manager.createNotificationChannel(warningChannel)
            }
            if (manager.getNotificationChannel(CHANNEL_ID_CRITICAL) == null) {
                val criticalChannel = NotificationChannel(
                    CHANNEL_ID_CRITICAL,
                    "แจ้งเตือนโควตาวิกฤต (95%)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "แจ้งเตือนระดับวิกฤตเมื่อโควตารายเดือน Gemini API ถึง 95%"
                    enableVibration(true)
                }
                manager.createNotificationChannel(criticalChannel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isMonthlyMilestoneAlreadySent(
        context: Context,
        monthKey: String,
        accountId: String,
        milestone: MonthlyQuotaMilestone
    ): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = milestonePrefKey(monthKey, accountId, milestone)
        return prefs.getBoolean(key, false)
    }

    fun markMonthlyMilestoneSent(
        context: Context,
        monthKey: String,
        accountId: String,
        milestone: MonthlyQuotaMilestone
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(milestonePrefKey(monthKey, accountId, milestone), true).apply()
    }

    /**
     * Posts a dedicated local Android notification for the 80% or 95% monthly quota milestone.
     * Deduplicated once per (monthKey, accountId, milestone) unless [isTest] is true.
     * Returns true if a notification was newly triggered.
     */
    fun postMonthlyQuotaMilestone(
        context: Context,
        monthKey: String,
        accountId: String,
        accountLabel: String,
        milestone: MonthlyQuotaMilestone,
        actualPercent: Int,
        detailText: String,
        isTest: Boolean = false
    ): Boolean {
        ensureChannel(context)
        if (!isTest && isMonthlyMilestoneAlreadySent(context, monthKey, accountId, milestone)) {
            return false
        }
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; cannot post ${milestone.name} notification.")
            return false
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val requestCode = ("$accountId:${milestone.thresholdPercent}").hashCode() and 0x7FFF
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (milestone == MonthlyQuotaMilestone.CRITICAL_95) {
            CHANNEL_ID_CRITICAL
        } else {
            CHANNEL_ID_WARNING
        }

        val title = if (isTest) {
            "[ทดสอบ] ${milestone.titlePrefix} • $accountLabel"
        } else {
            "${milestone.titlePrefix} • $accountLabel"
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(detailText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailText))
            .setProgress(100, actualPercent.coerceIn(0, 100), false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = ("monthly_${accountId}_${milestone.thresholdPercent}").hashCode() and 0x7FFFFFFF
        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            if (!isTest) {
                markMonthlyMilestoneSent(context, monthKey, accountId, milestone)
            }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to post monthly milestone notification", e)
            false
        }
    }

    fun postQuotaAlertIfAllowed(
        context: Context,
        accountId: String,
        severity: String,
        title: String,
        body: String,
        bypassCooldown: Boolean = false
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted; skipping system notification.")
            return false
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cooldownKey = "${accountId}_${severity}"
        val now = System.currentTimeMillis()
        val lastSent = prefs.getLong(cooldownKey, 0L)
        if (!bypassCooldown && now - lastSent < COOLDOWN_MS) {
            return false
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (accountId.hashCode() and 0x7FFF),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (severity == "CRITICAL") CHANNEL_ID_CRITICAL else CHANNEL_ID_WARNING
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context)
                .notify((cooldownKey.hashCode() and 0x7FFFFFFF), notification)
            prefs.edit().putLong(cooldownKey, now).apply()
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to post notification", e)
            false
        }
    }

    private fun milestonePrefKey(
        monthKey: String,
        accountId: String,
        milestone: MonthlyQuotaMilestone
    ): String = "monthly_milestone_${monthKey}_${accountId}_${milestone.thresholdPercent}"
}
