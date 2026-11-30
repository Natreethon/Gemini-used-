package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WidgetUsageSnapshot(
    val accountTitle: String = "ทุกบัญชีรวมกัน",
    val remainingPercent: Int = 100,
    val usedPercent: Int = 0,
    val remainingTokensLabel: String = "0 tok",
    val usedTokensTodayLabel: String = "0 tok",
    val requestsTodayLabel: String = "0 req",
    val monthCostLabel: String = "฿0.00",
    val statusLabel: String = "ปกติ",
    val statusColorHex: String = "#34D399",
    val updatedAtLabel: String = "แตะเพื่อเปิดแดชบอร์ด"
)

object WidgetSnapshotStore {
    private const val PREFS_NAME = "gemini_pulse_widget_prefs"
    private const val KEY_ACCOUNT_TITLE = "account_title"
    private const val KEY_REMAINING_PERCENT = "remaining_percent"
    private const val KEY_USED_PERCENT = "used_percent"
    private const val KEY_REMAINING_TOKENS = "remaining_tokens"
    private const val KEY_USED_TOKENS = "used_tokens"
    private const val KEY_REQUESTS_TODAY = "requests_today"
    private const val KEY_MONTH_COST = "month_cost"
    private const val KEY_STATUS_LABEL = "status_label"
    private const val KEY_STATUS_COLOR = "status_color"
    private const val KEY_UPDATED_AT = "updated_at"

    fun saveAndRefreshWidget(context: Context, snapshot: WidgetUsageSnapshot) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_ACCOUNT_TITLE, snapshot.accountTitle)
            .putInt(KEY_REMAINING_PERCENT, snapshot.remainingPercent)
            .putInt(KEY_USED_PERCENT, snapshot.usedPercent)
            .putString(KEY_REMAINING_TOKENS, snapshot.remainingTokensLabel)
            .putString(KEY_USED_TOKENS, snapshot.usedTokensTodayLabel)
            .putString(KEY_REQUESTS_TODAY, snapshot.requestsTodayLabel)
            .putString(KEY_MONTH_COST, snapshot.monthCostLabel)
            .putString(KEY_STATUS_LABEL, snapshot.statusLabel)
            .putString(KEY_STATUS_COLOR, snapshot.statusColorHex)
            .putString(KEY_UPDATED_AT, snapshot.updatedAtLabel)
            .apply()

        GeminiUsageWidgetProvider.refreshAllWidgets(context.applicationContext)
    }

    fun load(context: Context): WidgetUsageSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetUsageSnapshot(
            accountTitle = prefs.getString(KEY_ACCOUNT_TITLE, "ทุกบัญชีรวมกัน") ?: "ทุกบัญชีรวมกัน",
            remainingPercent = prefs.getInt(KEY_REMAINING_PERCENT, 100),
            usedPercent = prefs.getInt(KEY_USED_PERCENT, 0),
            remainingTokensLabel = prefs.getString(KEY_REMAINING_TOKENS, "1.0M tok") ?: "1.0M tok",
            usedTokensTodayLabel = prefs.getString(KEY_USED_TOKENS, "0 tok") ?: "0 tok",
            requestsTodayLabel = prefs.getString(KEY_REQUESTS_TODAY, "0 req") ?: "0 req",
            monthCostLabel = prefs.getString(KEY_MONTH_COST, "฿0.00") ?: "฿0.00",
            statusLabel = prefs.getString(KEY_STATUS_LABEL, "ปกติ") ?: "ปกติ",
            statusColorHex = prefs.getString(KEY_STATUS_COLOR, "#34D399") ?: "#34D399",
            updatedAtLabel = prefs.getString(KEY_UPDATED_AT, "แตะเพื่อเปิดแดชบอร์ด") ?: "แตะเพื่อเปิดแดชบอร์ด"
        )
    }
}

class GeminiUsageWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = WidgetSnapshotStore.load(context)
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId, snapshot)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val current = WidgetSnapshotStore.load(context)
            val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
            WidgetSnapshotStore.saveAndRefreshWidget(
                context,
                current.copy(updatedAtLabel = "อัปเดตล่าสุด $timeStr น.")
            )
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.ACTION_REFRESH_GEMINI_WIDGET"

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, GeminiUsageWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val snapshot = WidgetSnapshotStore.load(context)
            for (id in ids) {
                updateSingleWidget(context, manager, id, snapshot)
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, GeminiUsageWidgetProvider::class.java)
                if (manager.isRequestPinAppWidgetSupported) {
                    return manager.requestPinAppWidget(component, null, null)
                }
            }
            return false
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            snapshot: WidgetUsageSnapshot
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_gemini_usage)

            views.setTextViewText(R.id.widget_account_badge, snapshot.accountTitle)
            views.setTextViewText(R.id.widget_remaining_percent, "${snapshot.remainingPercent}%")
            views.setTextViewText(
                R.id.widget_remaining_subtitle,
                "เหลือ ${snapshot.remainingTokensLabel}"
            )
            views.setTextViewText(R.id.widget_status_badge, snapshot.statusLabel)
            try {
                views.setTextColor(
                    R.id.widget_status_badge,
                    Color.parseColor(snapshot.statusColorHex)
                )
            } catch (_: Exception) {
                views.setTextColor(R.id.widget_status_badge, Color.parseColor("#34D399"))
            }

            views.setProgressBar(
                R.id.widget_quota_progress,
                100,
                snapshot.usedPercent.coerceIn(0, 100),
                false
            )
            views.setTextViewText(R.id.widget_tokens_used, snapshot.usedTokensTodayLabel)
            views.setTextViewText(R.id.widget_requests_today, snapshot.requestsTodayLabel)
            views.setTextViewText(R.id.widget_cost_month, snapshot.monthCostLabel)
            views.setTextViewText(R.id.widget_updated_at, snapshot.updatedAtLabel)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)

            val refreshIntent = Intent(context, GeminiUsageWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 10_000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
