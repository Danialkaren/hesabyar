package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BudgetAlertLevel
import com.example.data.CategoryPresets
import com.example.data.DailyDashboardSummary
import com.example.data.FinanceBucket
import com.example.data.FinanceCalculator
import com.example.data.FinanceTransaction
import com.example.data.MonthlyCommitment
import com.example.data.PaymentMethod
import com.example.data.TransactionType
import com.example.data.UserBudgetSettings
import com.example.ui.theme.LocalFinanceColors
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat

data class TransactionSheetDraft(
    val editingTransaction: FinanceTransaction? = null,
    val initialType: TransactionType = TransactionType.EXPENSE,
    val initialBucket: FinanceBucket = FinanceBucket.HOME,
    val initialDateKey: String = JalaliCalendar.todayGregorianKey(),
    val prefillTitle: String = "",
    val prefillCategory: String = "",
    val prefillAmount: Long? = null,
    val prefillCommitmentId: String? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    draft: TransactionSheetDraft,
    dashboard: DailyDashboardSummary,
    settings: UserBudgetSettings,
    commitments: List<MonthlyCommitment>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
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
        commitmentId: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    val unit = settings.resolvedCurrency()
    val editing = draft.editingTransaction
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val amountTransformation = remember { PersianAmountVisualTransformation() }
    val digitsTransformation = remember { PersianDigitsVisualTransformation() }

    var type by remember(draft) {
        mutableStateOf(editing?.resolvedType() ?: draft.initialType)
    }
    var bucket by remember(draft) {
        mutableStateOf(
            editing?.resolvedBucket() ?: when (draft.initialType) {
                TransactionType.INCOME -> FinanceBucket.SHOP
                TransactionType.SAVINGS_DEPOSIT -> FinanceBucket.SAVINGS
                TransactionType.EXPENSE -> draft.initialBucket
            }
        )
    }
    var amountDigits by remember(draft) {
        mutableStateOf(
            editing?.amount?.toString()
                ?: draft.prefillAmount?.takeIf { it > 0L }?.toString()
                ?: ""
        )
    }
    var title by remember(draft) {
        mutableStateOf(
            editing?.title
                ?: draft.prefillTitle.ifBlank {
                    if (draft.initialType == TransactionType.INCOME) "جمع فروش و درآمد روزانه" else ""
                }
        )
    }
    val presets = remember(type, bucket) { CategoryPresets.categoriesFor(type, bucket) }
    var category by remember(draft) {
        mutableStateOf(
            editing?.category?.takeIf { it.isNotBlank() }
                ?: draft.prefillCategory.takeIf { it.isNotBlank() }
                ?: presets.first()
        )
    }
    var paymentMethod by remember(draft) {
        mutableStateOf(editing?.resolvedPayment() ?: PaymentMethod.CARD)
    }
    var dateKey by remember(draft) {
        mutableStateOf(editing?.dateKey?.takeIf { it.isNotBlank() } ?: draft.initialDateKey)
    }
    var timeText by remember(draft) {
        mutableStateOf(editing?.timeText?.takeIf { it.isNotBlank() } ?: JalaliCalendar.currentTimeText())
    }
    var quantityNote by remember(draft) { mutableStateOf(editing?.quantityNote.orEmpty()) }
    var note by remember(draft) { mutableStateOf(editing?.note.orEmpty()) }
    var linkedCommitmentId by remember(draft) {
        mutableStateOf(editing?.commitmentId ?: draft.prefillCommitmentId)
    }
    var showDatePicker by remember(draft) { mutableStateOf(false) }
    var validationError by remember(draft) { mutableStateOf<String?>(null) }

    val parsedAmount = remember(amountDigits) { PersianFormat.parseAmountInput(amountDigits) ?: 0L }

    // Live overspend impact calculation BEFORE saving!
    val impactPreview = remember(parsedAmount, type, bucket, dateKey, dashboard, settings) {
        if (type == TransactionType.EXPENSE && dateKey == dashboard.selectedDateKey && parsedAmount > 0L) {
            val prevAmount = if (editing != null && editing.resolvedType() == TransactionType.EXPENSE && editing.dateKey == dateKey) {
                editing.amount
            } else 0L
            FinanceCalculator.previewExpenseImpact(dashboard, settings, parsedAmount, bucket, prevAmount)
        } else null
    }

    // Live nightly income preview BEFORE saving!
    val incomePreviewRemaining = remember(parsedAmount, type, dateKey, dashboard, settings) {
        if (type == TransactionType.INCOME && dateKey == dashboard.selectedDateKey && parsedAmount > 0L) {
            val prevInc = if (editing != null && editing.resolvedType() == TransactionType.INCOME && editing.dateKey == dateKey) {
                editing.amount
            } else 0L
            val newTotalIncome = dashboard.dayIncome - prevInc + parsedAmount
            val net = if (settings.deductShopFromIncome) newTotalIncome - dashboard.dayShopExpense else newTotalIncome
            net - dashboard.reserve.totalReservedDaily - dashboard.dayLivingExpense
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = when {
                    editing != null -> "ویرایش تراکنش"
                    type == TransactionType.INCOME -> "بستن صندوق / ثبت درآمد شب"
                    type == TransactionType.SAVINGS_DEPOSIT -> "واریز به صندوق پس‌انداز"
                    else -> "ثبت خرید و هزینه جدید"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Type switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypePill(
                    label = "خرید / خرج",
                    selected = type == TransactionType.EXPENSE,
                    accent = financeColors.danger,
                    modifier = Modifier.weight(1f).testTag("tx_type_expense"),
                    onClick = {
                        type = TransactionType.EXPENSE
                        if (bucket == FinanceBucket.SAVINGS) bucket = FinanceBucket.HOME
                        category = CategoryPresets.categoriesFor(type, bucket).first()
                    }
                )
                TypePill(
                    label = "درآمد روزانه",
                    selected = type == TransactionType.INCOME,
                    accent = financeColors.income,
                    modifier = Modifier.weight(1f).testTag("tx_type_income"),
                    onClick = {
                        type = TransactionType.INCOME
                        bucket = FinanceBucket.SHOP
                        category = CategoryPresets.categoriesFor(type, bucket).first()
                        if (title.isBlank()) title = "جمع فروش و درآمد روزانه"
                    }
                )
                TypePill(
                    label = "پس‌انداز",
                    selected = type == TransactionType.SAVINGS_DEPOSIT,
                    accent = financeColors.savings,
                    modifier = Modifier.weight(1f).testTag("tx_type_savings"),
                    onClick = {
                        type = TransactionType.SAVINGS_DEPOSIT
                        bucket = FinanceBucket.SAVINGS
                        category = CategoryPresets.categoriesFor(type, bucket).first()
                        if (title.isBlank()) title = "واریز پس‌انداز"
                    }
                )
            }

            // Amount input using VisualTransformation so IME/cursor stay rock-solid
            OutlinedTextField(
                value = amountDigits,
                onValueChange = { raw ->
                    amountDigits = PersianFormat.sanitizeAmountDigits(raw)
                    validationError = null
                },
                visualTransformation = amountTransformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input"),
                label = { Text("مبلغ (${unit.persianLabel}) *") },
                placeholder = { Text("مثلاً ۲۵۰٬۰۰۰") },
                suffix = { Text(unit.persianLabel, style = MaterialTheme.typography.labelLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(16.dp)
            )

            // Quick amount add chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val quickSteps = if (type == TransactionType.INCOME) {
                    listOf(500_000L to "+۵۰۰هـ", 1_000_000L to "+۱م", 5_000_000L to "+۵م", 10_000_000L to "+۱۰م")
                } else {
                    listOf(50_000L to "+۵۰هـ", 100_000L to "+۱۰۰هـ", 250_000L to "+۲۵۰هـ", 500_000L to "+۵۰۰هـ")
                }
                for ((step, label) in quickSteps) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                val next = (parsedAmount + step).coerceAtMost(100_000_000_000_000L)
                                amountDigits = next.toString()
                                validationError = null
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // LIVE Overspend Alert Preview for Expense
            AnimatedVisibility(visible = impactPreview != null) {
                impactPreview?.let { preview ->
                    val (bg, fg, icon) = when (preview.level) {
                        BudgetAlertLevel.OVERSPENT -> Triple(financeColors.dangerContainer, financeColors.danger, Icons.Filled.Warning)
                        BudgetAlertLevel.CAUTION -> Triple(financeColors.warningContainer, financeColors.warning, Icons.Filled.Info)
                        else -> Triple(financeColors.incomeContainer, financeColors.income, Icons.Filled.CheckCircle)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                        Text(
                            text = preview.message,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fg
                        )
                    }
                }
            }

            // LIVE Nightly Calculation Preview for Income
            AnimatedVisibility(visible = incomePreviewRemaining != null) {
                incomePreviewRemaining?.let { rem ->
                    val positive = rem >= 0L
                    val bg = if (positive) financeColors.incomeContainer else financeColors.dangerContainer
                    val fg = if (positive) financeColors.income else financeColors.danger
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "محاسبه خودکار امشب پس از ثبت این درآمد:",
                            style = MaterialTheme.typography.labelMedium,
                            color = fg
                        )
                        Text(
                            text = "سهم تعهدات و پس‌انداز روزانه (${PersianFormat.formatMoney(dashboard.reserve.totalReservedDaily, unit)}) + خرج‌های امروز کنار گذاشته می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = fg
                        )
                        Text(
                            text = if (positive) {
                                "باقی‌مانده قابل خرج امشب: ${PersianFormat.formatMoney(rem, unit)}"
                            } else {
                                "کسری امشب: ${PersianFormat.formatMoney(-rem, unit)} (بیشتر از درآمد خالص)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                }
            }

            // Bucket Selector for Expenses
            if (type == TransactionType.EXPENSE) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "مربوط به کدام بخش است؟",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BucketTile(
                            label = "مغازه",
                            icon = Icons.Filled.Storefront,
                            selected = bucket == FinanceBucket.SHOP,
                            tint = financeColors.shop,
                            container = financeColors.shopContainer,
                            modifier = Modifier.weight(1f).testTag("bucket_shop"),
                            onClick = {
                                bucket = FinanceBucket.SHOP
                                category = CategoryPresets.categoriesFor(type, bucket).first()
                                linkedCommitmentId = null
                            }
                        )
                        BucketTile(
                            label = "خانه",
                            icon = Icons.Filled.Home,
                            selected = bucket == FinanceBucket.HOME,
                            tint = financeColors.home,
                            container = financeColors.homeContainer,
                            modifier = Modifier.weight(1f).testTag("bucket_home"),
                            onClick = {
                                bucket = FinanceBucket.HOME
                                category = CategoryPresets.categoriesFor(type, bucket).first()
                                linkedCommitmentId = null
                            }
                        )
                        BucketTile(
                            label = "زندگی",
                            icon = Icons.Filled.Person,
                            selected = bucket == FinanceBucket.LIFE,
                            tint = financeColors.life,
                            container = financeColors.lifeContainer,
                            modifier = Modifier.weight(1f).testTag("bucket_life"),
                            onClick = {
                                bucket = FinanceBucket.LIFE
                                category = CategoryPresets.categoriesFor(type, bucket).first()
                                linkedCommitmentId = null
                            }
                        )
                        BucketTile(
                            label = "تعهد/قسط",
                            icon = Icons.Filled.ReceiptLong,
                            selected = bucket == FinanceBucket.FIXED_PAYMENT,
                            tint = financeColors.savings,
                            container = financeColors.savingsContainer,
                            modifier = Modifier.weight(1f).testTag("bucket_fixed"),
                            onClick = {
                                bucket = FinanceBucket.FIXED_PAYMENT
                                category = CategoryPresets.categoriesFor(type, bucket).first()
                            }
                        )
                    }
                    if (bucket == FinanceBucket.FIXED_PAYMENT && commitments.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "اتصال به تعهد ماهانه (اختیاری):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in commitments.filter { it.active }) {
                                FilterChip(
                                    selected = linkedCommitmentId == c.id,
                                    onClick = {
                                        if (linkedCommitmentId == c.id) {
                                            linkedCommitmentId = null
                                        } else {
                                            linkedCommitmentId = c.id
                                            if (title.isBlank()) title = "پرداخت ${c.title}"
                                            if (amountDigits.isBlank()) amountDigits = c.monthlyAmount.toString()
                                            category = c.resolvedKind().persianLabel
                                        }
                                    },
                                    label = { Text(c.title, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            // Title input
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(120)
                    validationError = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input"),
                label = {
                    Text(
                        when (type) {
                            TransactionType.INCOME -> "شرح درآمد *"
                            TransactionType.SAVINGS_DEPOSIT -> "شرح پس‌انداز *"
                            TransactionType.EXPENSE -> "نام کالا یا شرح خرید *"
                        }
                    )
                },
                placeholder = {
                    Text(
                        when (type) {
                            TransactionType.INCOME -> "مثلاً فروش کارتخوان و نقدی امشب"
                            TransactionType.SAVINGS_DEPOSIT -> "مثلاً انتقال به حساب پس‌انداز"
                            TransactionType.EXPENSE -> "مثلاً خرید نان و شیر / خرید جنس عمده"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(16.dp)
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "دسته‌بندی",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (preset in presets) {
                        FilterChip(
                            selected = category == preset,
                            onClick = { category = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Date & Payment Method row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tx_date_picker_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = JalaliCalendar.dateKeyToJalali(dateKey).toPersianSlash(),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedTextField(
                    value = timeText,
                    onValueChange = { raw ->
                        val clean = PersianFormat.toAsciiDigits(raw).filter { it in '0'..'9' || it == ':' }.take(5)
                        timeText = clean
                    },
                    visualTransformation = digitsTransformation,
                    modifier = Modifier.width(108.dp),
                    label = { Text("ساعت") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Payment method selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (pm in PaymentMethod.entries) {
                    FilterChip(
                        selected = paymentMethod == pm,
                        onClick = { paymentMethod = pm },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                pm.persianLabel,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            // Optional quantity & note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (type == TransactionType.EXPENSE) {
                    OutlinedTextField(
                        value = quantityNote,
                        onValueChange = { quantityNote = it.take(60) },
                        modifier = Modifier.weight(0.42f),
                        label = { Text("تعداد/وزن") },
                        placeholder = { Text("مثلاً ۲ کیلو") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    modifier = Modifier.weight(if (type == TransactionType.EXPENSE) 0.58f else 1f),
                    label = { Text("یادداشت (اختیاری)") },
                    placeholder = { Text("شماره فاکتور یا توضیح") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = {
                    val amount = PersianFormat.parseAmountInput(amountDigits)
                    val safeTime = if (Regex("^[0-9]{2}:[0-9]{2}$").matches(timeText)) {
                        timeText
                    } else {
                        JalaliCalendar.currentTimeText()
                    }
                    when {
                        amount == null || amount <= 0L -> validationError = "لطفاً مبلغ معتبر و بزرگ‌تر از صفر وارد کنید."
                        title.trim().isEmpty() -> validationError = "لطفاً شرح یا نام کالا را وارد کنید."
                        else -> {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onSave(
                                editing?.id,
                                type,
                                bucket,
                                category.ifBlank { bucket.shortLabel },
                                title.trim(),
                                amount,
                                paymentMethod,
                                dateKey,
                                safeTime,
                                quantityNote.trim().takeIf { it.isNotEmpty() },
                                note.trim().takeIf { it.isNotEmpty() },
                                if (bucket == FinanceBucket.FIXED_PAYMENT) linkedCommitmentId else null
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("tx_save_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (type) {
                        TransactionType.INCOME -> financeColors.income
                        TransactionType.SAVINGS_DEPOSIT -> financeColors.savings
                        TransactionType.EXPENSE -> MaterialTheme.colorScheme.primary
                    }
                )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    val btnIcon = when (type) {
                        TransactionType.INCOME -> Icons.Filled.AccountBalanceWallet
                        TransactionType.SAVINGS_DEPOSIT -> Icons.Filled.Savings
                        TransactionType.EXPENSE -> Icons.Filled.CheckCircle
                    }
                    Icon(btnIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (editing != null) "ذخیره تغییرات" else "ثبت دقیق در حساب‌یار",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            title = "انتخاب تاریخ تراکنش",
            initialDateKey = dateKey,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                dateKey = picked
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun TypePill(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun BucketTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tint: Color,
    container: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) container else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) tint else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
