package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdvisorModelMode
import com.example.data.GeminiAccount
import com.example.data.GeminiModelCatalog
import com.example.data.last7DayKeys
import com.example.data.planDisplayName
import com.example.data.providerDisplayName
import com.example.data.todayDayKey
import com.example.ui.theme.accountAccentColor

@Composable
fun AccountEditorDialog(
    initialAccount: GeminiAccount?,
    defaultEmail: String,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        accountEmail: String,
        providerType: String,
        planTier: String,
        dailyTokenLimit: Long,
        dailyRequestLimit: Long,
        monthlyBudgetUsd: Double,
        alertThresholdPercent: Long,
        alertsEnabled: Boolean,
        accentColor: String
    ) -> Unit
) {
    var label by remember { mutableStateOf(initialAccount?.label ?: "") }
    var email by remember { mutableStateOf(initialAccount?.accountEmail ?: defaultEmail) }
    var providerType by remember { mutableStateOf(initialAccount?.providerType ?: "GEMINI_API") }
    var planTier by remember { mutableStateOf(initialAccount?.planTier ?: "PAY_AS_YOU_GO") }
    var tokenLimitText by remember {
        mutableStateOf((initialAccount?.dailyTokenLimit ?: 1_000_000L).toString())
    }
    var reqLimitText by remember {
        mutableStateOf((initialAccount?.dailyRequestLimit ?: 1_500L).toString())
    }
    var budgetUsdText by remember {
        mutableStateOf((initialAccount?.monthlyBudgetUsd ?: 25.0).toString())
    }
    var threshold by remember {
        mutableFloatStateOf((initialAccount?.alertThresholdPercent ?: 80L).toFloat())
    }
    var alertsEnabled by remember { mutableStateOf(initialAccount?.alertsEnabled ?: true) }
    var accentColor by remember { mutableStateOf(initialAccount?.accentColor ?: "cyan") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val providers = listOf("GEMINI_API", "GEMINI_APP", "VERTEX_AI")
    val plans = listOf("FREE", "PAY_AS_YOU_GO", "AI_PRO", "AI_ULTRA")
    val colors = listOf("cyan", "indigo", "emerald", "amber", "rose")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialAccount == null) "เพิ่มบัญชี Gemini / API" else "แก้ไขบัญชี ${initialAccount.label}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(60); validationError = null },
                    label = { Text("ชื่อเรียกบัญชี (เช่น Work API, Personal Pro)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_label_input")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(160); validationError = null },
                    label = { Text("อีเมล Google / บัญชีโปรเจกต์") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_email_input")
                )

                Text("ประเภทบริการ", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { p ->
                        FilterChip(
                            selected = providerType == p,
                            onClick = { providerType = p },
                            label = { Text(providerDisplayName(p)) }
                        )
                    }
                }

                Text("แพ็กเกจ / แผนการใช้งาน", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    plans.forEach { plan ->
                        FilterChip(
                            selected = planTier == plan,
                            onClick = { planTier = plan },
                            label = { Text(planDisplayName(plan)) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tokenLimitText,
                        onValueChange = { tokenLimitText = it.filter(Char::isDigit).take(10) },
                        label = { Text("โควตา Token/วัน") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = reqLimitText,
                        onValueChange = { reqLimitText = it.filter(Char::isDigit).take(7) },
                        label = { Text("คำขอ/วัน") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = budgetUsdText,
                    onValueChange = { budgetUsdText = it.take(10) },
                    label = { Text("งบประมาณรายเดือน (USD)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "แจ้งเตือนเมื่อใช้ถึง ${threshold.toInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Switch(
                            checked = alertsEnabled,
                            onCheckedChange = { alertsEnabled = it }
                        )
                    }
                    Slider(
                        value = threshold,
                        onValueChange = { threshold = it },
                        valueRange = 50f..98f,
                        steps = 23
                    )
                }

                Text("สีประจำบัญชี", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    colors.forEach { key ->
                        val color = accountAccentColor(key)
                        val selected = accentColor == key
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, Color.White, CircleShape)
                                    } else Modifier
                                )
                                .clickable { accentColor = key }
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanLabel = label.trim()
                    val cleanEmail = email.trim()
                    val tokenLimit = tokenLimitText.toLongOrNull() ?: 1_000_000L
                    val reqLimit = reqLimitText.toLongOrNull() ?: 1_500L
                    val budgetUsd = budgetUsdText.toDoubleOrNull() ?: 25.0
                    when {
                        cleanLabel.isEmpty() -> validationError = "กรุณาระบุชื่อเรียกบัญชี"
                        cleanEmail.length < 3 -> validationError = "กรุณาระบุอีเมลบัญชี"
                        tokenLimit < 1_000L -> validationError = "โควตา Token/วัน ต้องอย่างน้อย 1,000"
                        reqLimit < 10L -> validationError = "โควตาคำขอ/วัน ต้องอย่างน้อย 10"
                        budgetUsd < 0.0 -> validationError = "งบประมาณต้องไม่ติดลบ"
                        else -> {
                            onSave(
                                cleanLabel,
                                cleanEmail,
                                providerType,
                                planTier,
                                tokenLimit,
                                reqLimit,
                                budgetUsd,
                                threshold.toLong(),
                                alertsEnabled,
                                accentColor
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_account_button")
            ) {
                Text("บันทึกบัญชี")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        }
    )
}

@Composable
fun ManualUsageLogDialog(
    accounts: List<GeminiAccount>,
    defaultAccountId: String?,
    onDismiss: () -> Unit,
    onSubmit: (
        accountId: String,
        modelName: String,
        inputTokens: Long,
        outputTokens: Long,
        latencyMs: Long,
        dayKey: String,
        note: String?
    ) -> Unit
) {
    var selectedAccountId by remember {
        mutableStateOf(defaultAccountId ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var selectedModel by remember { mutableStateOf(GeminiModelCatalog.models.first().modelId) }
    var inputText by remember { mutableStateOf("12500") }
    var outputText by remember { mutableStateOf("3800") }
    var latencyText by remember { mutableStateOf("840") }
    var selectedDayKey by remember { mutableStateOf(todayDayKey()) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val dayChoices = remember { last7DayKeys().reversed() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("บันทึกการใช้งาน Gemini API", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("เลือกบัญชี", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { acct ->
                        FilterChip(
                            selected = selectedAccountId == acct.id,
                            onClick = { selectedAccountId = acct.id },
                            label = { Text(acct.label) }
                        )
                    }
                }

                Text("โมเดล Gemini", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeminiModelCatalog.models.forEach { m ->
                        FilterChip(
                            selected = selectedModel == m.modelId,
                            onClick = { selectedModel = m.modelId },
                            label = { Text(m.modelId) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Input Tokens") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = outputText,
                        onValueChange = { outputText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Output Tokens") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = latencyText,
                    onValueChange = { latencyText = it.filter(Char::isDigit).take(6) },
                    label = { Text("ความหน่วง Latency (ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("วันที่ใช้งาน", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dayChoices.forEach { (key, shortLabel) ->
                        FilterChip(
                            selected = selectedDayKey == key,
                            onClick = { selectedDayKey = key },
                            label = { Text(if (key == todayDayKey()) "วันนี้" else shortLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("หมายเหตุ / ชื่อ Endpoint (ไม่บังคับ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val inTok = inputText.toLongOrNull() ?: 0L
                    val outTok = outputText.toLongOrNull() ?: 0L
                    val lat = latencyText.toLongOrNull() ?: 0L
                    if (selectedAccountId.isBlank()) {
                        errorMsg = "กรุณาเลือกบัญชี"
                    } else if (inTok + outTok <= 0L) {
                        errorMsg = "จำนวน Token รวมต้องมากกว่า 0"
                    } else {
                        onSubmit(
                            selectedAccountId,
                            selectedModel,
                            inTok,
                            outTok,
                            lat,
                            selectedDayKey,
                            note.trim().ifBlank { null }
                        )
                    }
                },
                modifier = Modifier.testTag("submit_manual_log_button")
            ) {
                Text("บันทึกเข้าแดชบอร์ด")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        }
    )
}

@Composable
fun LiveApiProbeDialog(
    targetAccountLabel: String,
    onDismiss: () -> Unit,
    onRunProbe: (AdvisorModelMode, String) -> Unit
) {
    var selectedMode by remember { mutableStateOf(AdvisorModelMode.FAST) }
    var prompt by remember {
        mutableStateOf("สรุปเทคนิคการประหยัด Gemini API Token ให้ได้มากที่สุด 3 ข้อแบบกระชับ")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("ทดสอบเรียก Gemini API สด", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "บันทึก Token & ค่าใช้จ่ายจริงเข้าสู่บัญชี: $targetAccountLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text("เลือกโมเดลทดสอบ", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdvisorModelMode.entries.forEach { mode ->
                        val selected = selectedMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedMode = mode }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = mode.displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.modelId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = mode.shortBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Prompt ทดสอบ") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (prompt.isNotBlank()) {
                        onRunProbe(selectedMode, prompt.trim())
                    }
                },
                modifier = Modifier.testTag("run_live_probe_button")
            ) {
                Text("ยิง API และวัดผลจริง")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ยกเลิก") }
        }
    )
}
