package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdvisorModelMode
import com.example.data.GeminiAccount
import com.example.data.GeminiAiService
import com.example.data.UsageRepository
import com.example.firebase.AuthAccountHistoryStore
import com.example.firebase.GoogleAccountFlowMode
import com.example.firebase.configureAppCheck
import com.example.firebase.openDeviceAddGoogleAccountSettings
import com.example.firebase.signOutFromGoogle
import com.example.firebase.switchOrAddGoogleAccount
import com.example.notifications.QuotaNotificationManager
import com.example.ui.components.AccountEditorDialog
import com.example.ui.components.AccountNavigationDrawerSheet
import com.example.ui.components.DrawerNavDestination
import com.example.ui.components.LiveApiProbeDialog
import com.example.ui.components.ManualUsageLogDialog
import com.example.ui.components.UserAvatarCircle
import com.example.ui.screens.AccountsAndAlertsScreen
import com.example.ui.screens.AdvisorChatScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.GeminiPulseTheme
import com.example.ui.theme.PulseCyan
import com.example.viewmodel.DashboardStreamState
import com.example.viewmodel.GeminiPulseViewModel
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DASHBOARD("แดชบอร์ด", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "tab_dashboard"),
    ANALYTICS("กราฟ & งบ", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "tab_analytics"),
    ADVISOR("AI แชท", Icons.Rounded.Psychology, Icons.Outlined.Psychology, "tab_advisor"),
    ACCOUNTS("บัญชี & แจ้งเตือน", Icons.Rounded.ManageAccounts, Icons.Outlined.ManageAccounts, "tab_accounts")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent before UI/ViewModels
        configureAppCheck(this, intent)
        QuotaNotificationManager.ensureChannel(this)

        enableEdgeToEdge()
        setContent {
            GeminiPulseTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!intent.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN").isNullOrBlank()) {
            configureAppCheck(this, intent)
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = signedInUser.uid
        val displayName = signedInUser.displayName?.takeIf { it.isNotBlank() } ?: "Google User"
        val email = signedInUser.email?.takeIf { it.isNotBlank() } ?: "user@google.com"
        val photoUrl = signedInUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        val lastSignInTs = signedInUser.metadata?.lastSignInTimestamp

        LaunchedEffect(uid, displayName, email, photoUrl) {
            AuthAccountHistoryStore.recordSignedInUser(context, signedInUser)
        }

        key(uid) {
            AuthenticatedGeminiPulseApp(
                currentUserId = uid,
                userDisplayName = displayName,
                userEmail = email,
                userPhotoUrl = photoUrl,
                lastSignInTimestampMs = lastSignInTs
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedGeminiPulseApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String?,
    lastSignInTimestampMs: Long?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GeminiPulseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GeminiPulseViewModel(
                    repository = UsageRepository(db),
                    aiService = GeminiAiService(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onSyncWidgetSnapshot = { snapshot ->
                        WidgetSnapshotStore.saveAndRefreshWidget(app, snapshot)
                    },
                    onPostQuotaAlert = { acctId, severity, title, body, bypass ->
                        QuotaNotificationManager.postQuotaAlertIfAllowed(
                            context = app,
                            accountId = acctId,
                            severity = severity,
                            title = title,
                            body = body,
                            bypassCooldown = bypass
                        )
                    },
                    onPostMonthlyMilestone = { monthKey, acctId, acctLabel, milestone, actualPct, detail, isTest ->
                        QuotaNotificationManager.postMonthlyQuotaMilestone(
                            context = app,
                            monthKey = monthKey,
                            accountId = acctId,
                            accountLabel = acctLabel,
                            milestone = milestone,
                            actualPercent = actualPct,
                            detailText = detail,
                            isTest = isTest
                        )
                    }
                )
            }
        }
    )

    val streamState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val advisorState by viewModel.advisorState.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()
    val probeRunning by viewModel.probeRunning.collectAsStateWithLifecycle()
    val lastProbeOutput by viewModel.lastProbeOutput.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showAddOrEditAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<GeminiAccount?>(null) }
    var showManualLogDialog by remember { mutableStateOf(false) }
    var showLiveProbeDialog by remember { mutableStateOf(false) }

    // Drawer & Firebase Auth account-switching state
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var authActionBusy by remember { mutableStateOf(false) }
    var drawerAuthError by remember { mutableStateOf<String?>(null) }
    var recentGoogleAccounts by remember(currentUserId) {
        mutableStateOf(AuthAccountHistoryStore.getRecentAccounts(context))
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen) {
            recentGoogleAccounts = AuthAccountHistoryStore.getRecentAccounts(context)
        }
    }

    LaunchedEffect(actionBanner) {
        val banner = actionBanner
        if (banner != null) {
            snackbarHostState.showSnackbar(banner.message)
            viewModel.dismissBanner()
        }
    }

    // Back button closes drawer first, then returns from secondary tabs to Dashboard
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = !drawerState.isOpen && currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    fun launchFirebaseGoogleAccountFlow(mode: GoogleAccountFlowMode) {
        drawerAuthError = null
        authActionBusy = true
        switchOrAddGoogleAccount(
            context = context,
            credentialManager = credentialManager,
            mode = mode,
            scope = scope,
            onAccountSwitched = { _, newUser ->
                authActionBusy = false
                recentGoogleAccounts = AuthAccountHistoryStore.getRecentAccounts(context)
                scope.launch {
                    drawerState.close()
                    val label = newUser.email ?: newUser.displayName ?: "Google Account"
                    snackbarHostState.showSnackbar("Switched Firebase Auth account to $label")
                }
            },
            onSameAccountSelected = { user ->
                authActionBusy = false
                recentGoogleAccounts = AuthAccountHistoryStore.getRecentAccounts(context)
                scope.launch {
                    drawerState.close()
                    val label = user.email ?: user.displayName ?: "Google Account"
                    snackbarHostState.showSnackbar("Already signed in as $label")
                }
            },
            onError = { message ->
                authActionBusy = false
                drawerAuthError = message
                if (!drawerState.isOpen) {
                    scope.launchSnackbar(snackbarHostState, message)
                }
            },
            onCancelled = {
                authActionBusy = false
            }
        )
    }

    val readyDashboardData = (streamState as? DashboardStreamState.Ready)?.data
    val unreadAlerts = readyDashboardData?.unacknowledgedAlertCount ?: 0

    val drawerDestinations = remember(currentTab, unreadAlerts) {
        AppTab.entries.map { tab ->
            DrawerNavDestination(
                id = tab.name,
                label = tab.label,
                icon = if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                selected = currentTab == tab,
                badgeCount = if (tab == AppTab.ACCOUNTS) unreadAlerts else 0
            )
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            AccountNavigationDrawerSheet(
                currentUserId = currentUserId,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                userPhotoUrl = userPhotoUrl,
                lastSignInTimestampMs = lastSignInTimestampMs,
                monitoredAccountCount = readyDashboardData?.accounts?.size ?: 0,
                remainingQuotaPercent = readyDashboardData?.remainingPercent?.toInt(),
                recentGoogleAccounts = recentGoogleAccounts,
                destinations = drawerDestinations,
                authActionBusy = authActionBusy,
                authErrorMessage = drawerAuthError,
                onDismissAuthError = { drawerAuthError = null },
                onCloseDrawer = { scope.launch { drawerState.close() } },
                onSwitchGoogleAccount = {
                    launchFirebaseGoogleAccountFlow(GoogleAccountFlowMode.SWITCH_ACCOUNT)
                },
                onAddGoogleAccount = {
                    launchFirebaseGoogleAccountFlow(GoogleAccountFlowMode.ADD_ACCOUNT)
                },
                onOpenDeviceGoogleSettings = {
                    val opened = openDeviceAddGoogleAccountSettings(context)
                    if (!opened) {
                        drawerAuthError = "ไม่สามารถเปิดหน้าตั้งค่าบัญชี Google ของระบบได้"
                    }
                },
                onAddTrackedApiProfile = {
                    scope.launch { drawerState.close() }
                    editingAccount = null
                    showAddOrEditAccount = true
                },
                onSelectDestination = { destId ->
                    AppTab.entries.firstOrNull { it.name == destId }?.let { currentTab = it }
                    scope.launch { drawerState.close() }
                },
                onSignOut = {
                    scope.launch { drawerState.close() }
                    signOutFromGoogle(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Open account drawer menu"
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = currentTab.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PulseCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("header_account_avatar_button")
                            ) {
                                UserAvatarCircle(
                                    displayName = userDisplayName,
                                    photoUrl = userPhotoUrl,
                                    size = 34.dp,
                                    showOnlineIndicator = true
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            modifier = Modifier.navigationBarsPadding(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag(tab.tag),
                                    icon = {
                                        if (tab == AppTab.ACCOUNTS && unreadAlerts > 0) {
                                            BadgedBox(badge = { Badge { Text("$unreadAlerts") } }) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag(tab.tag),
                                    icon = {
                                        if (tab == AppTab.ACCOUNTS && unreadAlerts > 0) {
                                            BadgedBox(badge = { Badge { Text("$unreadAlerts") } }) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 860.dp)
                        ) {
                            when (val state = streamState) {
                                is DashboardStreamState.Loading -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator()
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "กำลังซิงก์ข้อมูลโควตาจาก Cloud Firestore…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                is DashboardStreamState.Error -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "เกิดข้อผิดพลาดในการเชื่อมต่อฐานข้อมูล",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                is DashboardStreamState.Ready -> {
                                    val readyData = state.data
                                    when (currentTab) {
                                        AppTab.DASHBOARD -> DashboardScreen(
                                            data = readyData,
                                            userEmail = userEmail,
                                            probeRunning = probeRunning,
                                            lastProbeOutput = lastProbeOutput,
                                            onSelectAccount = viewModel::selectAccountFilter,
                                            onToggleCurrency = viewModel::toggleCurrency,
                                            onOpenAddAccount = {
                                                editingAccount = null
                                                showAddOrEditAccount = true
                                            },
                                            onOpenLiveProbe = { showLiveProbeDialog = true },
                                            onOpenManualLog = { showManualLogDialog = true },
                                            onLaunchDeepThinkingAudit = {
                                                currentTab = AppTab.ADVISOR
                                                viewModel.sendAdvisorMessage(
                                                    userPrompt = "วิเคราะห์ข้อมูลโควตาและค่าใช้จ่ายปัจจุบันของทุกบัญชีอย่างละเอียด พร้อมเสนอแผนปรับสัดส่วนโมเดลและตั้งค่าขีดจำกัดเพื่อประหยัดค่าใช้จ่ายมากที่สุด",
                                                    overrideMode = AdvisorModelMode.HIGH_THINKING
                                                )
                                            },
                                            onViewAllHistory = { currentTab = AppTab.ANALYTICS },
                                            onDismissProbeOutput = viewModel::clearProbeOutput,
                                            onOpenAlertsTab = { currentTab = AppTab.ACCOUNTS }
                                        )

                                        AppTab.ANALYTICS -> AnalyticsScreen(
                                            data = readyData,
                                            userEmail = userEmail,
                                            onSelectAccount = viewModel::selectAccountFilter,
                                            onToggleCurrency = viewModel::toggleCurrency,
                                            onOpenManualLog = { showManualLogDialog = true },
                                            onDeleteLog = viewModel::deleteUsageLog
                                        )

                                        AppTab.ADVISOR -> AdvisorChatScreen(
                                            advisorState = advisorState,
                                            currency = readyData.profile.currency,
                                            thbRate = readyData.profile.thbRate,
                                            activeAccountLabel = readyData.accounts
                                                .firstOrNull { it.id == readyData.selectedAccountId }?.label
                                                ?: readyData.accounts.firstOrNull()?.label
                                                ?: "บัญชีหลัก",
                                            onSelectMode = viewModel::selectAdvisorMode,
                                            onSendMessage = viewModel::sendAdvisorMessage,
                                            onClearChat = viewModel::clearAdvisorChat
                                        )

                                        AppTab.ACCOUNTS -> AccountsAndAlertsScreen(
                                            data = readyData,
                                            userDisplayName = userDisplayName,
                                            userEmail = userEmail,
                                            userPhotoUrl = userPhotoUrl,
                                            onAddAccount = {
                                                editingAccount = null
                                                showAddOrEditAccount = true
                                            },
                                            onEditAccount = { acct ->
                                                editingAccount = acct
                                                showAddOrEditAccount = true
                                            },
                                            onDeleteAccount = viewModel::deleteAccount,
                                            onUpdateGlobalAlerts = viewModel::updateGlobalAlertSettings,
                                            onSelectWidgetAccount = viewModel::setWidgetAccountScope,
                                            onTestMonthlyMilestone = viewModel::triggerTestMonthlyMilestoneNotification,
                                            onAcknowledgeAlert = viewModel::acknowledgeAlert,
                                            onSwitchGoogleAccount = {
                                                launchFirebaseGoogleAccountFlow(GoogleAccountFlowMode.SWITCH_ACCOUNT)
                                            },
                                            onSignOut = {
                                                signOutFromGoogle(
                                                    credentialManager = credentialManager,
                                                    scope = scope
                                                )
                                            },
                                            onShowFeedback = { msg ->
                                                viewModel.dismissBanner()
                                                scope.launchSnackbar(snackbarHostState, msg)
                                            }
                                        )
                                    }

                                    // Modal Dialogs
                                    if (showAddOrEditAccount) {
                                        AccountEditorDialog(
                                            initialAccount = editingAccount,
                                            defaultEmail = userEmail,
                                            onDismiss = {
                                                showAddOrEditAccount = false
                                                editingAccount = null
                                            },
                                            onSave = { label, email, provider, plan, tokLimit, reqLimit, budget, threshold, alertsOn, color ->
                                                val target = editingAccount
                                                if (target == null) {
                                                    viewModel.addAccount(
                                                        label, email, provider, plan, tokLimit, reqLimit,
                                                        budget, threshold, alertsOn, color
                                                    )
                                                } else {
                                                    viewModel.updateAccount(
                                                        target.id, label, email, provider, plan, tokLimit,
                                                        reqLimit, budget, threshold, alertsOn, color
                                                    )
                                                }
                                                showAddOrEditAccount = false
                                                editingAccount = null
                                            }
                                        )
                                    }

                                    if (showManualLogDialog && readyData.accounts.isNotEmpty()) {
                                        ManualUsageLogDialog(
                                            accounts = readyData.accounts,
                                            defaultAccountId = readyData.selectedAccountId,
                                            onDismiss = { showManualLogDialog = false },
                                            onSubmit = { acctId, model, inTok, outTok, lat, dayKey, note ->
                                                viewModel.logManualUsage(
                                                    acctId, model, inTok, outTok, lat, dayKey, note
                                                )
                                                showManualLogDialog = false
                                            }
                                        )
                                    }

                                    if (showLiveProbeDialog && readyData.accounts.isNotEmpty()) {
                                        val targetLabel = readyData.accounts
                                            .firstOrNull { it.id == readyData.selectedAccountId }?.label
                                            ?: readyData.accounts.first().label
                                        LiveApiProbeDialog(
                                            targetAccountLabel = targetLabel,
                                            onDismiss = { showLiveProbeDialog = false },
                                            onRunProbe = { mode, prompt ->
                                                showLiveProbeDialog = false
                                                viewModel.runLiveApiProbe(mode, prompt)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchSnackbar(
    hostState: SnackbarHostState,
    message: String
) {
    this.launch {
        hostState.showSnackbar(message)
    }
}
