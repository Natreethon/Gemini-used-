package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val currency: String = "THB",
    val thbRate: Double = 34.5,
    val globalAlertsEnabled: Boolean = true,
    val defaultAlertThreshold: Long = 80L,
    val selectedWidgetAccountId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GeminiAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val accountEmail: String = "",
    val providerType: String = "GEMINI_API",
    val planTier: String = "PAY_AS_YOU_GO",
    val dailyTokenLimit: Long = 1_000_000L,
    val dailyRequestLimit: Long = 1_500L,
    val monthlyBudgetUsd: Double = 25.0,
    val alertThresholdPercent: Long = 80L,
    val alertsEnabled: Boolean = true,
    val accentColor: String = "cyan",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountId: String = "",
    val accountLabel: String = "",
    val modelName: String = "gemini-4-hydrogen",
    val sourceType: String = "LIVE_API",
    val inputTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val totalTokens: Long = 0L,
    val costUsd: Double = 0.0,
    val latencyMs: Long = 0L,
    val dayKey: String = todayDayKey(),
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuotaAlertEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountId: String = "",
    val accountLabel: String = "",
    val severity: String = "WARNING",
    val usagePercent: Long = 0L,
    val message: String = "",
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ModelPricing(
    val modelId: String,
    val displayName: String,
    val badge: String,
    val inputUsdPerMillion: Double,
    val outputUsdPerMillion: Double,
    val supportsHighThinking: Boolean = false
)

object GeminiModelCatalog {
    val models: List<ModelPricing> = listOf(
        ModelPricing(
            modelId = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            badge = "ใช้งานทั่วไป",
            inputUsdPerMillion = 0.30,
            outputUsdPerMillion = 1.20
        ),
        ModelPricing(
            modelId = "gemini-4-neon",
            displayName = "Gemini 4 Neon",
            badge = "อินเทอร์แอกทีฟซับซ้อน",
            inputUsdPerMillion = 0.80,
            outputUsdPerMillion = 3.20
        ),
        ModelPricing(
            modelId = "gemini-4-carbon",
            displayName = "Gemini 4 Carbon (High Thinking)",
            badge = "วิเคราะห์เชิงลึก",
            inputUsdPerMillion = 2.00,
            outputUsdPerMillion = 10.00,
            supportsHighThinking = true
        ),
        ModelPricing(
            modelId = "gemini-3.1-flash-lite",
            displayName = "Gemini 3.1 Flash-Lite",
            badge = "เร็วพิเศษ & ประหยัด",
            inputUsdPerMillion = 0.10,
            outputUsdPerMillion = 0.40
        ),
        ModelPricing(
            modelId = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            badge = "มาตรฐาน API",
            inputUsdPerMillion = 0.25,
            outputUsdPerMillion = 1.00
        )
    )

    fun pricingFor(modelId: String): ModelPricing {
        return models.firstOrNull { it.modelId.equals(modelId, ignoreCase = true) }
            ?: ModelPricing(
                modelId = modelId,
                displayName = modelId,
                badge = "Gemini API",
                inputUsdPerMillion = 0.30,
                outputUsdPerMillion = 1.20
            )
    }

    fun isZeroPerTokenCostPlan(planTier: String): Boolean {
        return planTier in listOf("FREE", "AI_PRO", "AI_ULTRA")
    }

    fun calculateCostUsd(
        modelId: String,
        inputTokens: Long,
        outputTokens: Long,
        thinkingTokens: Long = 0L,
        planTier: String = "PAY_AS_YOU_GO"
    ): Double {
        if (isZeroPerTokenCostPlan(planTier)) return 0.0
        val pricing = pricingFor(modelId)
        val inputCost = (inputTokens.coerceAtLeast(0L) / 1_000_000.0) * pricing.inputUsdPerMillion
        val billableOutput = outputTokens.coerceAtLeast(0L) + thinkingTokens.coerceAtLeast(0L)
        val outputCost = (billableOutput / 1_000_000.0) * pricing.outputUsdPerMillion
        return (inputCost + outputCost).coerceIn(0.0, 10_000.0)
    }
}

data class DailyUsageBucket(
    val dayKey: String,
    val shortLabel: String,
    val inputTokens: Long,
    val outputTokens: Long,
    val totalTokens: Long,
    val requestCount: Int,
    val costUsd: Double
)

data class ModelCostBreakdown(
    val modelId: String,
    val displayName: String,
    val requests: Int,
    val inputTokens: Long,
    val outputTokens: Long,
    val totalTokens: Long,
    val costUsd: Double,
    val shareFraction: Float
)

data class AccountHealthSummary(
    val account: GeminiAccount,
    val usedTokensToday: Long,
    val remainingTokensToday: Long,
    val tokenUsagePercent: Float,
    val remainingPercent: Float,
    val usedRequestsToday: Int,
    val remainingRequestsToday: Int,
    val usedTokensMonth: Long,
    val monthlyTokenQuota: Long,
    val monthlyTokenUsagePercent: Float,
    val spentUsdMonth: Double,
    val budgetUsagePercent: Float,
    val monthlyQuotaPercent: Float,
    val reachedMonthly80: Boolean,
    val reachedMonthly95: Boolean,
    val statusLevel: QuotaHealthLevel
)

enum class QuotaHealthLevel(val thaiLabel: String) {
    HEALTHY("ปกติ"),
    WARNING("ใกล้เต็มโควตา"),
    CRITICAL("โควตาวิกฤต")
}

fun todayDayKey(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun currentMonthPrefix(): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    return sdf.format(Date())
}

fun currentMonthDaysCount(): Int {
    return Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
}

fun lastNDaysKeys(days: Int): List<Pair<String, String>> {
    val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFormat = SimpleDateFormat("dd/MM", Locale.US)
    val cal = Calendar.getInstance()
    val result = mutableListOf<Pair<String, String>>()
    for (offset in (days - 1) downTo 0) {
        val dayCal = cal.clone() as Calendar
        dayCal.add(Calendar.DAY_OF_YEAR, -offset)
        val date = dayCal.time
        result.add(keyFormat.format(date) to labelFormat.format(date))
    }
    return result
}

fun last7DayKeys(): List<Pair<String, String>> = lastNDaysKeys(7)

fun formatCompactTokens(tokens: Long): String {
    return when {
        tokens >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", tokens / 1_000_000_000.0)
        tokens >= 1_000_000L -> String.format(Locale.US, "%.2fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
        else -> tokens.toString()
    }
}

fun formatCurrency(costUsd: Double, currency: String, thbRate: Double): String {
    return if (currency == "THB") {
        val thb = costUsd * thbRate
        when {
            thb >= 100.0 -> String.format(Locale.US, "฿%,.2f", thb)
            thb >= 1.0 -> String.format(Locale.US, "฿%.2f", thb)
            thb > 0.0 -> String.format(Locale.US, "฿%.4f", thb)
            else -> "฿0.00"
        }
    } else {
        when {
            costUsd >= 10.0 -> String.format(Locale.US, "$%,.2f", costUsd)
            costUsd >= 0.01 -> String.format(Locale.US, "$%.3f", costUsd)
            costUsd > 0.0 -> String.format(Locale.US, "$%.5f", costUsd)
            else -> "$0.00"
        }
    }
}

fun providerDisplayName(providerType: String): String = when (providerType) {
    "GEMINI_APP" -> "Gemini App / Advanced"
    "GEMINI_API" -> "Gemini API"
    "VERTEX_AI" -> "Vertex AI"
    else -> "Gemini API"
}

fun planDisplayName(planTier: String): String = when (planTier) {
    "FREE" -> "Free Tier"
    "PAY_AS_YOU_GO" -> "Pay-as-you-go"
    "AI_PRO" -> "Google AI Pro"
    "AI_ULTRA" -> "Google AI Ultra"
    else -> planTier
}

fun sourceDisplayName(sourceType: String): String = when (sourceType) {
    "LIVE_API" -> "ทดสอบ API สด"
    "CHAT_ADVISOR" -> "AI แชท"
    "DEEP_THINKING" -> "High Thinking"
    "MANUAL_LOG" -> "บันทึกใช้งาน"
    else -> sourceType
}
