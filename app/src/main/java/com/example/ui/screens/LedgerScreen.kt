package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyUnit
import com.example.data.FinanceBucket
import com.example.data.FinanceTransaction
import com.example.data.TransactionType
import com.example.ui.theme.LocalFinanceColors
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormat

private enum class LedgerFilter(val label: String) {
    ALL("همه"),
    INCOME("درآمد"),
    SHOP("مغازه"),
    HOME("خانه"),
    LIFE("زندگی"),
    FIXED("تعهدات و قسط"),
    SAVINGS("پس‌انداز")
}

private data class LedgerTotals(
    val income: Long,
    val expense: Long,
    val savings: Long
)

private data class LedgerDayGroup(
    val dateKey: String,
    val headerLabel: String,
    val dayIncome: Long,
    val dayExpense: Long,
    val transactions: List<FinanceTransaction>
)

/**
 * High-volume searchable & filterable transaction ledger engineered for 300+ tx/month
 * using memoized filtering, stable LazyColumn keys, and grouped Jalali day headers.
 */
@Composable
fun LedgerScreen(
    allTransactions: List<FinanceTransaction>,
    unit: CurrencyUnit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val todayJ = remember { JalaliCalendar.todayJalali() }

    var filterYear by remember { mutableIntStateOf(todayJ.year) }
    var filterMonth by remember { mutableIntStateOf(todayJ.month) }
    var showAllMonths by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LedgerFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<FinanceTransaction?>(null) }

    val targetMonthKey = remember(filterYear, filterMonth) {
        JalaliDate(filterYear, filterMonth, 1).toAsciiMonthKey()
    }

    val filtered = remember(allTransactions, targetMonthKey, showAllMonths, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        val qAscii = PersianFormat.toAsciiDigits(q)
        allTransactions.filter { tx ->
            if (!showAllMonths && tx.jalaliMonthKey != targetMonthKey) return@filter false
            val matchesBucket = when (activeFilter) {
                LedgerFilter.ALL -> true
                LedgerFilter.INCOME -> tx.resolvedType() == TransactionType.INCOME
                LedgerFilter.SAVINGS -> tx.resolvedType() == TransactionType.SAVINGS_DEPOSIT ||
                    tx.resolvedBucket() == FinanceBucket.SAVINGS
                LedgerFilter.SHOP -> tx.resolvedType() == TransactionType.EXPENSE &&
                    tx.resolvedBucket() == FinanceBucket.SHOP
                LedgerFilter.HOME -> tx.resolvedType() == TransactionType.EXPENSE &&
                    tx.resolvedBucket() == FinanceBucket.HOME
                LedgerFilter.LIFE -> tx.resolvedType() == TransactionType.EXPENSE &&
                    tx.resolvedBucket() == FinanceBucket.LIFE
                LedgerFilter.FIXED -> tx.resolvedType() == TransactionType.EXPENSE &&
                    tx.resolvedBucket() == FinanceBucket.FIXED_PAYMENT
            }
            if (!matchesBucket) return@filter false
            if (q.isEmpty()) return@filter true
            tx.title.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.note.orEmpty().lowercase().contains(q) ||
                tx.quantityNote.orEmpty().lowercase().contains(q) ||
                tx.jalaliDate.contains(qAscii) ||
                tx.amount.toString().contains(qAscii)
        }
    }

    val totals = remember(filtered) {
        var inc = 0L
        var exp = 0L
        var sav = 0L
        for (tx in filtered) {
            when (tx.resolvedType()) {
                TransactionType.INCOME -> inc += tx.amount
                TransactionType.EXPENSE -> exp += tx.amount
                TransactionType.SAVINGS_DEPOSIT -> sav += tx.amount
            }
        }
        LedgerTotals(income = inc, expense = exp, savings = sav)
    }

    val groupedByDay = remember(filtered) {
        filtered.groupBy { it.dateKey }.entries
            .sortedByDescending { it.key }
            .map { (dateKey, dayList) ->
                val jalali = JalaliCalendar.dateKeyToJalali(dateKey)
                val weekday = JalaliCalendar.weekdayNamePersian(dateKey)
                var dayInc = 0L
                var dayExp = 0L
                for (tx in dayList) {
                    when (tx.resolvedType()) {
                        TransactionType.INCOME -> dayInc += tx.amount
                        TransactionType.EXPENSE -> dayExp += tx.amount
                        TransactionType.SAVINGS_DEPOSIT -> Unit
                    }
                }
                LedgerDayGroup(
                    dateKey = dateKey,
                    headerLabel = "$weekday، ${jalali.toPersianFull()}",
                    dayIncome = dayInc,
                    dayExpense = dayExp,
                    transactions = dayList
                )
            }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "ledger_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "دفتر کل تراکنش‌ها",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        FilterChip(
                            selected = showAllMonths,
                            onClick = { showAllMonths = !showAllMonths },
                            label = { Text("همه ماه‌ها", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("ledger_all_months_chip")
                        )
                    }

                    if (!showAllMonths) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, financeColors.hairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = {
                                        val (ny, nm) = JalaliCalendar.previousJalaliMonth(filterYear, filterMonth)
                                        filterYear = ny
                                        filterMonth = nm
                                    },
                                    modifier = Modifier.testTag("ledger_prev_month")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه قبل")
                                }
                                Text(
                                    text = "${JalaliCalendar.monthName(filterMonth)} ${PersianFormat.toPersianDigits(filterYear)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = {
                                        val (ny, nm) = JalaliCalendar.nextJalaliMonth(filterYear, filterMonth)
                                        filterYear = ny
                                        filterMonth = nm
                                    },
                                    modifier = Modifier.testTag("ledger_next_month")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه بعد")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_search_input"),
                        placeholder = { Text("جستجو در نام کالا، دسته، مبلغ یا یادداشت...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "جستجو") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "پاک کردن جستجو")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (f in LedgerFilter.entries) {
                            FilterChip(
                                selected = activeFilter == f,
                                onClick = { activeFilter = f },
                                label = { Text(f.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Summary bar for filtered set
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SummaryStat("تعداد", "${PersianFormat.toPersianDigits(filtered.size)} مورد", MaterialTheme.colorScheme.onSurface)
                            SummaryStat("درآمد", PersianFormat.formatNumber(totals.income), financeColors.income)
                            SummaryStat("هزینه", PersianFormat.formatNumber(totals.expense), financeColors.danger)
                            if (totals.savings > 0L) {
                                SummaryStat("پس‌انداز", PersianFormat.formatNumber(totals.savings), financeColors.savings)
                            }
                        }
                    }
                }
            }

            if (groupedByDay.isEmpty()) {
                item(key = "ledger_empty") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, financeColors.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "تراکنشی با این فیلتر پیدا نشد",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (allTransactions.isEmpty()) {
                                    "دفتر حساب شما کاملاً تمیز و بدون داده آزمایشی است. اولین خرید یا درآمد خود را ثبت کنید."
                                } else {
                                    "فیلتر یا ماه انتخاب‌شده را تغییر دهید."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                for (group in groupedByDay) {
                    item(key = "hdr_${group.dateKey}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.headerLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (group.dayIncome > 0L) {
                                    Text(
                                        text = "\u200E+${PersianFormat.formatNumber(group.dayIncome)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = financeColors.income,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (group.dayExpense > 0L) {
                                    Text(
                                        text = "\u200E−${PersianFormat.formatNumber(group.dayExpense)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = financeColors.danger,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    items(group.transactions, key = { it.id }) { tx ->
                        TransactionRowCard(
                            transaction = tx,
                            unit = unit,
                            onClick = { onEditTransaction(tx) },
                            onDeleteClick = { pendingDelete = tx }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف تراکنش") },
            text = {
                Text("«${tx.title}» (${PersianFormat.formatMoney(tx.amount, unit)}) برای همیشه حذف شود؟")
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
private fun SummaryStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
