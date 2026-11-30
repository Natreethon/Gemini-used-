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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.components.DailyUsageTrendChart
import com.example.ui.components.MonthlyQuotaMilestoneBar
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
        // Header Row with live pulse indicator & currency switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(PulseEmerald)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LIVE TELEMETRY • ${data.accounts.size} บัญชี",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseEmerald
                        )
                    }
                    Text(
                        text = "Gemini Pulse",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                FilledTonalButton(
                    onClick = onToggleCurrency,
                    modifier = Modifier.testTag("toggle_currency_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CurrencyExchange,
                        contentDescription = "สลับสกุลเงิน",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = data.profile.currency,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Multi-Account Switcher Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccountFilterPill(
                    label = "ทุกบัญชี (${data.accounts.size})",
                    dotColor = PulseCyan,
                    selected = data.selectedAccountId == null,
                    onClick = { onSelectAccount(null) },
                    modifier = Modifier.testTag("filter_all_accounts")
                )
                data.accountSummaries.forEach { summary ->
                    AccountFilterPill(
                        label = summary.account.label,
                        dotColor = accountAccentColor(summary.account.accentColor),
                        selected = data.selectedAccountId == summary.account.id,
                        warningBadge = summary.statusLevel != QuotaHealthLevel.HEALTHY,
                        onClick = { onSelectAccount(summary.account.id) }
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenAddAccount)
                        .testTag("quick_add_account_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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
                            text = "เพิ่มบัญชี",
                            style = MaterialTheme.typography.labelLarge,
                            color = PulseCyan
                        )
                    }
                }
            }
        }

        // Active Quota Warning Banner
        if (data.healthLevel != QuotaHealthLevel.HEALTHY || data.unacknowledgedAlertCount > 0) {
            item {
                val isCritical = data.healthLevel == QuotaHealthLevel.CRITICAL
                val bannerColor = if (isCritical) PulseRose else PulseAmber
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenAlertsTab),
                    shape = RoundedCornerShape(16.dp),
                    color = bannerColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isCritical) Icons.Rounded.WarningAmber else Icons.Rounded.NotificationsActive,
                            contentDescription = "แจ้งเตือนโควตา",
                            tint = bannerColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCritical) "โควตาใกล้หมดระดับวิกฤต!" else "มีการแจ้งเตือนโควตา (${data.unacknowledgedAlertCount})",
                                style = MaterialTheme.typography.titleMedium,
                                color = bannerColor
                            )
                            Text(
                                text = "ใช้โควตาวันนี้ไปแล้ว ${data.usedPercent.toInt()}% • แตะเพื่อดูรายละเอียดและตั้งค่าแจ้งเตือน",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Hero Remaining Quota Ring Card
        item {
            HeroQuotaCard(data = data)
        }

        // 2x2 KPI Telemetry Grid (placed right under Hero for instant readability)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Token ใช้ไปวันนี้",
                        value = formatCompactTokens(data.usedTokensToday),
                        subtitle = "โควตาวันละ ${formatCompactTokens(data.totalDailyTokenLimit)}",
                        accent = PulseCyan,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "คำขอวันนี้",
                        value = "${data.usedRequestsToday} ครั้ง",
                        subtitle = "เหลือ ${data.remainingRequestsToday} / ${data.totalDailyRequestLimit}",
                        accent = PulseIndigo,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "ค่าใช้จ่ายวันนี้",
                        value = formatCurrency(
                            data.spentUsdToday,
                            data.profile.currency,
                            data.profile.thbRate
                        ),
                        subtitle = "เรต ฿${data.profile.thbRate}/USD • Free = ฿0",
                        accent = PulseEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "ค่าใช้จ่ายเดือนนี้",
                        value = formatCurrency(
                            data.spentUsdMonth,
                            data.profile.currency,
                            data.profile.thbRate
                        ),
                        subtitle = "คาดสิ้นเดือน ${
                            formatCurrency(
                                data.projectedMonthEndUsd,
                                data.profile.currency,
                                data.profile.thbRate
                            )
                        }",
                        accent = PulseAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Action Controls: Manual Log + Live API Probe + Deep Thinking Advisor
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "เมนูลัด",
                                tint = PulseCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "บันทึกและวัดการใช้งาน",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "ยอดรวมคำนวณจากการบันทึกเอง, ทดสอบ API และแชท AI ในแอป",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenManualLog,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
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
                                .height(48.dp)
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
                                    contentDescription = "ทดสอบ API สด",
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

                    FilledTonalButton(
                        onClick = onLaunchDeepThinkingAudit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("deep_thinking_audit_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PulseIndigo.copy(alpha = 0.16f),
                            contentColor = PulseIndigo
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = "วิเคราะห์เชิงลึก High Thinking",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ให้ AI ช่วยวิเคราะห์โควตา & ลดค่าใช้จ่าย",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AnimatedVisibility(visible = lastProbeOutput != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ผลการทดสอบ Gemini API ล่าสุด",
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
        }

        // Daily Gemini API Usage Trends Chart (Interactive 7D/14D/30D)
        item {
            DailyUsageTrendChart(
                allDailyBuckets30d = data.dailyBuckets30d,
                currency = data.profile.currency,
                thbRate = data.profile.thbRate,
                userEmail = userEmail,
                scopeLabel = data.selectedAccountLabel
            )
        }

        // Multi-Account Comparison Section
        if (data.accountSummaries.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "สถานะโควตาแยกตามบัญชี (${data.accountSummaries.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "แตะเพื่อกรอง",
                        style = MaterialTheme.typography.bodySmall,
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
                        val next = if (data.selectedAccountId == summary.account.id) null else summary.account.id
                        onSelectAccount(next)
                    }
                )
            }
        }

        // Real-Time Activity History Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "ประวัติเรียลไทม์",
                        tint = PulseCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ประวัติการใช้งานแบบเรียลไทม์",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = "ดูทั้งหมด",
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
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "ยังไม่มีประวัติ",
                            tint = PulseCyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ยังไม่มีประวัติการใช้งาน Gemini API",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "กด \"ยิง API สด\" หรือแชทกับผู้ช่วย AI เพื่อวัด Token จริงแบบเรียลไทม์ หรือบันทึกการใช้งานจากโปรเจกต์ภายนอก",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(data.filteredLogs.take(6), key = { it.id }) { log ->
                UsageLogFeedCard(
                    log = log,
                    currency = data.profile.currency,
                    thbRate = data.profile.thbRate
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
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
        color = if (selected) dotColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) dotColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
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
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HeroQuotaCard(data: DashboardUiData) {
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

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF101C34),
                            Color(0xFF0C1527),
                            Color(0xFF131D38)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Radial Gauge Canvas
                    Box(
                        modifier = Modifier.size(134.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 12.dp.toPx()
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                            // Background track
                            drawArc(
                                color = Color(0xFF1E293B),
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )

                            // Remaining quota arc
                            val sweep = (270f * animatedRemaining).coerceAtLeast(4f)
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(PulseCyan, PulseIndigo, statusColor, PulseCyan)
                                ),
                                startAngle = 135f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }

                        val usedPctRounded = data.usedPercent.roundToInt()
                        val remainPctRounded = if (data.usedPercent >= 100f) {
                            0
                        } else {
                            (100 - usedPctRounded).coerceIn(0, 100)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$remainPctRounded%",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 30.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "โควตาวันนี้คงเหลือ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Right Telemetry Breakdown
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "● ${data.healthLevel.thaiLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = data.selectedAccountLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val usedPctLabel = data.usedPercent.roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "เหลือ ${formatCompactTokens(data.remainingTokensToday)} tokens",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 17.sp
                                ),
                                color = PulseCyan
                            )
                            Text(
                                text = if (usedPctLabel > 100) {
                                    "เกินโควตารายวัน ($usedPctLabel%)"
                                } else {
                                    "ใช้ไปแล้ว $usedPctLabel% ของโควตารายวัน"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (usedPctLabel > 100) PulseRose else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                MonthlyQuotaMilestoneBar(
                    title = "โควตา Token เดือนนี้",
                    monthlyQuotaPercent = data.monthlyTokenUsagePercent,
                    usedLabel = "${formatCompactTokens(data.usedTokensMonth)} tok",
                    limitLabel = "${formatCompactTokens(data.totalMonthlyTokenQuota)} tok"
                )
                if (data.totalMonthlyBudgetUsd > 0.0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    MonthlyQuotaMilestoneBar(
                        title = "งบประมาณเดือนนี้",
                        monthlyQuotaPercent = data.monthlyBudgetUsagePercent,
                        usedLabel = formatCurrency(
                            data.spentUsdMonth,
                            data.profile.currency,
                            data.profile.thbRate
                        ),
                        limitLabel = formatCurrency(
                            data.totalMonthlyBudgetUsd,
                            data.profile.currency,
                            data.profile.thbRate
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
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
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = summary.account.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.account.accountEmail} • ${planDisplayName(summary.account.planTier)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "เหลือ ${summary.remainingPercent.toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = progressColor
                    )
                    Text(
                        text = formatCurrency(summary.spentUsdMonth, currency, thbRate),
                        style = MaterialTheme.typography.labelSmall,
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
                    text = "ใช้ไป ${formatCompactTokens(summary.usedTokensToday)} / ${formatCompactTokens(summary.account.dailyTokenLimit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${summary.usedRequestsToday} req วันนี้",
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
                            style = MaterialTheme.typography.labelMedium,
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
                    text = "${log.accountLabel} • ${formatCompactTokens(log.totalTokens)} tok (${formatCompactTokens(log.inputTokens)} in / ${formatCompactTokens(log.outputTokens)} out)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${log.latencyMs}ms • $timeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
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
