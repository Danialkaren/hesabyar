package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FinanceBucket
import com.example.data.FinanceRepository
import com.example.data.MonthlyCommitment
import com.example.data.TransactionType
import com.example.data.signOutUser
import com.example.ui.components.CommitmentEditorSheet
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.components.TransactionSheetDraft
import com.example.ui.screens.BudgetPlanScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.MarketSearchScreen
import com.example.ui.screens.ReportsBackupScreen
import com.example.util.JalaliCalendar
import kotlinx.coroutines.flow.collectLatest

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("today", "امروز", Icons.Filled.Home, Icons.Outlined.Home),
    LEDGER("ledger", "تراکنش‌ها", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    PLAN("plan", "تعهدات", Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
    MARKET("market", "بازار", Icons.Filled.TravelExplore, Icons.Outlined.TravelExplore),
    REPORTS("reports", "گزارش", Icons.Filled.PictureAsPdf, Icons.Outlined.PictureAsPdf)
}

@Composable
fun AuthenticatedHesabyarApp(
    currentUserId: String,
    initialDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Keyed strictly by currentUserId so signing out / switching accounts gets fresh ViewModels & listeners.
    val financeVm: FinanceViewModel = viewModel(
        key = "finance_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FinanceRepository.createConfiguredFirestore(app.applicationContext)
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val marketVm: MarketAdvisorViewModel = viewModel(
        key = "market_$currentUserId",
        factory = viewModelFactory {
            initializer { MarketAdvisorViewModel() }
        }
    )

    val uiState by financeVm.uiState.collectAsStateWithLifecycle()
    val isSaving by financeVm.isSaving.collectAsStateWithLifecycle()
    val marketState by marketVm.queryState.collectAsStateWithLifecycle()
    val marketHistory by marketVm.history.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(financeVm) {
        financeVm.messages.collectLatest { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.TODAY) }
    var txDraft by remember { mutableStateOf<TransactionSheetDraft?>(null) }
    var showCommitmentSheet by remember { mutableStateOf(false) }
    var editingCommitment by remember { mutableStateOf<MonthlyCommitment?>(null) }

    // Return to Today tab on system back press from secondary tabs
    BackHandler(enabled = currentTab != AppTab.TODAY) {
        currentTab = AppTab.TODAY
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        val showFab = uiState is FinanceUiState.Ready &&
            (currentTab == AppTab.TODAY || currentTab == AppTab.LEDGER)

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (showFab) {
                    val ready = uiState as FinanceUiState.Ready
                    FloatingActionButton(
                        onClick = {
                            txDraft = TransactionSheetDraft(
                                initialType = TransactionType.EXPENSE,
                                initialBucket = FinanceBucket.HOME,
                                initialDateKey = ready.selectedDateKey
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("main_add_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "ثبت تراکنش جدید",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        for (tab in AppTab.entries) {
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        for (tab in AppTab.entries) {
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("rail_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = uiState) {
                        FinanceUiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "در حال بارگذاری اطلاعات حساب...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is FinanceUiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                Button(onClick = { financeVm.triggerRetry() }) {
                                    Text("تلاش مجدد")
                                }
                            }
                        }

                        is FinanceUiState.Ready -> {
                            val dayTransactions = remember(state.transactions, state.selectedDateKey) {
                                state.transactions.filter { it.dateKey == state.selectedDateKey }
                            }
                            when (currentTab) {
                                AppTab.TODAY -> HomeScreen(
                                    dashboard = state.dashboard,
                                    settings = state.settings,
                                    dayTransactions = dayTransactions,
                                    isTodaySelected = state.isTodaySelected,
                                    onStepDay = { financeVm.stepSelectedDay(it) },
                                    onSelectDate = { financeVm.selectDate(it) },
                                    onJumpToday = { financeVm.jumpToToday() },
                                    onAddExpense = {
                                        txDraft = TransactionSheetDraft(
                                            initialType = TransactionType.EXPENSE,
                                            initialBucket = FinanceBucket.HOME,
                                            initialDateKey = state.selectedDateKey
                                        )
                                    },
                                    onAddNightIncome = {
                                        txDraft = TransactionSheetDraft(
                                            initialType = TransactionType.INCOME,
                                            initialBucket = FinanceBucket.SHOP,
                                            initialDateKey = state.selectedDateKey,
                                            prefillTitle = "جمع فروش و درآمد روزانه"
                                        )
                                    },
                                    onAddSavings = {
                                        txDraft = TransactionSheetDraft(
                                            initialType = TransactionType.SAVINGS_DEPOSIT,
                                            initialBucket = FinanceBucket.SAVINGS,
                                            initialDateKey = state.selectedDateKey,
                                            prefillTitle = "واریز پس‌انداز"
                                        )
                                    },
                                    onOpenPlanTab = { currentTab = AppTab.PLAN },
                                    onOpenLedgerTab = { currentTab = AppTab.LEDGER },
                                    onEditTransaction = { tx ->
                                        txDraft = TransactionSheetDraft(editingTransaction = tx)
                                    },
                                    onDeleteTransaction = { id -> financeVm.deleteTransaction(id) }
                                )

                                AppTab.LEDGER -> LedgerScreen(
                                    allTransactions = state.transactions,
                                    unit = state.settings.resolvedCurrency(),
                                    onEditTransaction = { tx ->
                                        txDraft = TransactionSheetDraft(editingTransaction = tx)
                                    },
                                    onDeleteTransaction = { id -> financeVm.deleteTransaction(id) }
                                )

                                AppTab.PLAN -> BudgetPlanScreen(
                                    dashboard = state.dashboard,
                                    settings = state.settings,
                                    onAddCommitment = {
                                        editingCommitment = null
                                        showCommitmentSheet = true
                                    },
                                    onEditCommitment = { c ->
                                        editingCommitment = c
                                        showCommitmentSheet = true
                                    },
                                    onToggleCommitment = { id, active ->
                                        financeVm.toggleCommitmentActive(id, active)
                                    },
                                    onDeleteCommitment = { id ->
                                        financeVm.deleteCommitment(id)
                                    },
                                    onRecordCommitmentPayment = { c, amount ->
                                        txDraft = TransactionSheetDraft(
                                            initialType = TransactionType.EXPENSE,
                                            initialBucket = FinanceBucket.FIXED_PAYMENT,
                                            initialDateKey = JalaliCalendar.todayGregorianKey(),
                                            prefillTitle = "پرداخت ${c.title}",
                                            prefillCategory = c.resolvedKind().persianLabel,
                                            prefillAmount = amount,
                                            prefillCommitmentId = c.id
                                        )
                                    },
                                    onRecordSavingsDeposit = {
                                        txDraft = TransactionSheetDraft(
                                            initialType = TransactionType.SAVINGS_DEPOSIT,
                                            initialBucket = FinanceBucket.SAVINGS,
                                            initialDateKey = JalaliCalendar.todayGregorianKey(),
                                            prefillTitle = "واریز به صندوق پس‌انداز"
                                        )
                                    },
                                    onUpdateSavingsGoal = { newGoal ->
                                        val s = state.settings
                                        financeVm.saveSettings(
                                            displayName = s.displayName,
                                            shopName = s.shopName,
                                            currencyUnit = s.resolvedCurrency(),
                                            monthlySavingsGoal = newGoal,
                                            warningThresholdPercent = s.warningThresholdPercent,
                                            deductShopFromIncome = s.deductShopFromIncome,
                                            carryOverEnabled = s.carryOverEnabled
                                        )
                                    }
                                )

                                AppTab.MARKET -> MarketSearchScreen(
                                    queryState = marketState,
                                    history = marketHistory,
                                    onAsk = { q, includeContext ->
                                        val ctx = if (includeContext) financeVm.buildBudgetContextSummary() else null
                                        marketVm.ask(q, ctx)
                                    },
                                    onDismissError = { marketVm.dismissError() },
                                    onClearHistory = { marketVm.clearHistory() }
                                )

                                AppTab.REPORTS -> ReportsBackupScreen(
                                    settings = state.settings,
                                    userEmail = userEmail,
                                    commitments = state.commitments,
                                    transactions = state.transactions,
                                    isSaving = isSaving,
                                    onSaveSettings = { dName, sName, unit, goal, warn, deductShop, carry ->
                                        financeVm.saveSettings(dName, sName, unit, goal, warn, deductShop, carry)
                                    },
                                    onBuildBackupJson = { financeVm.buildBackupJson() },
                                    onImportBackupJson = { raw -> financeVm.importBackupJson(raw) },
                                    onNotify = { msg -> financeVm.notifyMessage(msg) },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Add/Edit Transaction modal sheet
    val readyState = uiState as? FinanceUiState.Ready
    val activeDraft = txDraft
    if (activeDraft != null && readyState != null) {
        TransactionEditorSheet(
            draft = activeDraft,
            dashboard = readyState.dashboard,
            settings = readyState.settings,
            commitments = readyState.commitments,
            isSaving = isSaving,
            onDismiss = { txDraft = null },
            onSave = { existingId, type, bucket, cat, title, amount, pay, dateKey, time, qty, note, commitId ->
                financeVm.saveTransaction(
                    existingId = existingId,
                    type = type,
                    bucket = bucket,
                    category = cat,
                    title = title,
                    amount = amount,
                    paymentMethod = pay,
                    dateKey = dateKey,
                    timeText = time,
                    quantityNote = qty,
                    note = note,
                    commitmentId = commitId,
                    onSuccess = { txDraft = null }
                )
            }
        )
    }

    // Add/Edit Commitment modal sheet
    if (showCommitmentSheet && readyState != null) {
        val editingProgress = editingCommitment?.let { target ->
            readyState.dashboard.commitmentProgressList
                .firstOrNull { it.commitment.id == target.id }
        }
        CommitmentEditorSheet(
            editing = editingCommitment,
            currencyUnit = readyState.settings.resolvedCurrency(),
            referenceDate = readyState.dashboard.jalaliDate,
            paidThisMonth = editingProgress?.paidThisMonth ?: 0L,
            autoReservedPrior = editingProgress?.autoReservedPriorDays ?: 0L,
            priorIncomeDaysCount = editingProgress?.priorIncomeDaysCount ?: 0,
            isSaving = isSaving,
            onDismiss = { showCommitmentSheet = false },
            onSave = { existingId, title, kind, amount, dueDay, active, note ->
                financeVm.saveCommitment(
                    existingId = existingId,
                    title = title,
                    kind = kind,
                    monthlyAmount = amount,
                    dueDay = dueDay,
                    active = active,
                    note = note,
                    onSuccess = { showCommitmentSheet = false }
                )
            }
        )
    }
}
