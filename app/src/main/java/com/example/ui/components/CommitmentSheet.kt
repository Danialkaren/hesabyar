package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.CommitmentKind
import com.example.data.CurrencyUnit
import com.example.data.FinanceCalculator
import com.example.data.MonthlyCommitment
import com.example.ui.theme.LocalFinanceColors
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormat

private enum class DeadlineInputMode {
    DAYS_COUNT,
    CALENDAR_DATE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommitmentEditorSheet(
    editing: MonthlyCommitment?,
    currencyUnit: CurrencyUnit,
    referenceDate: JalaliDate = JalaliCalendar.todayJalali(),
    paidThisMonth: Long = 0L,
    autoReservedPrior: Long = 0L,
    priorIncomeDaysCount: Int = 0,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        kind: CommitmentKind,
        monthlyAmount: Long,
        dueDay: Int,
        active: Boolean,
        note: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    val daysInCurrentMonth = remember(referenceDate) { referenceDate.daysInThisMonth() }
    val maxCycleDate = remember(referenceDate, daysInCurrentMonth) {
        FinanceCalculator.targetDateForDeadlineDays(referenceDate, daysInCurrentMonth)
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val amountTransformation = remember { PersianAmountVisualTransformation() }
    val digitsTransformation = remember { PersianDigitsVisualTransformation() }

    val initialDaysLeft = remember(editing, referenceDate, daysInCurrentMonth) {
        if (editing != null) {
            FinanceCalculator.computeCommitmentSchedule(
                referenceDate = referenceDate,
                dueDay = editing.dueDay,
                monthlyAmount = editing.monthlyAmount,
                paidThisMonth = paidThisMonth,
                active = editing.active,
                autoReservedPriorDays = autoReservedPrior,
                priorIncomeDaysCount = priorIncomeDaysCount
            ).daysUntilDue.coerceIn(1, daysInCurrentMonth)
        } else {
            daysInCurrentMonth
        }
    }

    var kind by remember(editing) { mutableStateOf(editing?.resolvedKind() ?: CommitmentKind.HOME_RENT) }
    var title by remember(editing) { mutableStateOf(editing?.title ?: CommitmentKind.HOME_RENT.persianLabel) }
    var amountDigits by remember(editing) { mutableStateOf(editing?.monthlyAmount?.toString() ?: "") }
    var deadlineMode by remember(editing) { mutableStateOf(DeadlineInputMode.DAYS_COUNT) }
    var daysLeftText by remember(editing, referenceDate) { mutableStateOf(initialDaysLeft.toString()) }
    var active by remember(editing) { mutableStateOf(editing?.active ?: true) }
    var note by remember(editing) { mutableStateOf(editing?.note.orEmpty()) }
    var showDatePicker by remember(editing) { mutableStateOf(false) }
    var calendarNotice by remember(editing) { mutableStateOf<String?>(null) }
    var errorText by remember(editing) { mutableStateOf<String?>(null) }

    val parsedAmount = remember(amountDigits) { PersianFormat.parseAmountInput(amountDigits) ?: 0L }
    val parsedDaysLeft = remember(daysLeftText) {
        PersianFormat.toAsciiDigits(daysLeftText).toIntOrNull()
    }
    val isDaysValid = parsedDaysLeft != null && parsedDaysLeft in 1..daysInCurrentMonth

    val derivedDueDay = remember(parsedDaysLeft, referenceDate, daysInCurrentMonth) {
        if (parsedDaysLeft != null && parsedDaysLeft in 1..daysInCurrentMonth) {
            FinanceCalculator.dueDayForDeadlineDays(referenceDate, parsedDaysLeft)
        } else null
    }
    val derivedTargetDate = remember(parsedDaysLeft, referenceDate, daysInCurrentMonth) {
        if (parsedDaysLeft != null && parsedDaysLeft in 1..daysInCurrentMonth) {
            FinanceCalculator.targetDateForDeadlineDays(referenceDate, parsedDaysLeft)
        } else null
    }
    val derivedTargetWeekday = remember(derivedTargetDate) {
        derivedTargetDate?.let { JalaliCalendar.weekdayNamePersian(it.toGregorianDateKey()) }.orEmpty()
    }

    val schedule = remember(
        parsedAmount,
        derivedDueDay,
        referenceDate,
        paidThisMonth,
        autoReservedPrior,
        priorIncomeDaysCount
    ) {
        if (parsedAmount > 0L && derivedDueDay != null) {
            FinanceCalculator.computeCommitmentSchedule(
                referenceDate = referenceDate,
                dueDay = derivedDueDay,
                monthlyAmount = parsedAmount,
                paidThisMonth = paidThisMonth,
                active = true,
                autoReservedPriorDays = autoReservedPrior,
                priorIncomeDaysCount = priorIncomeDaysCount
            )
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
                text = if (editing != null) "ویرایش تعهد و مهلت پرداخت" else "افزودن تعهد ماهانه (اجاره / قسط)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "نوع تعهد",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (k in CommitmentKind.entries) {
                    FilterChip(
                        selected = kind == k,
                        onClick = {
                            val previousDefault = kind.persianLabel
                            kind = k
                            if (title.isBlank() || title == previousDefault) {
                                title = k.persianLabel
                            }
                        },
                        label = { Text(k.persianLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(80)
                    errorText = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("commitment_title_input"),
                label = { Text("عنوان تعهد *") },
                placeholder = { Text("مثلاً اجاره خانه / اجاره مغازه / قسط بانک") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(16.dp)
            )

            OutlinedTextField(
                value = amountDigits,
                onValueChange = {
                    amountDigits = PersianFormat.sanitizeAmountDigits(it)
                    errorText = null
                },
                visualTransformation = amountTransformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("commitment_amount_input"),
                label = { Text("مبلغ کل (${currencyUnit.persianLabel}) *") },
                placeholder = { Text("مثلاً ۱۸٬۰۰۰٬۰۰۰") },
                suffix = { Text(currencyUnit.persianLabel, style = MaterialTheme.typography.labelLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(16.dp)
            )

            // Dual Deadline Selector: Number of Days Left <-> Jalali Calendar Date
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "روش تعیین مهلت پرداخت (از ${referenceDate.toPersianDayMonth()} به بعد)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeadlineModePill(
                        label = "تعداد روز مهلت",
                        icon = Icons.Filled.Schedule,
                        selected = deadlineMode == DeadlineInputMode.DAYS_COUNT,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deadline_mode_days"),
                        onClick = {
                            deadlineMode = DeadlineInputMode.DAYS_COUNT
                            calendarNotice = null
                        }
                    )
                    DeadlineModePill(
                        label = "انتخاب از تقویم",
                        icon = Icons.Filled.CalendarMonth,
                        selected = deadlineMode == DeadlineInputMode.CALENDAR_DATE,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deadline_mode_calendar"),
                        onClick = {
                            deadlineMode = DeadlineInputMode.CALENDAR_DATE
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            showDatePicker = true
                        }
                    )
                }

                if (deadlineMode == DeadlineInputMode.DAYS_COUNT) {
                    OutlinedTextField(
                        value = daysLeftText,
                        onValueChange = { raw ->
                            val digits = PersianFormat.toAsciiDigits(raw).filter { it in '0'..'9' }.take(2)
                            daysLeftText = digits
                            calendarNotice = null
                            errorText = null
                        },
                        visualTransformation = digitsTransformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("commitment_days_left_input"),
                        label = {
                            Text("چند روز مهلت دارید؟ (۱ تا ${PersianFormat.toPersianDigits(daysInCurrentMonth)} روز)")
                        },
                        placeholder = { Text("مثلاً ۲۴") },
                        suffix = { Text("روز (شامل امشب)", style = MaterialTheme.typography.labelMedium) },
                        isError = daysLeftText.isNotEmpty() && !isDaysValid,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Quick deadline day presets
                    val quickDays = remember(daysInCurrentMonth) {
                        listOf(7, 15, 20, 24, daysInCurrentMonth).distinct().filter { it in 1..daysInCurrentMonth }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (d in quickDays) {
                            val selected = parsedDaysLeft == d
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        daysLeftText = d.toString()
                                        calendarNotice = null
                                        errorText = null
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${PersianFormat.toPersianDigits(d)} روز",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (derivedTargetDate != null && derivedDueDay != null) {
                        Text(
                            text = "تاریخ سررسید در تقویم: $derivedTargetWeekday، ${derivedTargetDate.toPersianFull()} (روز ${PersianFormat.toPersianDigits(derivedDueDay)} هر ماه)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showDatePicker = true }
                            .testTag("commitment_calendar_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = "انتخاب تاریخ سررسید",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = derivedTargetDate?.let { "$derivedTargetWeekday، ${it.toPersianFull()}" }
                                            ?: "انتخاب تاریخ از تقویم شمسی",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "بازه مجاز: امروز تا ${maxCycleDate.toPersianDayMonth()} (لمس برای تغییر)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (parsedDaysLeft != null && isDaysValid) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = if (parsedDaysLeft == 1) "امروز" else "${PersianFormat.toPersianDigits(parsedDaysLeft)} روز",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                calendarNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = financeColors.warning,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Instant Live Accounting Card: exact amount ÷ remaining days = nightly share
            if (parsedAmount > 0L) {
                val activeSchedule = schedule
                val containerBg = when {
                    activeSchedule == null -> financeColors.warningContainer
                    activeSchedule.isSettledThisCycle -> financeColors.incomeContainer
                    activeSchedule.isDueToday -> financeColors.warningContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val contentFg = when {
                    activeSchedule == null -> financeColors.warning
                    activeSchedule.isSettledThisCycle -> financeColors.income
                    activeSchedule.isDueToday -> financeColors.warning
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(
                    color = containerBg,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, contentFg.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("commitment_daily_preview")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (activeSchedule == null) {
                            Text(
                                text = "تعداد روز مهلت را بین ۱ تا ${PersianFormat.toPersianDigits(daysInCurrentMonth)} روز وارد کنید تا سهم هر شب محاسبه شود.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = contentFg
                            )
                        } else if (activeSchedule.isSettledThisCycle) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = contentFg, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "این دوره تا ${activeSchedule.nextDueDate.toPersianDayMonth()} کامل پوشش داده شده است (سهم امشب: ۰ ${currencyUnit.persianLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = contentFg
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Calculate,
                                        contentDescription = null,
                                        tint = contentFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "کنارگذاری ملزم هر شب",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = contentFg
                                    )
                                }
                                Text(
                                    text = if (activeSchedule.isDueToday) {
                                        "سررسید امروز"
                                    } else {
                                        "${PersianFormat.toPersianDigits(activeSchedule.daysUntilDue)} روز تا ${activeSchedule.nextDueDate.toPersianDayMonth()}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = contentFg
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = PersianFormat.formatMoney(activeSchedule.dailyShare, currencyUnit),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = contentFg
                                )
                                Text(
                                    text = "/ در روز",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentFg.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }

                            HorizontalDivider(color = contentFg.copy(alpha = 0.18f))

                            Text(
                                text = "فرمول دقیق: ${PersianFormat.formatNumber(activeSchedule.targetAmountForCycle)} ${currencyUnit.persianLabel} ÷ ${PersianFormat.toPersianDigits(activeSchedule.daysUntilDue)} روز = ${PersianFormat.formatNumber(activeSchedule.dailyShare)} ${currencyUnit.persianLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = contentFg
                            )

                            if (activeSchedule.alreadyCovered > 0L) {
                                val detail = buildString {
                                    if (!activeSchedule.isNextMonth && paidThisMonth > 0L) {
                                        append("پرداخت‌شده: ${PersianFormat.formatMoney(paidThisMonth, currencyUnit)}")
                                    }
                                    if (activeSchedule.autoReservedPriorDays > 0L) {
                                        if (isNotEmpty()) append(" • ")
                                        append("کنارگذاشته در ${PersianFormat.toPersianDigits(activeSchedule.priorIncomeDaysCount)} شب قبل: ${PersianFormat.formatMoney(activeSchedule.autoReservedPriorDays, currencyUnit)}")
                                    }
                                }
                                if (detail.isNotEmpty()) {
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentFg.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(240) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("یادداشت (اختیاری)") },
                placeholder = { Text("شماره حساب، نام صاحب‌خانه یا شماره چک") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("محاسبه در درآمد ملزم روزانه", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "اگر غیرفعال شود از درآمد هر شب کسر نمی‌گردد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = active, onCheckedChange = { active = it })
            }

            errorText?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = {
                    val amount = PersianFormat.parseAmountInput(amountDigits)
                    val dueDay = derivedDueDay
                    when {
                        title.trim().isEmpty() -> errorText = "عنوان تعهد را وارد کنید."
                        amount == null || amount <= 0L -> errorText = "مبلغ معتبر و بزرگ‌تر از صفر وارد کنید."
                        dueDay == null -> errorText = "تعداد روز مهلت باید بین ۱ تا ${PersianFormat.toPersianDigits(daysInCurrentMonth)} روز باشد."
                        else -> {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onSave(
                                editing?.id,
                                title.trim(),
                                kind,
                                amount,
                                dueDay,
                                active,
                                note.trim().takeIf { it.isNotEmpty() }
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("commitment_save_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (editing != null) "ذخیره تغییرات" else "ثبت تعهد در محاسبه روزانه",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialPickerKey = (derivedTargetDate ?: maxCycleDate).toGregorianDateKey()
        JalaliDatePickerDialog(
            title = "انتخاب تاریخ سررسید پرداخت",
            initialDateKey = initialPickerKey,
            onDismiss = { showDatePicker = false },
            onDateSelected = { pickedKey ->
                val pickedJalali = JalaliCalendar.dateKeyToJalali(pickedKey)
                val diffInclusive = JalaliCalendar.daysBetweenInclusive(referenceDate, pickedJalali)
                when {
                    diffInclusive < 1 -> {
                        daysLeftText = "1"
                        calendarNotice = "تاریخ قبل از امروز انتخاب شد؛ روی امروز (۱ روز مهلت) تنظیم گردید."
                    }
                    diffInclusive > daysInCurrentMonth -> {
                        daysLeftText = daysInCurrentMonth.toString()
                        calendarNotice = "حداکثر بازه تعهد ماهانه ${PersianFormat.toPersianDigits(daysInCurrentMonth)} روز (تا ${maxCycleDate.toPersianDayMonth()}) است؛ روی ${PersianFormat.toPersianDigits(daysInCurrentMonth)} روز تنظیم شد."
                    }
                    else -> {
                        daysLeftText = diffInclusive.toString()
                        calendarNotice = null
                    }
                }
                errorText = null
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun DeadlineModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
