package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountHealthSummary
import com.example.data.AdvisorModelMode
import com.example.data.ChatTurn
import com.example.data.DailyUsageBucket
import com.example.data.GeminiAccount
import com.example.data.GeminiAiService
import com.example.data.GeminiModelCatalog
import com.example.data.ModelCostBreakdown
import com.example.data.QuotaAlertEvent
import com.example.data.QuotaHealthLevel
import com.example.data.UsageLog
import com.example.data.UsageRepository
import com.example.data.UserProfile
import com.example.data.currentMonthDaysCount
import com.example.data.currentMonthPrefix
import com.example.data.formatCompactTokens
import com.example.data.formatCurrency
import com.example.data.lastNDaysKeys
import com.example.data.todayDayKey
import com.example.notifications.MonthlyQuotaMilestone
import com.example.widget.WidgetUsageSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private const val VM_TAG = "GeminiPulseVM"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface DashboardStreamState {
    data object Loading : DashboardStreamState
    data class Ready(val data: DashboardUiData) : DashboardStreamState
    data class Error(val message: String) : DashboardStreamState
}

data class DashboardUiData(
    val profile: UserProfile,
    val accounts: List<GeminiAccount>,
    val accountSummaries: List<AccountHealthSummary>,
    val selectedAccountId: String?, // null = All Accounts
    val selectedAccountLabel: String,
    val totalDailyTokenLimit: Long,
    val usedTokensToday: Long,
    val remainingTokensToday: Long,
    val remainingPercent: Float,
    val usedPercent: Float,
    val totalDailyRequestLimit: Long,
    val usedRequestsToday: Int,
    val remainingRequestsToday: Int,
    val totalMonthlyBudgetUsd: Double,
    val totalMonthlyTokenQuota: Long,
    val usedTokensMonth: Long,
    val monthlyTokenUsagePercent: Float,
    val monthlyBudgetUsagePercent: Float,
    val monthlyQuotaPercent: Float,
    val reachedMonthly80: Boolean,
    val reachedMonthly95: Boolean,
    val spentUsdToday: Double,
    val spentUsdMonth: Double,
    val projectedMonthEndUsd: Double,
    val healthLevel: QuotaHealthLevel,
    val dailyBuckets: List<DailyUsageBucket>,
    val dailyBuckets30d: List<DailyUsageBucket>,
    val modelBreakdown: List<ModelCostBreakdown>,
    val filteredLogs: List<UsageLog>,
    val allLogsCount: Int,
    val alertEvents: List<QuotaAlertEvent>,
    val unacknowledgedAlertCount: Int,
    val widgetPreview: WidgetUsageSnapshot
)

data class AdvisorMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val modelId: String? = null,
    val highThinking: Boolean = false,
    val totalTokens: Long? = null,
    val costUsd: Double? = null,
    val latencyMs: Long? = null,
    val streaming: Boolean = false
)

data class AdvisorUiState(
    val selectedMode: AdvisorModelMode = AdvisorModelMode.GENERAL,
    val messages: List<AdvisorMessage> = listOf(
        AdvisorMessage(
            isUser = false,
            text = "สวัสดีครับ! ผมคือผู้ช่วย Gemini FinOps ประจำ Gemini Pulse\n\nผมสามารถวิเคราะห์โควตาคงเหลือ เปรียบเทียบค่าใช้จ่ายรายโมเดลข้ามหลายบัญชี และเปิดโหมด High Thinking (gemini-4-carbon) เพื่อวางแผนประหยัดงบ API เชิงลึกให้คุณได้ทันทีครับ\n\nทุกคำถามที่คุณคุยกับผมจะถูกวัดจำนวน Token และบันทึกเข้าสู่ Dashboard แบบเรียลไทม์อัตโนมัติ",
            modelId = AdvisorModelMode.GENERAL.modelId
        )
    ),
    val busy: Boolean = false,
    val errorMessage: String? = null
)

data class ActionBanner(
    val message: String,
    val isError: Boolean = false
)

class GeminiPulseViewModel(
    private val repository: UsageRepository,
    private val aiService: GeminiAiService,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    private val onSyncWidgetSnapshot: (WidgetUsageSnapshot) -> Unit,
    private val onPostQuotaAlert: (
        accountId: String,
        severity: String,
        title: String,
        body: String,
        bypassCooldown: Boolean
    ) -> Unit,
    private val onPostMonthlyMilestone: (
        monthKey: String,
        accountId: String,
        accountLabel: String,
        milestone: MonthlyQuotaMilestone,
        actualPercent: Int,
        detailText: String,
        isTest: Boolean
    ) -> Boolean
) : ViewModel() {

    private val recordedMonthlyFirestoreAlerts = mutableSetOf<String>()

    private val _selectedAccountId = MutableStateFlow<String?>(null)
    val selectedAccountId: StateFlow<String?> = _selectedAccountId.asStateFlow()

    private val _currentDayKey = MutableStateFlow(todayDayKey())

    private val _advisorState = MutableStateFlow(AdvisorUiState())
    val advisorState: StateFlow<AdvisorUiState> = _advisorState.asStateFlow()

    private val _actionBanner = MutableStateFlow<ActionBanner?>(null)
    val actionBanner: StateFlow<ActionBanner?> = _actionBanner.asStateFlow()

    private val _probeRunning = MutableStateFlow(false)
    val probeRunning: StateFlow<Boolean> = _probeRunning.asStateFlow()

    private val _lastProbeOutput = MutableStateFlow<String?>(null)
    val lastProbeOutput: StateFlow<String?> = _lastProbeOutput.asStateFlow()

    val dashboardState: StateFlow<DashboardStreamState> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeAccounts(currentUserId),
        repository.observeUsageLogs(currentUserId),
        repository.observeAlertEvents(currentUserId),
        _selectedAccountId
    ) { profileOpt, accounts, logs, alerts, selectedId ->
        val profile = profileOpt ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = userDisplayName,
            email = userEmail
        )
        val validSelectedId = selectedId?.takeIf { id -> accounts.any { it.id == id } }
        val data = buildDashboardData(profile, accounts, logs, alerts, validSelectedId)
        onSyncWidgetSnapshot(data.widgetPreview)
        evaluateReactiveMonthlyMilestones(data)
        DashboardStreamState.Ready(data) as DashboardStreamState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(VM_TAG, "Error observing dashboard streams", root)
            emit(
                DashboardStreamState.Error(
                    root.localizedMessage ?: "ไม่สามารถซิงก์ข้อมูลจาก Firestore ได้"
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DashboardStreamState.Loading
        )

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfileAndPrimaryAccount(
                userId = currentUserId,
                displayName = userDisplayName,
                email = userEmail
            )
            result.onFailure { err ->
                _actionBanner.value = ActionBanner(
                    message = err.localizedMessage ?: "ไม่สามารถตั้งค่าบัญชีเริ่มต้นได้",
                    isError = true
                )
            }
        }
        // Automatically refresh "today" metrics if the app stays open across midnight
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                val latestDay = todayDayKey()
                if (_currentDayKey.value != latestDay) {
                    _currentDayKey.value = latestDay
                }
            }
        }
    }

    fun selectAccountFilter(accountId: String?) {
        _selectedAccountId.value = accountId
    }

    fun dismissBanner() {
        _actionBanner.value = null
    }

    fun clearProbeOutput() {
        _lastProbeOutput.value = null
    }

    fun toggleCurrency() {
        val current = (dashboardState.value as? DashboardStreamState.Ready)?.data?.profile ?: return
        val next = if (current.currency == "THB") "USD" else "THB"
        viewModelScope.launch {
            repository.updateUserPreferences(userId = currentUserId, currency = next)
                .onSuccess {
                    _actionBanner.value = ActionBanner("เปลี่ยนสกุลเงินเป็น $next แล้ว")
                }
                .onFailure { err ->
                    _actionBanner.value = ActionBanner(
                        err.localizedMessage ?: "อัปเดตสกุลเงินไม่สำเร็จ",
                        isError = true
                    )
                }
        }
    }

    fun updateGlobalAlertSettings(enabled: Boolean, defaultThreshold: Long) {
        viewModelScope.launch {
            repository.updateUserPreferences(
                userId = currentUserId,
                globalAlertsEnabled = enabled,
                defaultAlertThreshold = defaultThreshold
            ).onFailure { err ->
                _actionBanner.value = ActionBanner(
                    err.localizedMessage ?: "อัปเดตการตั้งค่าการแจ้งเตือนไม่สำเร็จ",
                    isError = true
                )
            }
        }
    }

    fun setWidgetAccountScope(accountId: String) {
        viewModelScope.launch {
            repository.updateUserPreferences(
                userId = currentUserId,
                selectedWidgetAccountId = accountId
            ).onSuccess {
                _actionBanner.value = ActionBanner("อัปเดตขอบเขตบัญชีสำหรับ Widget หน้าจอหลักแล้ว")
            }.onFailure { err ->
                _actionBanner.value = ActionBanner(
                    err.localizedMessage ?: "บันทึกการตั้งค่า Widget ไม่สำเร็จ",
                    isError = true
                )
            }
        }
    }

    fun addAccount(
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
    ) {
        viewModelScope.launch {
            repository.createAccount(
                userId = currentUserId,
                label = label,
                accountEmail = accountEmail,
                providerType = providerType,
                planTier = planTier,
                dailyTokenLimit = dailyTokenLimit,
                dailyRequestLimit = dailyRequestLimit,
                monthlyBudgetUsd = monthlyBudgetUsd,
                alertThresholdPercent = alertThresholdPercent,
                alertsEnabled = alertsEnabled,
                accentColor = accentColor
            ).onSuccess { newId ->
                _selectedAccountId.value = newId
                _actionBanner.value = ActionBanner("เพิ่มบัญชี \"$label\" เรียบร้อยแล้ว")
            }.onFailure { err ->
                _actionBanner.value = ActionBanner(
                    err.localizedMessage ?: "เพิ่มบัญชีไม่สำเร็จ",
                    isError = true
                )
            }
        }
    }

    fun updateAccount(
        accountId: String,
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
    ) {
        viewModelScope.launch {
            repository.updateAccount(
                userId = currentUserId,
                accountId = accountId,
                label = label,
                accountEmail = accountEmail,
                providerType = providerType,
                planTier = planTier,
                dailyTokenLimit = dailyTokenLimit,
                dailyRequestLimit = dailyRequestLimit,
                monthlyBudgetUsd = monthlyBudgetUsd,
                alertThresholdPercent = alertThresholdPercent,
                alertsEnabled = alertsEnabled,
                accentColor = accentColor
            ).onSuccess {
                _actionBanner.value = ActionBanner("บันทึกการตั้งค่าบัญชี \"$label\" แล้ว")
            }.onFailure { err ->
                _actionBanner.value = ActionBanner(
                    err.localizedMessage ?: "อัปเดตบัญชีไม่สำเร็จ",
                    isError = true
                )
            }
        }
    }

    fun deleteAccount(account: GeminiAccount) {
        val currentAccounts =
            (dashboardState.value as? DashboardStreamState.Ready)?.data?.accounts.orEmpty()
        if (currentAccounts.size <= 1) {
            _actionBanner.value = ActionBanner(
                "ต้องมีบัญชีอย่างน้อย 1 บัญชีสำหรับการติดตามโควตา",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            repository.deleteAccount(currentUserId, account.id)
                .onSuccess {
                    if (_selectedAccountId.value == account.id) {
                        _selectedAccountId.value = null
                    }
                    _actionBanner.value = ActionBanner("ลบบัญชี \"${account.label}\" แล้ว")
                }
                .onFailure { err ->
                    _actionBanner.value = ActionBanner(
                        err.localizedMessage ?: "ลบบัญชีไม่สำเร็จ",
                        isError = true
                    )
                }
        }
    }

    fun logManualUsage(
        accountId: String,
        modelName: String,
        inputTokens: Long,
        outputTokens: Long,
        latencyMs: Long,
        dayKey: String,
        note: String?
    ) {
        val ready = (dashboardState.value as? DashboardStreamState.Ready)?.data ?: return
        val account = ready.accounts.firstOrNull { it.id == accountId } ?: return
        viewModelScope.launch {
            val result = repository.recordUsageLog(
                userId = currentUserId,
                accountId = account.id,
                accountLabel = account.label,
                modelName = modelName,
                sourceType = "MANUAL_LOG",
                inputTokens = inputTokens,
                outputTokens = outputTokens,
                latencyMs = latencyMs,
                dayKey = dayKey,
                note = note
            )
            result.onSuccess {
                _actionBanner.value = ActionBanner(
                    "บันทึกการใช้งาน ${formatCompactTokens(inputTokens + outputTokens)} tokens ให้ ${account.label} แล้ว"
                )
                evaluateQuotaAlertAfterWrite(
                    readyData = ready,
                    account = account,
                    addedTokensToday = if (dayKey == todayDayKey()) inputTokens + outputTokens else 0L,
                    addedCostUsd = GeminiModelCatalog.calculateCostUsd(
                        modelName,
                        inputTokens,
                        outputTokens
                    )
                )
            }.onFailure { err ->
                _actionBanner.value = ActionBanner(
                    err.localizedMessage ?: "บันทึกข้อมูลการใช้งานไม่สำเร็จ",
                    isError = true
                )
            }
        }
    }

    fun deleteUsageLog(logId: String) {
        viewModelScope.launch {
            repository.deleteUsageLog(currentUserId, logId)
                .onFailure { err ->
                    _actionBanner.value = ActionBanner(
                        err.localizedMessage ?: "ลบประวัติการใช้งานไม่สำเร็จ",
                        isError = true
                    )
                }
        }
    }

    fun acknowledgeAlert(alertId: String) {
        viewModelScope.launch {
            repository.acknowledgeAlert(currentUserId, alertId)
        }
    }

    fun triggerTestQuotaNotification() {
        triggerTestMonthlyMilestoneNotification(MonthlyQuotaMilestone.WARNING_80)
    }

    fun triggerTestMonthlyMilestoneNotification(milestone: MonthlyQuotaMilestone) {
        val ready = (dashboardState.value as? DashboardStreamState.Ready)?.data
        val targetSummary = ready?.accountSummaries?.firstOrNull { it.account.id == _selectedAccountId.value }
            ?: ready?.accountSummaries?.firstOrNull()
        val label = targetSummary?.account?.label ?: "บัญชีหลัก"
        val accountId = targetSummary?.account?.id ?: "test_account"
        val monthKey = currentMonthPrefix()
        val detail = if (milestone == MonthlyQuotaMilestone.CRITICAL_95) {
            "บัญชี $label ใช้โควตารายเดือนถึง 95% แล้ว กรุณาตรวจสอบหรือสลับไปใช้โมเดล Flash-Lite เพื่อป้องกันโควตาเต็ม"
        } else {
            "บัญชี $label ใช้โควตารายเดือนถึง 80% แล้ว เหลือโควตาอีก 20% สำหรับเดือนนี้"
        }

        val posted = onPostMonthlyMilestone(
            monthKey,
            accountId,
            label,
            milestone,
            milestone.thresholdPercent,
            detail,
            true
        )

        if (targetSummary != null) {
            viewModelScope.launch {
                repository.recordAlertEvent(
                    userId = currentUserId,
                    accountId = targetSummary.account.id,
                    accountLabel = targetSummary.account.label,
                    severity = milestone.severity,
                    usagePercent = milestone.thresholdPercent.toLong(),
                    message = "[ทดสอบ ${milestone.thresholdPercent}%] $detail"
                )
            }
        }
        _actionBanner.value = ActionBanner(
            if (posted) {
                "ส่งการแจ้งเตือนทดสอบโควตารายเดือน ${milestone.thresholdPercent}% เรียบร้อยแล้ว"
            } else {
                "บันทึกเหตุการณ์ทดสอบ ${milestone.thresholdPercent}% แล้ว (กรุณาอนุญาตสิทธิ์แจ้งเตือน Android เพื่อแสดงบนแถบสถานะ)"
            }
        )
    }

    private fun evaluateReactiveMonthlyMilestones(data: DashboardUiData) {
        if (!data.profile.globalAlertsEnabled) return
        val monthKey = currentMonthPrefix()

        data.accountSummaries.forEach { summary ->
            val acct = summary.account
            if (!acct.alertsEnabled) return@forEach

            val actualPct = summary.monthlyQuotaPercent.toInt()
            val milestonesToCheck = buildList {
                if (actualPct >= 80) add(MonthlyQuotaMilestone.WARNING_80)
                if (actualPct >= 95) add(MonthlyQuotaMilestone.CRITICAL_95)
            }

            milestonesToCheck.forEach { milestone ->
                val detail = "ใช้โควตารายเดือนไปแล้ว $actualPct% (${formatCompactTokens(summary.usedTokensMonth)} / ${formatCompactTokens(summary.monthlyTokenQuota)} tok • งบ ${
                    formatCurrency(summary.spentUsdMonth, data.profile.currency, data.profile.thbRate)
                })"
                val newlyNotified = onPostMonthlyMilestone(
                    monthKey,
                    acct.id,
                    acct.label,
                    milestone,
                    actualPct,
                    detail,
                    false
                )
                val dedupKey = "${monthKey}_${acct.id}_${milestone.thresholdPercent}"
                val alreadyInHistory = data.alertEvents.any { ev ->
                    ev.accountId == acct.id &&
                        ev.severity == milestone.severity &&
                        ev.usagePercent >= milestone.thresholdPercent &&
                        ev.message.contains(monthKey)
                }
                if (newlyNotified && !alreadyInHistory && recordedMonthlyFirestoreAlerts.add(dedupKey)) {
                    viewModelScope.launch {
                        repository.recordAlertEvent(
                            userId = currentUserId,
                            accountId = acct.id,
                            accountLabel = acct.label,
                            severity = milestone.severity,
                            usagePercent = actualPct.toLong(),
                            message = "[$monthKey] ${milestone.titlePrefix}: $detail"
                        )
                    }
                }
            }
        }
    }

    fun runLiveApiProbe(mode: AdvisorModelMode, prompt: String) {
        val ready = (dashboardState.value as? DashboardStreamState.Ready)?.data ?: return
        val targetAccount = ready.accounts.firstOrNull { it.id == _selectedAccountId.value }
            ?: ready.accounts.firstOrNull()
            ?: return
        if (_probeRunning.value) return

        viewModelScope.launch {
            _probeRunning.value = true
            _lastProbeOutput.value = null
            val res = aiService.runMeteredApiProbe(mode = mode, prompt = prompt)
            res.onSuccess { meter ->
                val source = if (mode.highThinking) "DEEP_THINKING" else "LIVE_API"
                val logResult = repository.recordUsageLog(
                    userId = currentUserId,
                    accountId = targetAccount.id,
                    accountLabel = targetAccount.label,
                    modelName = meter.modelId,
                    sourceType = source,
                    inputTokens = meter.inputTokens,
                    outputTokens = meter.outputTokens,
                    latencyMs = meter.latencyMs,
                    dayKey = todayDayKey(),
                    note = prompt.take(120)
                )
                val costUsd = GeminiModelCatalog.calculateCostUsd(
                    meter.modelId,
                    meter.inputTokens,
                    meter.outputTokens
                )
                _lastProbeOutput.value =
                    "${meter.text}\n\n— วัดจริง: ${meter.totalTokens} tokens (${meter.inputTokens} in / ${meter.outputTokens} out) • ${meter.latencyMs} ms • ${
                        formatCurrency(costUsd, ready.profile.currency, ready.profile.thbRate)
                    }"
                logResult.onSuccess {
                    evaluateQuotaAlertAfterWrite(
                        readyData = ready,
                        account = targetAccount,
                        addedTokensToday = meter.totalTokens,
                        addedCostUsd = costUsd
                    )
                }
                _actionBanner.value = ActionBanner(
                    "ทดสอบ ${mode.displayTitle} สำเร็จ • บันทึก ${meter.totalTokens} tokens เข้า ${targetAccount.label}"
                )
            }.onFailure { err ->
                _actionBanner.value = ActionBanner(
                    err.localizedMessage ?: "เรียกใช้งาน Gemini API ไม่สำเร็จ",
                    isError = true
                )
            }
            _probeRunning.value = false
        }
    }

    fun selectAdvisorMode(mode: AdvisorModelMode) {
        _advisorState.update { it.copy(selectedMode = mode, errorMessage = null) }
    }

    fun clearAdvisorChat() {
        val mode = _advisorState.value.selectedMode
        _advisorState.value = AdvisorUiState(selectedMode = mode)
    }

    fun sendAdvisorMessage(userPrompt: String, overrideMode: AdvisorModelMode? = null) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty() || _advisorState.value.busy) return

        val ready = (dashboardState.value as? DashboardStreamState.Ready)?.data
        val activeMode = overrideMode ?: _advisorState.value.selectedMode
        val historyTurns = _advisorState.value.messages
            .filter { !it.streaming && it.text.isNotBlank() }
            .map { msg -> ChatTurn(role = if (msg.isUser) "user" else "model", text = msg.text) }

        val userMsg = AdvisorMessage(isUser = true, text = trimmed)
        val placeholderId = UUID.randomUUID().toString()
        val assistantPlaceholder = AdvisorMessage(
            id = placeholderId,
            isUser = false,
            text = "",
            modelId = activeMode.modelId,
            highThinking = activeMode.highThinking,
            streaming = true
        )

        _advisorState.update { state ->
            state.copy(
                selectedMode = activeMode,
                messages = state.messages + userMsg + assistantPlaceholder,
                busy = true,
                errorMessage = null
            )
        }

        val liveContext = ready?.let { buildLiveContextSummary(it) }.orEmpty()

        viewModelScope.launch {
            val result = aiService.streamAdvisorReply(
                mode = activeMode,
                history = historyTurns,
                liveContextSummary = liveContext,
                userMessage = trimmed,
                onChunk = { partialText ->
                    _advisorState.update { state ->
                        state.copy(
                            messages = state.messages.map { msg ->
                                if (msg.id == placeholderId) msg.copy(text = partialText) else msg
                            }
                        )
                    }
                }
            )

            result.onSuccess { meter ->
                val targetAccount = ready?.accounts?.firstOrNull { it.id == _selectedAccountId.value }
                    ?: ready?.accounts?.firstOrNull()
                val planTier = targetAccount?.planTier ?: "PAY_AS_YOU_GO"
                val thinkingTokens = (meter.totalTokens - meter.inputTokens - meter.outputTokens).coerceAtLeast(0L)
                val costUsd = GeminiModelCatalog.calculateCostUsd(
                    modelId = meter.modelId,
                    inputTokens = meter.inputTokens,
                    outputTokens = meter.outputTokens,
                    thinkingTokens = thinkingTokens,
                    planTier = planTier
                )
                _advisorState.update { state ->
                    state.copy(
                        busy = false,
                        messages = state.messages.map { msg ->
                            if (msg.id == placeholderId) {
                                msg.copy(
                                    text = meter.text,
                                    totalTokens = meter.totalTokens,
                                    costUsd = costUsd,
                                    latencyMs = meter.latencyMs,
                                    streaming = false
                                )
                            } else msg
                        }
                    )
                }

                // Automatically meter this real Gemini call into Firestore for the active account
                if (ready != null && targetAccount != null) {
                    repository.recordUsageLog(
                        userId = currentUserId,
                        accountId = targetAccount.id,
                        accountLabel = targetAccount.label,
                        modelName = meter.modelId,
                        sourceType = if (activeMode.highThinking) "DEEP_THINKING" else "CHAT_ADVISOR",
                        inputTokens = meter.inputTokens,
                        outputTokens = meter.outputTokens,
                        latencyMs = meter.latencyMs,
                        dayKey = todayDayKey(),
                        note = trimmed.take(120),
                        totalTokens = meter.totalTokens,
                        planTier = targetAccount.planTier
                    )
                    evaluateQuotaAlertAfterWrite(
                        readyData = ready,
                        account = targetAccount,
                        addedTokensToday = meter.totalTokens,
                        addedCostUsd = costUsd
                    )
                }
            }.onFailure { err ->
                val errMsg = err.localizedMessage ?: "ไม่สามารถรับคำตอบจาก Gemini ได้"
                _advisorState.update { state ->
                    state.copy(
                        busy = false,
                        errorMessage = errMsg,
                        messages = state.messages.filterNot { it.id == placeholderId }
                    )
                }
            }
        }
    }

    private suspend fun evaluateQuotaAlertAfterWrite(
        readyData: DashboardUiData,
        account: GeminiAccount,
        addedTokensToday: Long,
        addedCostUsd: Double
    ) {
        if (!readyData.profile.globalAlertsEnabled || !account.alertsEnabled) return
        val existingSummary = readyData.accountSummaries.firstOrNull { it.account.id == account.id }
            ?: return

        val projectedTokens = existingSummary.usedTokensToday + addedTokensToday
        val projectedTokenPct = if (account.dailyTokenLimit > 0L) {
            ((projectedTokens.toDouble() / account.dailyTokenLimit.toDouble()) * 100.0).toInt()
        } else 0

        val projectedMonthSpend = existingSummary.spentUsdMonth + addedCostUsd
        val projectedBudgetPct = if (account.monthlyBudgetUsd > 0.0) {
            ((projectedMonthSpend / account.monthlyBudgetUsd) * 100.0).toInt()
        } else 0

        val threshold = account.alertThresholdPercent.toInt()
        val severity: String?
        val alertPct: Int
        val alertMessage: String

        when {
            projectedTokenPct >= 95 -> {
                severity = "CRITICAL"
                alertPct = projectedTokenPct
                alertMessage =
                    "วิกฤต! บัญชี ${account.label} ใช้โควตาวันนี้ไปแล้ว $projectedTokenPct% (${formatCompactTokens(projectedTokens)} / ${formatCompactTokens(account.dailyTokenLimit)} tokens)"
            }
            projectedTokenPct >= threshold -> {
                severity = "WARNING"
                alertPct = projectedTokenPct
                alertMessage =
                    "ใกล้เต็มโควตา: บัญชี ${account.label} ใช้ไปแล้ว $projectedTokenPct% ของลิมิตรายวัน"
            }
            account.monthlyBudgetUsd > 0.0 && projectedBudgetPct >= threshold -> {
                severity = "BUDGET"
                alertPct = projectedBudgetPct
                alertMessage =
                    "เตือนงบประมาณ: บัญชี ${account.label} ใช้จ่ายเดือนนี้ถึง $projectedBudgetPct% (${
                        formatCurrency(projectedMonthSpend, readyData.profile.currency, readyData.profile.thbRate)
                    })"
            }
            else -> {
                severity = null
                alertPct = 0
                alertMessage = ""
            }
        }

        if (severity != null) {
            val posted = onPostQuotaAlert(
                account.id,
                severity,
                "แจ้งเตือนโควตา Gemini • ${account.label}",
                alertMessage,
                false
            )
            // Also persist alert history event
            repository.recordAlertEvent(
                userId = currentUserId,
                accountId = account.id,
                accountLabel = account.label,
                severity = severity,
                usagePercent = alertPct.toLong(),
                message = alertMessage
            )
            if (posted == Unit) {
                Log.d(VM_TAG, "Quota alert evaluated for ${account.label}: $severity ($alertPct%)")
            }
        }
    }

    private fun buildLiveContextSummary(data: DashboardUiData): String {
        val sb = StringBuilder()
        sb.appendLine("จำนวนบัญชีที่ติดตาม: ${data.accounts.size} บัญชี (กำลังดู: ${data.selectedAccountLabel})")
        sb.appendLine(
            "โควตาวันนี้: ใช้ไป ${formatCompactTokens(data.usedTokensToday)} / ${formatCompactTokens(data.totalDailyTokenLimit)} tokens (คงเหลือ ${data.remainingPercent.toInt()}%)"
        )
        sb.appendLine("คำขอ API วันนี้: ${data.usedRequestsToday} / ${data.totalDailyRequestLimit} req")
        sb.appendLine(
            "ค่าใช้จ่ายเดือนนี้: ${formatCurrency(data.spentUsdMonth, data.profile.currency, data.profile.thbRate)} (คาดการณ์สิ้นเดือน: ${formatCurrency(data.projectedMonthEndUsd, data.profile.currency, data.profile.thbRate)})"
        )
        data.accountSummaries.forEach { s ->
            sb.appendLine(
                "- บัญชี ${s.account.label} (${s.account.accountEmail}, ${s.account.planTier}): ใช้ไปวันนี้ ${formatCompactTokens(s.usedTokensToday)}/${formatCompactTokens(s.account.dailyTokenLimit)} (${s.tokenUsagePercent.toInt()}%), ค่าใช้จ่ายเดือนนี้ ${formatCurrency(s.spentUsdMonth, data.profile.currency, data.profile.thbRate)}"
            )
        }
        if (data.modelBreakdown.isNotEmpty()) {
            sb.appendLine("สัดส่วนตามโมเดล:")
            data.modelBreakdown.take(5).forEach { m ->
                sb.appendLine(
                    "  * ${m.modelId}: ${m.requests} req, ${formatCompactTokens(m.totalTokens)} tokens, ${formatCurrency(m.costUsd, data.profile.currency, data.profile.thbRate)}"
                )
            }
        }
        return sb.toString().trim()
    }

    private fun buildDashboardData(
        profile: UserProfile,
        accounts: List<GeminiAccount>,
        logs: List<UsageLog>,
        alerts: List<QuotaAlertEvent>,
        selectedAccountId: String?
    ): DashboardUiData {
        val today = todayDayKey()
        val monthPrefix = currentMonthPrefix()
        val daysInMonth = currentMonthDaysCount()

        val accountSummaries = accounts.map { acct ->
            val acctLogs = logs.filter { it.accountId == acct.id }
            val todayLogs = acctLogs.filter { it.dayKey == today }
            val monthLogs = acctLogs.filter { it.dayKey.startsWith(monthPrefix) }

            val usedTokens = todayLogs.sumOf { it.totalTokens }
            val remainingTokens = (acct.dailyTokenLimit - usedTokens).coerceAtLeast(0L)
            val usagePct = if (acct.dailyTokenLimit > 0L) {
                ((usedTokens.toDouble() / acct.dailyTokenLimit.toDouble()) * 100.0).toFloat()
                    .coerceIn(0f, 999f)
            } else 0f
            val remainPct = (100f - usagePct).coerceIn(0f, 100f)

            val usedReq = todayLogs.size
            val remainReq = (acct.dailyRequestLimit.toInt() - usedReq).coerceAtLeast(0)

            val usedTokensMonth = monthLogs.sumOf { it.totalTokens }
            val monthlyTokenQuota = (acct.dailyTokenLimit * daysInMonth.toLong()).coerceAtLeast(1L)
            val monthlyTokenPct = ((usedTokensMonth.toDouble() / monthlyTokenQuota.toDouble()) * 100.0)
                .toFloat().coerceIn(0f, 999f)

            val spentMonth = monthLogs.sumOf { it.costUsd }
            val budgetPct = if (acct.monthlyBudgetUsd > 0.0) {
                ((spentMonth / acct.monthlyBudgetUsd) * 100.0).toFloat().coerceIn(0f, 999f)
            } else 0f

            val monthlyQuotaPct = maxOf(monthlyTokenPct, budgetPct)
            val reached80 = monthlyQuotaPct >= 80f
            val reached95 = monthlyQuotaPct >= 95f

            val status = when {
                usagePct >= 95f || reached95 -> QuotaHealthLevel.CRITICAL
                usagePct >= acct.alertThresholdPercent.toFloat() || reached80 -> QuotaHealthLevel.WARNING
                else -> QuotaHealthLevel.HEALTHY
            }

            AccountHealthSummary(
                account = acct,
                usedTokensToday = usedTokens,
                remainingTokensToday = remainingTokens,
                tokenUsagePercent = usagePct,
                remainingPercent = remainPct,
                usedRequestsToday = usedReq,
                remainingRequestsToday = remainReq,
                usedTokensMonth = usedTokensMonth,
                monthlyTokenQuota = monthlyTokenQuota,
                monthlyTokenUsagePercent = monthlyTokenPct,
                spentUsdMonth = spentMonth,
                budgetUsagePercent = budgetPct,
                monthlyQuotaPercent = monthlyQuotaPct,
                reachedMonthly80 = reached80,
                reachedMonthly95 = reached95,
                statusLevel = status
            )
        }

        val activeAccountIds = accounts.map { it.id }.toSet()
        val validLogs = logs.filter { it.accountId in activeAccountIds }

        val scopedAccounts = if (selectedAccountId == null) {
            accounts
        } else {
            accounts.filter { it.id == selectedAccountId }
        }
        val scopedLogs = if (selectedAccountId == null) {
            validLogs
        } else {
            validLogs.filter { it.accountId == selectedAccountId }
        }
        val scopedTodayLogs = scopedLogs.filter { it.dayKey == today }
        val scopedMonthLogs = scopedLogs.filter { it.dayKey.startsWith(monthPrefix) }

        val totalDailyTokenLimit = scopedAccounts.sumOf { it.dailyTokenLimit }.coerceAtLeast(1L)
        val usedTokensToday = scopedTodayLogs.sumOf { it.totalTokens }
        val remainingTokensToday = (totalDailyTokenLimit - usedTokensToday).coerceAtLeast(0L)
        val usedPercent = ((usedTokensToday.toDouble() / totalDailyTokenLimit.toDouble()) * 100.0)
            .toFloat().coerceIn(0f, 999f)
        val remainingPercent = (100f - usedPercent).coerceIn(0f, 100f)

        val totalDailyRequestLimit = scopedAccounts.sumOf { it.dailyRequestLimit }.coerceAtLeast(1L)
        val usedRequestsToday = scopedTodayLogs.size
        val remainingRequestsToday = (totalDailyRequestLimit.toInt() - usedRequestsToday).coerceAtLeast(0)

        val totalMonthlyBudgetUsd = scopedAccounts.sumOf { it.monthlyBudgetUsd }
        val totalMonthlyTokenQuota = (totalDailyTokenLimit * daysInMonth.toLong()).coerceAtLeast(1L)
        val usedTokensMonth = scopedMonthLogs.sumOf { it.totalTokens }
        val spentUsdToday = scopedTodayLogs.sumOf { it.costUsd }
        val spentUsdMonth = scopedMonthLogs.sumOf { it.costUsd }

        val monthlyTokenPctAll = ((usedTokensMonth.toDouble() / totalMonthlyTokenQuota.toDouble()) * 100.0)
            .toFloat().coerceIn(0f, 999f)
        val monthlyBudgetPctAll = if (totalMonthlyBudgetUsd > 0.0) {
            ((spentUsdMonth / totalMonthlyBudgetUsd) * 100.0).toFloat().coerceIn(0f, 999f)
        } else 0f
        val monthlyQuotaPercent = maxOf(monthlyTokenPctAll, monthlyBudgetPctAll)
        val reachedMonthly80 = monthlyQuotaPercent >= 80f
        val reachedMonthly95 = monthlyQuotaPercent >= 95f

        val cal = Calendar.getInstance()
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val projectedMonthEndUsd = (spentUsdMonth / dayOfMonth.toDouble()) * daysInMonth.toDouble()

        val thresholdPct = if (selectedAccountId != null) {
            scopedAccounts.firstOrNull()?.alertThresholdPercent?.toFloat()
                ?: profile.defaultAlertThreshold.toFloat()
        } else {
            profile.defaultAlertThreshold.toFloat()
        }
        val healthLevel = when {
            usedPercent >= 95f || reachedMonthly95 -> QuotaHealthLevel.CRITICAL
            usedPercent >= thresholdPct || reachedMonthly80 -> QuotaHealthLevel.WARNING
            else -> QuotaHealthLevel.HEALTHY
        }

        // 30-day & 7-day daily analytics buckets for authenticated user trend chart
        val dailyBuckets30d = lastNDaysKeys(30).map { (dayKey, shortLabel) ->
            val dayLogs = scopedLogs.filter { it.dayKey == dayKey }
            DailyUsageBucket(
                dayKey = dayKey,
                shortLabel = shortLabel,
                inputTokens = dayLogs.sumOf { it.inputTokens },
                outputTokens = dayLogs.sumOf { it.outputTokens },
                totalTokens = dayLogs.sumOf { it.totalTokens },
                requestCount = dayLogs.size,
                costUsd = dayLogs.sumOf { it.costUsd }
            )
        }
        val dailyBuckets = dailyBuckets30d.takeLast(7)

        // Detailed model-by-model cost breakdown for current month
        val totalCostForShare = scopedMonthLogs.sumOf { it.costUsd }
        val totalTokensForShare = scopedMonthLogs.sumOf { it.totalTokens }
        val modelBreakdown = scopedMonthLogs
            .groupBy { it.modelName }
            .map { (modelId, modelLogs) ->
                val modelCost = modelLogs.sumOf { it.costUsd }
                val modelTokens = modelLogs.sumOf { it.totalTokens }
                val share = when {
                    totalCostForShare > 0.0 -> (modelCost / totalCostForShare).toFloat()
                    totalTokensForShare > 0L -> (modelTokens.toDouble() / totalTokensForShare.toDouble()).toFloat()
                    else -> 0f
                }.coerceIn(0f, 1f)
                ModelCostBreakdown(
                    modelId = modelId,
                    displayName = GeminiModelCatalog.pricingFor(modelId).displayName,
                    requests = modelLogs.size,
                    inputTokens = modelLogs.sumOf { it.inputTokens },
                    outputTokens = modelLogs.sumOf { it.outputTokens },
                    totalTokens = modelTokens,
                    costUsd = modelCost,
                    shareFraction = share
                )
            }
            .sortedByDescending { it.costUsd }

        val selectedLabel = if (selectedAccountId == null) {
            "ทุกบัญชีรวมกัน (${accounts.size})"
        } else {
            scopedAccounts.firstOrNull()?.label ?: "บัญชีที่เลือก"
        }

        val widgetSummary = buildWidgetSnapshot(
            profile = profile,
            accounts = accounts,
            logs = validLogs,
            today = today,
            monthPrefix = monthPrefix
        )

        return DashboardUiData(
            profile = profile,
            accounts = accounts,
            accountSummaries = accountSummaries,
            selectedAccountId = selectedAccountId,
            selectedAccountLabel = selectedLabel,
            totalDailyTokenLimit = totalDailyTokenLimit,
            usedTokensToday = usedTokensToday,
            remainingTokensToday = remainingTokensToday,
            remainingPercent = remainingPercent,
            usedPercent = usedPercent,
            totalDailyRequestLimit = totalDailyRequestLimit,
            usedRequestsToday = usedRequestsToday,
            remainingRequestsToday = remainingRequestsToday,
            totalMonthlyBudgetUsd = totalMonthlyBudgetUsd,
            totalMonthlyTokenQuota = totalMonthlyTokenQuota,
            usedTokensMonth = usedTokensMonth,
            monthlyTokenUsagePercent = monthlyTokenPctAll,
            monthlyBudgetUsagePercent = monthlyBudgetPctAll,
            monthlyQuotaPercent = monthlyQuotaPercent,
            reachedMonthly80 = reachedMonthly80,
            reachedMonthly95 = reachedMonthly95,
            spentUsdToday = spentUsdToday,
            spentUsdMonth = spentUsdMonth,
            projectedMonthEndUsd = projectedMonthEndUsd,
            healthLevel = healthLevel,
            dailyBuckets = dailyBuckets,
            dailyBuckets30d = dailyBuckets30d,
            modelBreakdown = modelBreakdown,
            filteredLogs = scopedLogs,
            allLogsCount = validLogs.size,
            alertEvents = alerts,
            unacknowledgedAlertCount = alerts.count { !it.acknowledged },
            widgetPreview = widgetSummary
        )
    }

    private fun buildWidgetSnapshot(
        profile: UserProfile,
        accounts: List<GeminiAccount>,
        logs: List<UsageLog>,
        today: String,
        monthPrefix: String
    ): WidgetUsageSnapshot {
        val targetId = profile.selectedWidgetAccountId.takeIf { id ->
            id.isNotBlank() && accounts.any { it.id == id }
        }
        val widgetAccounts = if (targetId == null) accounts else accounts.filter { it.id == targetId }
        val widgetLogs = if (targetId == null) logs else logs.filter { it.accountId == targetId }
        val todayLogs = widgetLogs.filter { it.dayKey == today }
        val monthLogs = widgetLogs.filter { it.dayKey.startsWith(monthPrefix) }

        val limit = widgetAccounts.sumOf { it.dailyTokenLimit }.coerceAtLeast(1L)
        val used = todayLogs.sumOf { it.totalTokens }
        val remain = (limit - used).coerceAtLeast(0L)
        val usedPct = ((used.toDouble() / limit.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        val remainPct = (100 - usedPct).coerceIn(0, 100)
        val threshold = widgetAccounts.firstOrNull()?.alertThresholdPercent?.toInt()
            ?: profile.defaultAlertThreshold.toInt()
        val (statusText, statusHex) = when {
            usedPct >= 95 -> "โควตาวิกฤต" to "#FB7185"
            usedPct >= threshold -> "ใกล้เต็มโควตา" to "#FBBF24"
            else -> "ปกติ" to "#34D399"
        }

        val title = if (targetId == null) {
            "ทุกบัญชี (${accounts.size})"
        } else {
            widgetAccounts.firstOrNull()?.label ?: "ทุกบัญชี"
        }
        val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())

        return WidgetUsageSnapshot(
            accountTitle = title,
            remainingPercent = remainPct,
            usedPercent = usedPct,
            remainingTokensLabel = "${formatCompactTokens(remain)} tok",
            usedTokensTodayLabel = "${formatCompactTokens(used)} tok",
            requestsTodayLabel = "${todayLogs.size} req",
            monthCostLabel = formatCurrency(
                monthLogs.sumOf { it.costUsd },
                profile.currency,
                profile.thbRate
            ),
            statusLabel = statusText,
            statusColorHex = statusHex,
            updatedAtLabel = "ซิงก์ล่าสุด $timeLabel น."
        )
    }
}
