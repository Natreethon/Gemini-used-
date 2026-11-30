package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GeminiAccount
import com.example.data.QuotaAlertEvent
import com.example.data.formatCompactTokens
import com.example.data.formatCurrency
import com.example.data.planDisplayName
import com.example.data.providerDisplayName
import com.example.notifications.MonthlyQuotaMilestone
import com.example.notifications.QuotaNotificationManager
import com.example.ui.components.MonthlyQuotaMilestoneBar
import com.example.ui.components.UserAvatarCircle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.PulseIndigo
import com.example.ui.theme.PulseRose
import com.example.ui.theme.accountAccentColor
import com.example.viewmodel.DashboardUiData
import com.example.widget.GeminiUsageWidgetProvider
import com.example.widget.WidgetUsageSnapshot
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AccountsAndAlertsScreen(
    data: DashboardUiData,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String?,
    onAddAccount: () -> Unit,
    onEditAccount: (GeminiAccount) -> Unit,
    onDeleteAccount: (GeminiAccount) -> Unit,
    onUpdateGlobalAlerts: (enabled: Boolean, defaultThreshold: Long) -> Unit,
    onSelectWidgetAccount: (String) -> Unit,
    onTestMonthlyMilestone: (MonthlyQuotaMilestone) -> Unit,
    onAcknowledgeAlert: (String) -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onSignOut: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(QuotaNotificationManager.hasNotificationPermission(context))
    }
    var thresholdSlider by remember(data.profile.defaultAlertThreshold) {
        mutableFloatStateOf(data.profile.defaultAlertThreshold.toFloat())
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            onShowFeedback("อนุญาตการแจ้งเตือนโควตาแล้ว")
            onTestMonthlyMilestone(MonthlyQuotaMilestone.WARNING_80)
        } else {
            onShowFeedback("ยังไม่ได้รับสิทธิ์แจ้งเตือน สามารถเปิดได้ภายหลังในการตั้งค่าระบบ")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "บัญชี Google, Widget & แจ้งเตือน",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // Google Session & Switch Account Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatarCircle(
                            displayName = userDisplayName,
                            photoUrl = userPhotoUrl,
                            size = 44.dp,
                            showOnlineIndicator = true
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSwitchGoogleAccount,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("switch_google_account_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwitchAccount,
                                contentDescription = "สลับบัญชี Google",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("สลับบัญชี Google", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "ออกจากระบบ",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Monitored Multi-Account Manager Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "บัญชีที่ติดตาม (${data.accounts.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "ติดตามได้หลายบัญชี Google / Gemini API พร้อมกัน",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAddAccount,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("add_account_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "เพิ่มบัญชี",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("เพิ่มบัญชี")
                }
            }
        }

        // Account Cards
        items(data.accountSummaries, key = { it.account.id }) { summary ->
            val acct = summary.account
            val accent = accountAccentColor(acct.accentColor)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = acct.label,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${acct.accountEmail} • ${providerDisplayName(acct.providerType)} • ${planDisplayName(acct.planTier)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onEditAccount(acct) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "แก้ไขบัญชี ${acct.label}",
                                tint = PulseCyan
                            )
                        }
                        if (data.accounts.size > 1) {
                            IconButton(onClick = { onDeleteAccount(acct) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "ลบบัญชี ${acct.label}",
                                    tint = PulseRose
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ลิมิต: ${formatCompactTokens(acct.dailyTokenLimit)} tok/วัน • ${acct.dailyRequestLimit} req/วัน",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "เตือนที่ ${acct.alertThresholdPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (acct.alertsEnabled) PulseAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "งบเดือนนี้: ${
                            formatCurrency(
                                summary.spentUsdMonth,
                                data.profile.currency,
                                data.profile.thbRate
                            )
                        } / ${
                            formatCurrency(
                                acct.monthlyBudgetUsd,
                                data.profile.currency,
                                data.profile.thbRate
                            )
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = PulseEmerald
                    )
                }
            }
        }

        // Android Home Screen Widget Preview & Pin Card
        item {
            WidgetConfigCard(
                snapshot = data.widgetPreview,
                accounts = data.accounts,
                selectedWidgetAccountId = data.profile.selectedWidgetAccountId,
                onSelectWidgetAccount = onSelectWidgetAccount,
                onPinWidget = {
                    val requested = GeminiUsageWidgetProvider.requestPinWidget(context)
                    if (requested) {
                        onShowFeedback("เปิดหน้าต่างยืนยันการปักหมุด Widget บนหน้าจอหลักแล้ว")
                    } else {
                        onShowFeedback("กรุณากดค้างที่หน้าจอหลัก > Widgets > เลือก \"Gemini Usage & API\"")
                    }
                }
            )
        }

        // Quota Alert & Notification Settings Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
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
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "ตั้งค่าแจ้งเตือน",
                                tint = PulseAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ระบบแจ้งเตือนเมื่อโควตาใกล้หมด",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Switch(
                            checked = data.profile.globalAlertsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateGlobalAlerts(enabled, thresholdSlider.toLong())
                            },
                            modifier = Modifier.testTag("global_alerts_switch")
                        )
                    }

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

                    // Explicit 80% & 95% Monthly Quota Local Notification Status Badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (data.reachedMonthly80) PulseAmber.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "เกณฑ์เตือน 80%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PulseAmber
                                )
                                Text(
                                    text = if (data.reachedMonthly80) "ถึงเกณฑ์แล้ว (แจ้งเตือนทำงาน)" else "พร้อมแจ้งเตือนอัตโนมัติ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (data.reachedMonthly95) PulseRose.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "เกณฑ์วิกฤต 95%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PulseRose
                                )
                                Text(
                                    text = if (data.reachedMonthly95) "ถึงเกณฑ์แล้ว (แจ้งเตือนวิกฤต)" else "พร้อมแจ้งเตือนอัตโนมัติ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "เกณฑ์แจ้งเตือนรายวันเริ่มต้น: ${thresholdSlider.toInt()}% ของโควตา",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = thresholdSlider,
                            onValueChange = { thresholdSlider = it },
                            onValueChangeFinished = {
                                onUpdateGlobalAlerts(
                                    data.profile.globalAlertsEnabled,
                                    thresholdSlider.toLong()
                                )
                            },
                            valueRange = 50f..95f,
                            steps = 8
                        )
                    }

                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("request_notification_permission_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("เปิดสิทธิ์แจ้งเตือน Android (สำหรับเตือน 80% / 95%)")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTestMonthlyMilestone(MonthlyQuotaMilestone.WARNING_80)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_notification_80_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("ทดสอบเตือน 80%", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTestMonthlyMilestone(MonthlyQuotaMilestone.CRITICAL_95)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_notification_95_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("ทดสอบวิกฤต 95%", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Alert Event History
        if (data.alertEvents.isNotEmpty()) {
            item {
                Text(
                    text = "ประวัติการแจ้งเตือนโควตา (${data.alertEvents.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(data.alertEvents.take(15), key = { it.id }) { event ->
                AlertEventCard(
                    event = event,
                    onAcknowledge = { onAcknowledgeAlert(event.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun WidgetConfigCard(
    snapshot: WidgetUsageSnapshot,
    accounts: List<GeminiAccount>,
    selectedWidgetAccountId: String,
    onSelectWidgetAccount: (String) -> Unit,
    onPinWidget: () -> Unit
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = "Android Widget",
                    tint = PulseCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Android Home Screen Widget",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Live Visual Preview of Home Screen Widget
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0B1220), Color(0xFF111C35))
                        )
                    )
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✦ Gemini Pulse",
                            style = MaterialTheme.typography.labelLarge,
                            color = PulseCyan
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF1E3A5F)
                        ) {
                            Text(
                                text = snapshot.accountTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${snapshot.remainingPercent}%",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 28.sp
                                ),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "เหลือ ${snapshot.remainingTokensLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            text = snapshot.statusLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = PulseEmerald
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (snapshot.usedPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = PulseCyan,
                        trackColor = Color(0xFF1E293B)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetPreviewStat("API ใช้ไปวันนี้", snapshot.usedTokensTodayLabel, Color.White, Modifier.weight(1f))
                        WidgetPreviewStat("คำขอวันนี้", snapshot.requestsTodayLabel, PulseCyan, Modifier.weight(1f))
                        WidgetPreviewStat("ค่าใช้จ่ายเดือนนี้", snapshot.monthCostLabel, PulseIndigo, Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = "เลือกบัญชีที่จะแสดงบน Widget:",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedWidgetAccountId.isBlank(),
                    onClick = { onSelectWidgetAccount("") },
                    label = { Text("ทุกบัญชีรวมกัน") }
                )
                accounts.forEach { acct ->
                    FilterChip(
                        selected = selectedWidgetAccountId == acct.id,
                        onClick = { onSelectWidgetAccount(acct.id) },
                        label = { Text(acct.label) }
                    )
                }
            }

            Button(
                onClick = onPinWidget,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pin_widget_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "ปักหมุด Widget",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("ปักหมุด Widget ไปหน้าจอหลัก")
            }
        }
    }
}

@Composable
private fun WidgetPreviewStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF162238))
            .padding(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = Color(0xFF94A3B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AlertEventCard(
    event: QuotaAlertEvent,
    onAcknowledge: () -> Unit
) {
    val badgeColor = when (event.severity) {
        "CRITICAL" -> PulseRose
        "BUDGET" -> PulseIndigo
        else -> PulseAmber
    }
    val timeText = event.createdAt?.toDate()?.let { date ->
        SimpleDateFormat("dd/MM HH:mm", Locale.US).format(date)
    } ?: ""

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (event.acknowledged) MaterialTheme.colorScheme.outlineVariant else badgeColor.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${event.severity} • ${event.usagePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = event.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (!event.acknowledged) {
                TextButton(onClick = onAcknowledge) {
                    Text("รับทราบ")
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "รับทราบแล้ว",
                    tint = PulseEmerald,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(20.dp)
                )
            }
        }
    }
}
