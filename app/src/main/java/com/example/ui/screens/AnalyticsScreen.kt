package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GeminiModelCatalog
import com.example.data.ModelCostBreakdown
import com.example.data.formatCompactTokens
import com.example.data.formatCurrency
import com.example.ui.components.DailyUsageTrendChart
import com.example.ui.components.MonthlyQuotaMilestoneBar
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.PulseIndigo
import com.example.viewmodel.DashboardUiData

@Composable
fun AnalyticsScreen(
    data: DashboardUiData,
    userEmail: String,
    onSelectAccount: (String?) -> Unit,
    onToggleCurrency: () -> Unit,
    onOpenManualLog: () -> Unit,
    onDeleteLog: (String) -> Unit
) {
    var selectedModelFilter by remember { mutableStateOf<String?>(null) }

    val visibleLogs = remember(data.filteredLogs, selectedModelFilter) {
        if (selectedModelFilter == null) data.filteredLogs
        else data.filteredLogs.filter { it.modelName == selectedModelFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "กราฟวิเคราะห์ & ค่าใช้จ่าย",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "ขอบเขต: ${data.selectedAccountLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onToggleCurrency,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CurrencyExchange,
                            contentDescription = "สกุลเงิน",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(data.profile.currency)
                    }
                    FilledTonalButton(
                        onClick = onOpenManualLog,
                        modifier = Modifier.testTag("analytics_add_log_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "เพิ่มบันทึก",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Account Scope Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = data.selectedAccountId == null,
                    onClick = { onSelectAccount(null) },
                    label = { Text("ทุกบัญชี (${data.accounts.size})") }
                )
                data.accounts.forEach { acct ->
                    FilterChip(
                        selected = data.selectedAccountId == acct.id,
                        onClick = { onSelectAccount(acct.id) },
                        label = { Text(acct.label) }
                    )
                }
            }
        }

        // Interactive Daily Gemini API Usage Trends Chart (7D / 14D / 30D, Composed / Area / Stacked Bar)
        item {
            DailyUsageTrendChart(
                allDailyBuckets30d = data.dailyBuckets30d,
                currency = data.profile.currency,
                thbRate = data.profile.thbRate,
                userEmail = userEmail,
                scopeLabel = data.selectedAccountLabel
            )
        }

        // Monthly Quota 80% / 95% Threshold Tracking Card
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
                    Text(
                        text = "ติดตามโควตารายเดือน (แจ้งเตือนอัตโนมัติที่ 80% & 95%)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    MonthlyQuotaMilestoneBar(
                        title = "โควตา Token เดือนนี้",
                        monthlyQuotaPercent = data.monthlyTokenUsagePercent,
                        usedLabel = "${formatCompactTokens(data.usedTokensMonth)} tok",
                        limitLabel = "${formatCompactTokens(data.totalMonthlyTokenQuota)} tok"
                    )
                    if (data.totalMonthlyBudgetUsd > 0.0) {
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

        // Detailed Monthly Cost Summary Card
        item {
            DetailedCostSummaryCard(
                data = data,
                selectedModelFilter = selectedModelFilter,
                onSelectModel = { model ->
                    selectedModelFilter = if (selectedModelFilter == model) null else model
                }
            )
        }

        // Full Real-Time Usage Log Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "บันทึกการใช้งานทั้งหมด (${visibleLogs.size})",
                    style = MaterialTheme.typography.titleLarge
                )
                if (selectedModelFilter != null) {
                    Text(
                        text = "ล้างตัวกรอง",
                        style = MaterialTheme.typography.labelLarge,
                        color = PulseCyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedModelFilter = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (visibleLogs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "ยังไม่มีรายการใช้งานในช่วงนี้ แตะปุ่ม + ด้านบนหรือทดสอบ API สดเพื่อเริ่มเก็บสถิติรายวัน",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(visibleLogs, key = { it.id }) { log ->
                UsageLogFeedCard(
                    log = log,
                    currency = data.profile.currency,
                    thbRate = data.profile.thbRate,
                    onDelete = { onDeleteLog(log.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun DetailedCostSummaryCard(
    data: DashboardUiData,
    selectedModelFilter: String?,
    onSelectModel: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = "สรุปค่าใช้จ่าย",
                        tint = PulseIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("สรุปค่าใช้จ่ายโดยละเอียด (เดือนนี้)", style = MaterialTheme.typography.titleMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "ใช้จ่ายสะสมเดือนนี้",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(
                                data.spentUsdMonth,
                                data.profile.currency,
                                data.profile.thbRate
                            ),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                            color = PulseEmerald
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "คาดการณ์สิ้นเดือน",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(
                                data.projectedMonthEndUsd,
                                data.profile.currency,
                                data.profile.thbRate
                            ),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                            color = PulseAmber
                        )
                    }
                }
            }

            if (data.modelBreakdown.isEmpty()) {
                Text(
                    text = "ยังไม่มีข้อมูลค่าใช้จ่ายแยกตามโมเดลในเดือนนี้",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    data.modelBreakdown.forEach { item ->
                        ModelCostBreakdownRow(
                            item = item,
                            currency = data.profile.currency,
                            thbRate = data.profile.thbRate,
                            selected = selectedModelFilter == item.modelId,
                            onClick = { onSelectModel(item.modelId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelCostBreakdownRow(
    item: ModelCostBreakdown,
    currency: String,
    thbRate: Double,
    selected: Boolean,
    onClick: () -> Unit
) {
    val pricing = GeminiModelCatalog.pricingFor(item.modelId)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) PulseCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = if (selected) BorderStroke(1.dp, PulseCyan) else null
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.modelId} • \$${pricing.inputUsdPerMillion}/\$${pricing.outputUsdPerMillion} ต่อ 1M tok",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatCurrency(item.costUsd, currency, thbRate),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        color = PulseEmerald
                    )
                    Text(
                        text = "${(item.shareFraction * 100).toInt()}% • ${item.requests} req",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { item.shareFraction.coerceIn(0.02f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = PulseIndigo,
                trackColor = MaterialTheme.colorScheme.surface
            )

            Text(
                text = "Input: ${formatCompactTokens(item.inputTokens)} • Output: ${formatCompactTokens(item.outputTokens)} • รวม ${formatCompactTokens(item.totalTokens)} tokens",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
