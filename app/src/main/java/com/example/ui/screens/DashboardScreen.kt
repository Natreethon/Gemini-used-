package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountHealthSummary
import com.example.data.QuotaHealthLevel
import com.example.data.UsageLog
import com.example.data.formatCompactTokens
import com.example.data.formatCurrency
import com.example.data.planDisplayName
import com.example.data.sourceDisplayName
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.PulseIndigo
import com.example.ui.theme.PulseRose
import com.example.ui.theme.accountAccentColor
import com.example.viewmodel.DashboardUiData
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    data: DashboardUiData,
    userEmail: String,
    probeRunning: Boolean,
    lastProbeOutput: String?,
    onSelectAccount: (String?) -> Unit,
    onToggleCurrency: () -> Unit,
    onOpenAddAccount: () -> Unit,
    onOpenLiveProbe: () -> Unit,
    onOpenManualLog: () -> Unit,
    onLaunchDeepThinkingAudit: () -> Unit,
    onViewAllHistory: () -> Unit,
    onDismissProbeOutput: () -> Unit,
    onOpenAlertsTab: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Compact Top Controls: Account Filter + Currency Switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (data.accounts.size > 1) {
                        AccountFilterPill(
                            label = "ทุกบัญชี (${data.accounts.size})",
                            dotColor = PulseCyan,
                            selected = data.selectedAccountId == null,
                            onClick = { onSelectAccount(null) },
                            modifier = Modifier.testTag("filter_all_accounts")
                        )
                    }
                    data.accountSummaries.forEach { summary ->
                        val isSelected = if (data.accounts.size == 1) {
                            true
                        } else {
                            data.selectedAccountId == summary.account.id
                        }
                        AccountFilterPill(
                            label = summary.account.label,
                            dotColor = accountAccentColor(summary.account.accentColor),
                            selected = isSelected,
                            warningBadge = summary.statusLevel != QuotaHealthLevel.HEALTHY,
                            onClick = { onSelectAccount(summary.account.id) }
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenAddAccount)
                            .testTag("quick_add_account_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "เพิ่มบัญชี",
                                tint = PulseCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "เพิ่ม",
                                style = MaterialTheme.typography.labelLarge,
                                color = PulseCyan
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = onToggleCurrency,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("toggle_currency_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CurrencyExchange,
                        contentDescription = "เปลี่ยนสกุลเงิน",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = data.profile.currency,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Unacknowledged Alert Banner (only when alerts exist)
        if (data.unacknowledgedAlertCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenAlertsTab),
                    shape = RoundedCornerShape(14.dp),
                    color = PulseAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, PulseAmber.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "แจ้งเตือนโควตา",
                            tint = PulseAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "มีแจ้งเตือนโควตา ${data.unacknowledgedAlertCount} รายการ • แตะเพื่อดู",
                            style = MaterialTheme.typography.labelLarge,
                            color = PulseAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Clean Hero Summary Card
        item {
            CleanHeroSummaryCard(data = data)
        }

        // 3. Direct Action Buttons (No heavy wrapper card)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenManualLog,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("manual_log_action_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "บันทึกการใช้งาน",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("บันทึกใช้งาน", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onOpenLiveProbe,
                        enabled = !probeRunning,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("live_probe_action_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (probeRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = "ทดสอบ API",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (probeRunning) "กำลังวัด…" else "ทดสอบ API",
                            maxLines = 1
                        )
                    }
                }

                // Compact AI Audit Link
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onLaunchDeepThinkingAudit)
                        .testTag("deep_thinking_audit_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = PulseIndigo.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, PulseIndigo.copy(alpha = 0.30f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = "ให้ AI วิเคราะห์โควตา",
                            tint = PulseIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ให้ AI วิเคราะห์โควตาและแนะนำวิธีประหยัด",
                            style = MaterialTheme.typography.labelLarge,
                            color = PulseIndigo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AnimatedVisibility(visible = lastProbeOutput != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ผลทดสอบ API ล่าสุด",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PulseCyan
                                )
                                IconButton(
                                    onClick = onDismissProbeOutput,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "ปิดผลทดสอบ",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = lastProbeOutput.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 4. Multi-Account Overview (ONLY shown when user has 2+ accounts)
        if (data.accountSummaries.size > 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "แยกตามบัญชี (${data.accountSummaries.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "แตะเพื่อกรอง",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(data.accountSummaries, key = { it.account.id }) { summary ->
                AccountHealthRowCard(
                    summary = summary,
                    selected = data.selectedAccountId == summary.account.id,
                    currency = data.profile.currency,
                    thbRate = data.profile.thbRate,
                    onClick = {
                        onSelectAccount(
                            if (data.selectedAccountId == summary.account.id) null else summary.account.id
                        )
                    }
                )
            }
        }

        // 5. Recent Usage History (Clean, non-truncated)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "รายการล่าสุด",
                        tint = PulseCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "รายการล่าสุด",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "ดูกราฟ & ทั้งหมด →",
                    style = MaterialTheme.typography.labelLarge,
                    color = PulseCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewAllHistory)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (data.filteredLogs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ยังไม่มีรายการใช้งาน",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "กด \"บันทึกใช้งาน\" หรือ \"ทดสอบ API\" ด้านบน เพื่อเริ่มนับยอด Token และค่าใช้จ่าย",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(data.filteredLogs.take(5), key = { it.id }) { log ->
                UsageLogFeedCard(
                    log = log,
                    currency = data.profile.currency,
                    thbRate = data.profile.thbRate
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun CleanHeroSummaryCard(data: DashboardUiData) {
    val animatedRemaining by animateFloatAsState(
        targetValue = data.remainingPercent.coerceIn(0f, 100f) / 100f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "quota_ring"
    )
    val statusColor = when (data.healthLevel) {
        QuotaHealthLevel.HEALTHY -> PulseEmerald
        QuotaHealthLevel.WARNING -> PulseAmber
        QuotaHealthLevel.CRITICAL -> PulseRose
    }
    val usedPctRounded = data.usedPercent.roundToInt()
    val remainPctRounded = if (data.usedPercent >= 100f) {
        0
    } else {
        (100 - usedPctRounded).coerceIn(0, 100)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            PulseCyan.copy(alpha = 0.08f),
                            PulseIndigo.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Row: Ring + Clear Today / Month numbers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 11.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                        drawArc(
                            color = Color(0xFF1E293B),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(statusColor, PulseCyan, statusColor)
                            ),
                            startAngle = 135f,
                            sweepAngle = 270f * animatedRemaining,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$remainPctRounded%",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "คงเหลือวันนี้",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Status badge
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "● ${data.healthLevel.thaiLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }

                    // Today Usage
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "ใช้ไปวันนี้",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${formatCompactTokens(data.usedTokensToday)} / ${formatCompactTokens(data.totalDailyTokenLimit)}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PulseCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${data.usedRequestsToday} ครั้ง • ${
                                formatCurrency(
                                    data.spentUsdToday,
                                    data.profile.currency,
                                    data.profile.thbRate
                                )
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Monthly Spend
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "ค่าใช้จ่ายเดือนนี้",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(
                                data.spentUsdMonth,
                                data.profile.currency,
                                data.profile.thbRate
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PulseEmerald,
                            maxLines = 1
                        )
                    }
                }
            }

            // Bottom: 2 Slim, Clean Monthly Progress Rows
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SimpleProgressRow(
                    label = "Token เดือนนี้",
                    valueText = "${formatCompactTokens(data.usedTokensMonth)} / ${formatCompactTokens(data.totalMonthlyTokenQuota)}",
                    percent = data.monthlyTokenUsagePercent
                )
                if (data.totalMonthlyBudgetUsd > 0.0) {
                    SimpleProgressRow(
                        label = "งบเดือนนี้",
                        valueText = "${
                            formatCurrency(
                                data.spentUsdMonth,
                                data.profile.currency,
                                data.profile.thbRate
                            )
                        } / ${
                            formatCurrency(
                                data.totalMonthlyBudgetUsd,
                                data.profile.currency,
                                data.profile.thbRate
                            )
                        }",
                        percent = data.monthlyBudgetUsagePercent
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpleProgressRow(
    label: String,
    valueText: String,
    percent: Float
) {
    val barColor = when {
        percent >= 95f -> PulseRose
        percent >= 80f -> PulseAmber
        else -> PulseCyan
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label ($valueText)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${percent.roundToInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = barColor
            )
        }
        LinearProgressIndicator(
            progress = { (percent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = Color(0xFF1E293B)
        )
    }
}

@Composable
private fun AccountFilterPill(
    label: String,
    dotColor: Color,
    selected: Boolean,
    warningBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) dotColor.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) dotColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (warningBadge) PulseAmber else dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountHealthRowCard(
    summary: AccountHealthSummary,
    selected: Boolean,
    currency: String,
    thbRate: Double,
    onClick: () -> Unit
) {
    val accent = accountAccentColor(summary.account.accentColor)
    val progressColor = when (summary.statusLevel) {
        QuotaHealthLevel.HEALTHY -> accent
        QuotaHealthLevel.WARNING -> PulseAmber
        QuotaHealthLevel.CRITICAL -> PulseRose
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = summary.account.label,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = planDisplayName(summary.account.planTier),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "เหลือ ${summary.remainingPercent.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = progressColor
                    )
                    Text(
                        text = formatCurrency(summary.spentUsdMonth, currency, thbRate),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (summary.tokenUsagePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "วันนี้ ${formatCompactTokens(summary.usedTokensToday)} / ${formatCompactTokens(summary.account.dailyTokenLimit)} tok",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${summary.usedRequestsToday} ครั้ง",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun UsageLogFeedCard(
    log: UsageLog,
    currency: String,
    thbRate: Double,
    onDelete: (() -> Unit)? = null
) {
    val timeText = log.createdAt?.toDate()?.let { date ->
        SimpleDateFormat("dd/MM HH:mm", Locale.US).format(date)
    } ?: log.dayKey

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PulseCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = log.modelName,
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PulseIndigo.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = sourceDisplayName(log.sourceType),
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseIndigo,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = formatCurrency(log.costUsd, currency, thbRate),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = PulseEmerald
                )
            }

            if (!log.note.isNullOrBlank()) {
                Text(
                    text = log.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatCompactTokens(log.totalTokens)} tok (${formatCompactTokens(log.inputTokens)} in / ${formatCompactTokens(log.outputTokens)} out)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "ลบรายการนี้",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
