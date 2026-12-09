package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupManager
import com.example.data.CommitmentKind
import com.example.data.CurrencyUnit
import com.example.data.DailyDashboardSummary
import com.example.data.FinanceBucket
import com.example.data.FinanceCalculator
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.MonthlyCommitment
import com.example.data.PaymentMethod
import com.example.data.TransactionType
import com.example.data.UserBudgetSettings
import com.example.data.WriteSyncState
import com.example.data.toPersianFirestoreError
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "FinanceViewModel"

sealed interface FinanceUiState {
    data object Loading : FinanceUiState
    data class Ready(
        val settings: UserBudgetSettings,
        val commitments: List<MonthlyCommitment>,
        val transactions: List<FinanceTransaction>,
        val dashboard: DailyDashboardSummary,
        val selectedDateKey: String,
        val isTodaySelected: Boolean
    ) : FinanceUiState
    data class Error(val message: String) : FinanceUiState
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(JalaliCalendar.todayGregorianKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()
    private var activeSaveCount = 0

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _retryTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            repository.ensureSettingsDocument(initialDisplayName)
        }
        viewModelScope.launch {
            repository.asyncErrors.collect { errMsg ->
                _messages.tryEmit(errMsg)
            }
        }
    }

    private suspend fun <T> withSavingState(block: suspend () -> T): T {
        activeSaveCount++
        _isSaving.value = true
        return try {
            block()
        } finally {
            activeSaveCount = (activeSaveCount - 1).coerceAtLeast(0)
            _isSaving.value = activeSaveCount > 0
        }
    }

    private fun formatSaveMessage(base: String, state: WriteSyncState): String =
        if (state == WriteSyncState.QUEUED_LOCAL) {
            "${base.trimEnd('.')} (در حال همگام‌سازی ابری)."
        } else {
            base
        }

    val uiState: StateFlow<FinanceUiState> = combine(
        repository.observeSettings(currentUserId),
        repository.observeCommitments(currentUserId),
        repository.observeTransactions(currentUserId),
        _selectedDateKey,
        _retryTrigger
    ) { settingsOrNull, commitments, transactions, dateKey, _ ->
        val effectiveSettings = settingsOrNull ?: UserBudgetSettings(
            id = currentUserId,
            userId = currentUserId,
            displayName = initialDisplayName
        )
        val dashboard = FinanceCalculator.computeDashboard(
            selectedDateKey = dateKey,
            settings = effectiveSettings,
            commitments = commitments,
            allTransactions = transactions
        )
        FinanceUiState.Ready(
            settings = effectiveSettings,
            commitments = commitments,
            transactions = transactions,
            dashboard = dashboard,
            selectedDateKey = dateKey,
            isTodaySelected = dateKey == JalaliCalendar.todayGregorianKey()
        ) as FinanceUiState
    }.flowOn(Dispatchers.Default).catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val rootError = fsError ?: error
        Log.w(TAG, "Error observing user finance streams", rootError)
        emit(FinanceUiState.Error(toPersianFirestoreError(rootError)))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FinanceUiState.Loading
    )

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun stepSelectedDay(deltaDays: Int) {
        _selectedDateKey.value = JalaliCalendar.addDaysToDateKey(_selectedDateKey.value, deltaDays)
    }

    fun jumpToToday() {
        _selectedDateKey.value = JalaliCalendar.todayGregorianKey()
    }

    fun notifyMessage(text: String) {
        _messages.tryEmit(text)
    }

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        bucket: FinanceBucket,
        category: String,
        title: String,
        amount: Long,
        paymentMethod: PaymentMethod,
        dateKey: String,
        timeText: String,
        quantityNote: String?,
        note: String?,
        commitmentId: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withSavingState {
                repository.saveTransaction(
                    existingId = existingId,
                    type = type,
                    bucket = bucket,
                    category = category,
                    title = title,
                    amount = amount,
                    paymentMethod = paymentMethod,
                    dateKey = dateKey,
                    timeText = timeText,
                    quantityNote = quantityNote,
                    note = note,
                    commitmentId = commitmentId
                )
            }
            result.onSuccess { syncState ->
                val label = when {
                    existingId != null -> "تراکنش با موفقیت ویرایش شد."
                    type == TransactionType.INCOME -> "درآمد با موفقیت ثبت و بودجه محاسبه شد."
                    type == TransactionType.SAVINGS_DEPOSIT -> "واریز به صندوق پس‌انداز ثبت شد."
                    else -> "خرید با موفقیت در لیست ثبت شد."
                }
                _messages.tryEmit(formatSaveMessage(label, syncState))
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(toPersianFirestoreError(err))
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val result = withSavingState {
                repository.deleteTransaction(transactionId)
            }
            result.onSuccess { syncState ->
                _messages.tryEmit(formatSaveMessage("تراکنش حذف شد.", syncState))
            }.onFailure { err ->
                _messages.tryEmit(toPersianFirestoreError(err))
            }
        }
    }

    fun saveCommitment(
        existingId: String?,
        title: String,
        kind: CommitmentKind,
        monthlyAmount: Long,
        dueDay: Int,
        active: Boolean,
        note: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withSavingState {
                repository.saveCommitment(
                    existingId = existingId,
                    title = title,
                    kind = kind,
                    monthlyAmount = monthlyAmount,
                    dueDay = dueDay,
                    active = active,
                    note = note
                )
            }
            result.onSuccess { syncState ->
                val label = if (existingId != null) {
                    "تعهد ماهانه ویرایش شد."
                } else {
                    "تعهد ماهانه به محاسبه روزانه اضافه شد."
                }
                _messages.tryEmit(formatSaveMessage(label, syncState))
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(toPersianFirestoreError(err))
            }
        }
    }

    fun toggleCommitmentActive(commitmentId: String, active: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleCommitmentActive(commitmentId, active)
            result.onFailure { err ->
                _messages.tryEmit(toPersianFirestoreError(err))
            }
        }
    }

    fun deleteCommitment(commitmentId: String) {
        viewModelScope.launch {
            val result = withSavingState {
                repository.deleteCommitment(commitmentId)
            }
            result.onSuccess { syncState ->
                _messages.tryEmit(formatSaveMessage("تعهد ماهانه حذف شد.", syncState))
            }.onFailure { err ->
                _messages.tryEmit(toPersianFirestoreError(err))
            }
        }
    }

    fun saveSettings(
        displayName: String,
        shopName: String,
        currencyUnit: CurrencyUnit,
        monthlySavingsGoal: Long,
        warningThresholdPercent: Int,
        deductShopFromIncome: Boolean,
        carryOverEnabled: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withSavingState {
                repository.saveSettings(
                    displayName = displayName,
                    shopName = shopName,
                    currencyUnit = currencyUnit,
                    monthlySavingsGoal = monthlySavingsGoal,
                    warningThresholdPercent = warningThresholdPercent,
                    deductShopFromIncome = deductShopFromIncome,
                    carryOverEnabled = carryOverEnabled
                )
            }
            result.onSuccess { syncState ->
                _messages.tryEmit(formatSaveMessage("تنظیمات و هدف پس‌انداز ذخیره شد.", syncState))
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(toPersianFirestoreError(err))
            }
        }
    }

    suspend fun buildBackupJson(): String? {
        val current = uiState.value as? FinanceUiState.Ready ?: return null
        return withContext(Dispatchers.Default) {
            BackupManager.encodeToJson(
                settings = current.settings,
                commitments = current.commitments,
                transactions = current.transactions
            )
        }
    }

    fun importBackupJson(rawJson: String) {
        val current = uiState.value as? FinanceUiState.Ready
        viewModelScope.launch {
            withSavingState {
                val parsed = withContext(Dispatchers.Default) {
                    BackupManager.decodeFromJson(rawJson)
                }
                parsed.onFailure { err ->
                    _messages.tryEmit(err.message ?: "خطا در خواندن فایل پشتیبان.")
                }.onSuccess { payload ->
                    val existingCommitIds = current?.commitments?.map { it.id }?.toSet().orEmpty()
                    val existingTxIds = current?.transactions?.map { it.id }?.toSet().orEmpty()
                    val res = repository.restoreBackup(payload, existingCommitIds, existingTxIds)
                    res.onSuccess { stats ->
                        val summary = buildString {
                            append("بازیابی کامل شد: ")
                            append("${PersianFormat.toPersianDigits(stats.importedTransactions)} تراکنش و ")
                            append("${PersianFormat.toPersianDigits(stats.importedCommitments)} تعهد اضافه شد")
                            if (stats.skippedDuplicates > 0) {
                                append(" (${PersianFormat.toPersianDigits(stats.skippedDuplicates)} مورد تکراری حفظ شد)")
                            }
                            append(".")
                        }
                        _messages.tryEmit(summary)
                    }.onFailure { err ->
                        _messages.tryEmit(toPersianFirestoreError(err))
                    }
                }
            }
        }
    }

    /** Produces a compact, opt-in Persian financial context summary for the Market Advisor tab. */
    fun buildBudgetContextSummary(): String? {
        val ready = uiState.value as? FinanceUiState.Ready ?: return null
        val d = ready.dashboard
        val unit = ready.settings.resolvedCurrency()
        return buildString {
            appendLine("تاریخ امروز شمسی: ${d.jalaliDate.toPersianFull()}")
            appendLine("واحد پول: ${unit.persianLabel}")
            appendLine("جمع تعهدات ثابت ماهانه (اجاره/قسط/قبوض): ${PersianFormat.formatMoney(d.reserve.totalFixedMonthly, unit)}")
            appendLine("هدف پس‌انداز ماهانه: ${PersianFormat.formatMoney(d.reserve.savingsGoalMonthly, unit)}")
            appendLine("سهم کنارگذاری روزانه: ${PersianFormat.formatMoney(d.reserve.totalReservedDaily, unit)}")
            appendLine("درآمد این ماه تا امروز: ${PersianFormat.formatMoney(d.mtdIncome, unit)} (${PersianFormat.toPersianDigits(d.mtdIncomeDaysLogged)} روز)")
            appendLine("هزینه مغازه این ماه: ${PersianFormat.formatMoney(d.mtdShopExpense, unit)}")
            appendLine("هزینه خانه و زندگی این ماه: ${PersianFormat.formatMoney(d.mtdHomeExpense + d.mtdLifeExpense, unit)}")
            appendLine("واریز پس‌انداز این ماه: ${PersianFormat.formatMoney(d.mtdSavingsDeposited, unit)}")
        }
    }

    fun triggerRetry() {
        _retryTrigger.value++
    }
}
