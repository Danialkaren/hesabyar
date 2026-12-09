package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BudgetAlertLevel
import com.example.data.CurrencyUnit
import com.example.data.DailyDashboardSummary
import com.example.data.DayTrendPoint
import com.example.data.FinanceBucket
import com.example.data.FinanceTransaction
import com.example.data.TransactionType
import com.example.data.UserBudgetSettings
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianFormat

@Composable
fun HomeScreen(
    dashboard: DailyDashboardSummary,
    settings: UserBudgetSettings,
    dayTransactions: List<FinanceTransaction>,
    isTodaySelected: Boolean,
    onStepDay: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onJumpToday: () -> Unit,
    onAddExpense: () -> Unit,
    onAddNightIncome: () -> Unit,
    onAddSavings: () -> Unit,
    onOpenPlanTab: () -> Unit,
    onOpenLedgerTab: () -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val unit = settings.resolvedCurrency()
    var showDatePicker by remember { mutableStateOf(false) }
    var expandReserveDetails by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FinanceTransaction?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header + Jalali Day Selector
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = settings.shopName.ifBlank { "حساب‌یار" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "تراکنش‌های این ماه: ${PersianFormat.toPersianDigits(dashboard.mtdTransactionCount)} مورد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isTodaySelected) {
                            TextButton(
                                onClick = onJumpToday,
                                modifier = Modifier.testTag("home_jump_today")
                            ) {
                                Text("بازگشت به امروز")
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, financeColors.hairline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { onStepDay(-1) },
                                modifier = Modifier.testTag("home_prev_day")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "روز قبل"
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showDatePicker = true }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("home_date_selector"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${dashboard.weekdayName}، ${dashboard.jalaliDate.toPersianFull()}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = { onStepDay(1) },
                                modifier = Modifier.testTag("home_next_day")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "روز بعد"
                                )
                            }
                        }
                    }
                }
            }

            // 2. Smart Alert Banner (Overspend, Caution, or Setup Prompt)
            if (dashboard.alertLevel != BudgetAlertLevel.SAFE) {
                item(key = "alert_banner") {
                    AlertBannerCard(
                        dashboard = dashboard,
                        onOpenPlanTab = onOpenPlanTab,
                        onAddNightIncome = onAddNightIncome
                    )
                }
            }

            // 3. Hero Card: Tonight's Safe-to-Spend
            item(key = "hero_card") {
                TonightHeroCard(
                    dashboard = dashboard,
                    unit = unit,
                    onAddExpense = onAddExpense,
                    onAddNightIncome = onAddNightIncome
                )
            }

            // 4. Quick Mini Metric Tiles (Today's Income / Living / Shop / Savings)
            item(key = "quick_tiles") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactKpiCard(
                        label = "درآمد روز",
                        value = PersianFormat.formatNumber(dashboard.dayIncome),
                        unitLabel = unit.persianLabel,
                        accent = financeColors.income,
                        modifier = Modifier.weight(1f)
                    )
                    CompactKpiCard(
                        label = "خرید مغازه",
                        value = PersianFormat.formatNumber(dashboard.dayShopExpense),
                        unitLabel = unit.persianLabel,
                        accent = financeColors.shop,
                        modifier = Modifier.weight(1f)
                    )
                    CompactKpiCard(
                        label = "خانه و زندگی",
                        value = PersianFormat.formatNumber(dashboard.dayHomeExpense + dashboard.dayLifeExpense),
                        unitLabel = unit.persianLabel,
                        accent = financeColors.home,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 5. Transparent Nightly Auto-Calculation Waterfall
            item(key = "waterfall") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "محاسبه خودکار امشب",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "بر اساس سررسید • ماه ${PersianFormat.toPersianDigits(dashboard.reserve.daysInMonth)} روزه",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        WaterfallRow(
                            label = "درآمد ثبت‌شده امروز",
                            amount = dashboard.dayIncome,
                            unit = unit,
                            color = financeColors.income,
                            prefix = "+"
                        )
                        if (settings.deductShopFromIncome && dashboard.dayShopExpense > 0L) {
                            WaterfallRow(
                                label = "خرید جنس و هزینه مغازه",
                                amount = dashboard.dayShopExpense,
                                unit = unit,
                                color = financeColors.shop,
                                prefix = "−"
                            )
                        }

                        // Expandable fixed obligations daily reserve
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandReserveDetails = !expandReserveDetails }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "کنارگذاری روزانه اجاره و اقساط",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = if (expandReserveDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "\u200E−${PersianFormat.formatMoney(dashboard.reserve.totalFixedDaily, unit)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        AnimatedVisibility(visible = expandReserveDetails) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (dashboard.reserve.totalFixedMonthly == 0L) {
                                    Text(
                                        text = "هنوز اجاره یا قسطی تعریف نشده است.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val activeCommitments = dashboard.commitmentProgressList.filter {
                                        it.commitment.active && it.commitment.monthlyAmount > 0L
                                    }
                                    for (item in activeCommitments) {
                                        val deadlineTag = when {
                                            item.isSettledThisCycle -> "تسویه شد"
                                            item.isDueToday -> "امروز سررسید"
                                            else -> "${PersianFormat.toPersianDigits(item.daysUntilDue)} روز تا ${item.nextDueDate.toPersianDayMonth()}"
                                        }
                                        SubReserveLine(
                                            label = "${item.commitment.title} ($deadlineTag)",
                                            amount = item.dailyShare,
                                            unit = unit
                                        )
                                    }
                                }
                            }
                        }

                        WaterfallRow(
                            label = if (dashboard.reserve.isSavingsGoalSettled) {
                                "کنارگذاری روزانه پس‌انداز (تکمیل شد)"
                            } else {
                                "کنارگذاری روزانه پس‌انداز"
                            },
                            amount = dashboard.reserve.savingsGoalDaily,
                            unit = unit,
                            color = financeColors.savings,
                            prefix = "−"
                        )
                        WaterfallRow(
                            label = if (settings.deductShopFromIncome) "خرج خانه و زندگی امروز" else "کل خریدهای امروز",
                            amount = dashboard.dayLivingExpense,
                            unit = unit,
                            color = financeColors.danger,
                            prefix = "−"
                        )

                        HorizontalDivider(color = financeColors.hairline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (dashboard.dayIncomeCount > 0) "باقی‌مانده قابل خرج امشب" else "تراز فعلی (قبل از درآمد شب)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = PersianFormat.formatMoney(dashboard.tonightRemaining, unit, showPlusSign = true),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    dashboard.dayIncomeCount == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                    dashboard.tonightRemaining < 0L -> financeColors.danger
                                    else -> financeColors.income
                                }
                            )
                        }

                        if (dashboard.dayFixedPaid > 0L || dashboard.daySavingsDeposited > 0L) {
                            Text(
                                text = buildString {
                                    append("خارج از سهم خرج روزانه: ")
                                    if (dashboard.dayFixedPaid > 0L) {
                                        append("پرداخت اجاره/قسط ${PersianFormat.formatMoney(dashboard.dayFixedPaid, unit)}")
                                    }
                                    if (dashboard.dayFixedPaid > 0L && dashboard.daySavingsDeposited > 0L) append(" • ")
                                    if (dashboard.daySavingsDeposited > 0L) {
                                        append("واریز پس‌انداز ${PersianFormat.formatMoney(dashboard.daySavingsDeposited, unit)}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 6. Month-to-Date Envelopes & 7-Day Cashflow Chart
            item(key = "mtd_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "وضعیت ${dashboard.jalaliDate.toPersianMonthYear()} (روز ${PersianFormat.toPersianDigits(dashboard.daysElapsedInMonth)})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = onAddSavings) {
                                Icon(Icons.Filled.Savings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("پس‌انداز", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (settings.carryOverEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (dashboard.mtdSafeBalance >= 0L) financeColors.incomeContainer
                                        else financeColors.dangerContainer
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تراز آزاد تجمعی ماه تا امروز",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (dashboard.mtdSafeBalance >= 0L) financeColors.income else financeColors.danger
                                )
                                Text(
                                    text = PersianFormat.formatMoney(dashboard.mtdSafeBalance, unit, showPlusSign = true),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (dashboard.mtdSafeBalance >= 0L) financeColors.income else financeColors.danger
                                )
                            }
                        }

                        // Savings goal progress bar
                        val savingsGoal = dashboard.reserve.savingsGoalMonthly
                        if (savingsGoal > 0L) {
                            val ratio = (dashboard.mtdSavingsDeposited.toFloat() / savingsGoal.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("واریزی پس‌انداز این ماه", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${PersianFormat.formatNumber(dashboard.mtdSavingsDeposited)} از ${PersianFormat.formatMoney(savingsGoal, unit)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = financeColors.savings
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = financeColors.savings,
                                    trackColor = financeColors.savingsContainer,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }

                        // Fixed commitments paid bar
                        val fixedGoal = dashboard.reserve.totalFixedMonthly
                        if (fixedGoal > 0L) {
                            val ratio = (dashboard.mtdFixedPaid.toFloat() / fixedGoal.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("پرداخت اجاره و اقساط ماه", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${PersianFormat.formatNumber(dashboard.mtdFixedPaid)} از ${PersianFormat.formatMoney(fixedGoal, unit)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }

                        // 7-day cashflow bar chart
                        if (dashboard.last7DaysTrend.any { it.income > 0L || it.expense > 0L }) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "روند ۷ روز اخیر (درآمد سبز • هزینه قرمز)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SevenDayBarChart(
                                points = dashboard.last7DaysTrend,
                                incomeColor = financeColors.income,
                                expenseColor = financeColors.danger
                            )
                        }
                    }
                }
            }

            // 7. Day's Transactions Header
            item(key = "day_tx_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "لیست ثبت‌شده‌های این روز (${PersianFormat.toPersianDigits(dayTransactions.size)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onOpenLedgerTab) {
                        Text("همه تراکنش‌ها")
                    }
                }
            }

            if (dayTransactions.isEmpty()) {
                item(key = "empty_day") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, financeColors.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "برای این روز هنوز خرید یا درآمدی ثبت نشده",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "بعد از هر خرید دکمه «ثبت خرید» را بزنید و آخر شب درآمد روزانه‌تان را وارد کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(dayTransactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        unit = unit,
                        onClick = { onEditTransaction(tx) },
                        onDeleteClick = { pendingDelete = tx }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            title = "انتخاب روز برای بررسی و ثبت",
            initialDateKey = dashboard.selectedDateKey,
            onDismiss = { showDatePicker = false },
            onDateSelected = { key ->
                onSelectDate(key)
                showDatePicker = false
            }
        )
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف تراکنش") },
            text = {
                Text("آیا از حذف «${tx.title}» به مبلغ ${PersianFormat.formatMoney(tx.amount, unit)} مطمئن هستید؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun AlertBannerCard(
    dashboard: DailyDashboardSummary,
    onOpenPlanTab: () -> Unit,
    onAddNightIncome: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val (bg, fg, icon, actionLabel, action) = when (dashboard.alertLevel) {
        BudgetAlertLevel.NO_PLAN -> BannerStyle(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Filled.Tune,
            "تنظیم تعهدات",
            onOpenPlanTab
        )
        BudgetAlertLevel.WAITING_INCOME -> BannerStyle(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Filled.NightlightRound,
            "ثبت درآمد شب",
            onAddNightIncome
        )
        BudgetAlertLevel.CAUTION -> BannerStyle(
            financeColors.warningContainer,
            financeColors.warning,
            Icons.Filled.Info,
            null,
            null
        )
        BudgetAlertLevel.OVERSPENT -> BannerStyle(
            financeColors.dangerContainer,
            financeColors.danger,
            Icons.Filled.Warning,
            null,
            null
        )
        BudgetAlertLevel.SAFE -> BannerStyle(
            financeColors.incomeContainer,
            financeColors.income,
            Icons.Filled.CheckCircle,
            null,
            null
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_alert_banner"),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = dashboard.alertTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                Text(
                    text = dashboard.alertSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.9f)
                )
            }
            if (actionLabel != null && action != null) {
                TextButton(onClick = action) {
                    Text(actionLabel, color = fg, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private data class BannerStyle(
    val bg: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val actionLabel: String?,
    val action: (() -> Unit)?
)

@Composable
private fun TonightHeroCard(
    dashboard: DailyDashboardSummary,
    unit: CurrencyUnit,
    onAddExpense: () -> Unit,
    onAddNightIncome: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val isOverspent = dashboard.dayIncomeCount > 0 && dashboard.tonightRemaining < 0L
    val gradientColors = if (isOverspent) {
        listOf(Color(0xFF7B1F16), Color(0xFFA63022))
    } else {
        listOf(financeColors.heroStart, financeColors.heroEnd)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(gradientColors))
            .drawBehind {
                // Subtle Persian geometric arc motif
                val ringColor = Color.White.copy(alpha = 0.07f)
                drawCircle(
                    color = ringColor,
                    radius = size.height * 0.85f,
                    center = Offset(size.width * 0.1f, size.height * 0.15f),
                    style = Stroke(width = 24f)
                )
                drawCircle(
                    color = Color(0xFFE6B34B).copy(alpha = 0.10f),
                    radius = size.height * 0.55f,
                    center = Offset(size.width * 0.92f, size.height * 0.85f),
                    style = Stroke(width = 16f)
                )
            }
            .padding(20.dp)
            .testTag("tonight_hero_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (dashboard.dayIncomeCount > 0) {
                        if (isOverspent) "کسری و اضافه‌خرج امشب" else "باقی‌مانده قابل خرج امشب"
                    } else {
                        "خرج ثبت‌شده امروز (تا الان)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "درآمد ملزم روزانه: ${PersianFormat.formatNumber(dashboard.reserve.totalReservedDaily)}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFE5A8)
                    )
                }
            }

            val mainValue = if (dashboard.dayIncomeCount > 0) {
                dashboard.tonightRemaining
            } else {
                dashboard.dayHomeExpense + dashboard.dayLifeExpense + dashboard.dayShopExpense
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = PersianFormat.formatNumber(mainValue),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = unit.persianLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (dashboard.dayIncomeCount > 0) {
                val pct = dashboard.dayBudgetUsedPercent.coerceIn(0, 100)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "مصرف از بودجه آزاد امشب",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = PersianFormat.formatPercent(dashboard.dayBudgetUsedPercent),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFE5A8)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isOverspent) Color(0xFFFFB4A8) else Color(0xFFE6B34B),
                        trackColor = Color.White.copy(alpha = 0.22f),
                        strokeCap = StrokeCap.Round
                    )
                }
            } else {
                Text(
                    text = if (dashboard.reserve.totalReservedDaily > 0L) {
                        "حداقل درآمد خالص ملزم امشب: ${PersianFormat.formatMoney(dashboard.reserve.totalReservedDaily, unit)} (برای پوشش تعهدات و پس‌انداز). آخر شب فروش روز را ثبت کنید."
                    } else {
                        "آخر شب درآمدتان را ثبت کنید تا پس از کسر اجاره، قسط و پس‌انداز، مبلغ آزاد امشب نمایش داده شود."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddExpense,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_add_expense_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0A4742)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ثبت خرید", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = onAddNightIncome,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_add_income_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE6B34B),
                        contentColor = Color(0xFF281A00)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("درآمد شب", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CompactKpiCard(
    label: String,
    value: String,
    unitLabel: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.hairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun WaterfallRow(
    label: String,
    amount: Long,
    unit: CurrencyUnit,
    color: Color,
    prefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (amount == 0L) PersianFormat.formatMoney(0L, unit) else "\u200E$prefix${PersianFormat.formatMoney(amount, unit)}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (amount == 0L) MaterialTheme.colorScheme.onSurfaceVariant else color
        )
    }
}

@Composable
private fun SubReserveLine(label: String, amount: Long, unit: CurrencyUnit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            PersianFormat.formatMoney(amount, unit),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SevenDayBarChart(
    points: List<DayTrendPoint>,
    incomeColor: Color,
    expenseColor: Color
) {
    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val groupW = size.width / count
            val barW = (groupW * 0.28f).coerceIn(6f, 22f)
            val gap = 4f
            for ((i, p) in points.withIndex()) {
                val centerX = i * groupW + groupW / 2f
                val incH = (p.income.toFloat() / maxVal.toFloat()) * (size.height - 8f)
                val expH = (p.expense.toFloat() / maxVal.toFloat()) * (size.height - 8f)
                if (incH > 0f) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barW - gap / 2f, size.height - incH.coerceAtLeast(6f)),
                        size = Size(barW, incH.coerceAtLeast(6f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                if (expH > 0f) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + gap / 2f, size.height - expH.coerceAtLeast(6f)),
                        size = Size(barW, expH.coerceAtLeast(6f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            for (p in points) {
                Text(
                    text = p.shortJalaliLabel,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    transaction: FinanceTransaction,
    unit: CurrencyUnit,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    showDateBadge: Boolean = false
) {
    val financeColors = LocalFinanceColors.current
    val txType = transaction.resolvedType()
    val txBucket = transaction.resolvedBucket()

    val (icon, tint, container) = when (txType) {
        TransactionType.INCOME -> Triple(Icons.Filled.AccountBalanceWallet, financeColors.income, financeColors.incomeContainer)
        TransactionType.SAVINGS_DEPOSIT -> Triple(Icons.Filled.Savings, financeColors.savings, financeColors.savingsContainer)
        TransactionType.EXPENSE -> when (txBucket) {
            FinanceBucket.SHOP -> Triple(Icons.Filled.Storefront, financeColors.shop, financeColors.shopContainer)
            FinanceBucket.HOME -> Triple(Icons.Filled.Home, financeColors.home, financeColors.homeContainer)
            FinanceBucket.LIFE -> Triple(Icons.Filled.Person, financeColors.life, financeColors.lifeContainer)
            FinanceBucket.FIXED_PAYMENT -> Triple(Icons.Filled.ReceiptLong, financeColors.savings, financeColors.savingsContainer)
            FinanceBucket.SAVINGS -> Triple(Icons.Filled.Savings, financeColors.savings, financeColors.savingsContainer)
        }
    }

    val amountPrefix = when (txType) {
        TransactionType.INCOME -> "+"
        TransactionType.SAVINGS_DEPOSIT -> ""
        TransactionType.EXPENSE -> "−"
    }
    val amountColor = when (txType) {
        TransactionType.INCOME -> financeColors.income
        TransactionType.SAVINGS_DEPOSIT -> financeColors.savings
        TransactionType.EXPENSE -> financeColors.danger
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("tx_item_${transaction.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = txBucket.shortLabel, tint = tint, modifier = Modifier.size(21.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = transaction.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    add(txBucket.shortLabel)
                    if (transaction.category.isNotBlank()) add(transaction.category)
                    if (!transaction.quantityNote.isNullOrBlank()) add(transaction.quantityNote)
                    add(transaction.resolvedPayment().persianLabel)
                    if (showDateBadge) {
                        add(PersianFormat.toPersianDigits(transaction.jalaliDate))
                    }
                    add(PersianFormat.toPersianDigits(transaction.timeText))
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!transaction.note.isNullOrBlank()) {
                    Text(
                        text = transaction.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "\u200E$amountPrefix${PersianFormat.formatNumber(transaction.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = amountColor,
                    maxLines = 1
                )
                Text(
                    text = unit.persianLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "حذف تراکنش",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
