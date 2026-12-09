package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommitmentKind
import com.example.data.CommitmentProgress
import com.example.data.CurrencyUnit
import com.example.data.DailyDashboardSummary
import com.example.data.FinanceCalculator
import com.example.data.MonthlyCommitment
import com.example.data.UserBudgetSettings
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianFormat

@Composable
fun BudgetPlanScreen(
    dashboard: DailyDashboardSummary,
    settings: UserBudgetSettings,
    onAddCommitment: () -> Unit,
    onEditCommitment: (MonthlyCommitment) -> Unit,
    onToggleCommitment: (String, Boolean) -> Unit,
    onDeleteCommitment: (String) -> Unit,
    onRecordCommitmentPayment: (MonthlyCommitment, Long) -> Unit,
    onRecordSavingsDeposit: () -> Unit,
    onUpdateSavingsGoal: (Long) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val unit = settings.resolvedCurrency()
    val reserve = dashboard.reserve

    var showSavingsDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<MonthlyCommitment?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "plan_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "تعهدات ماهانه و پس‌انداز",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "سهم هر شب هر تعهد بر اساس روزهای مانده تا سررسید آن (و پس‌انداز بر اساس ${PersianFormat.toPersianDigits(reserve.daysInMonth)} روز ${dashboard.jalaliDate.toPersianMonthYear()}) خودکار از درآمد امشب کنار گذاشته می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Itemized Required Daily Income Hero & Ledger Table
            item(key = "daily_reserve_total") {
                val activeItems = remember(dashboard.commitmentProgressList) {
                    dashboard.commitmentProgressList.filter { it.commitment.active && it.commitment.monthlyAmount > 0L }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("required_daily_income_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    tonalElevation = 2.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top gradient summary header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(financeColors.heroStart, financeColors.heroEnd)
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "درآمد ملزم روزانه (سهم هر شب)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFFFFE5A8),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${PersianFormat.toPersianDigits(activeItems.size + if (reserve.savingsGoalMonthly > 0L) 1 else 0)} عنوان فعال",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = PersianFormat.formatNumber(reserve.totalReservedDaily),
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${unit.persianLabel} / روزانه",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }

                                Text(
                                    text = "حداقل درآمد خالص هر شب برای پوشش تعهدات و پس‌انداز (بدون احتساب خرج روزانه خانه و زندگی)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }
                        }

                        // Itemized breakdown list
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (activeItems.isEmpty() && reserve.savingsGoalMonthly <= 0L) {
                                Text(
                                    text = "با افزودن هر تعهد (مبلغ و تعداد روز مهلت) یا هدف پس‌انداز، سهم دقیق هر شب و جمع درآمد ملزم روزانه اینجا نمایش داده می‌شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "عنوان • مبلغ و مهلت مانده",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "سهم هر شب",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                for (item in activeItems) {
                                    val dotColor = when (item.commitment.resolvedKind()) {
                                        CommitmentKind.HOME_RENT -> financeColors.home
                                        CommitmentKind.SHOP_RENT -> financeColors.shop
                                        CommitmentKind.INSTALLMENT -> financeColors.life
                                        CommitmentKind.UTILITY -> financeColors.savings
                                        CommitmentKind.OTHER -> MaterialTheme.colorScheme.primary
                                    }
                                    val subLabel = when {
                                        item.isSettledThisCycle ->
                                            "${PersianFormat.formatMoney(item.commitment.monthlyAmount, unit)} • تسویه تا ${item.nextDueDate.toPersianDayMonth()}"
                                        item.isDueToday ->
                                            "مانده ${PersianFormat.formatNumber(item.targetAmountForCycle)} • امروز سررسید (۱ روز)"
                                        item.targetAmountForCycle < item.commitment.monthlyAmount ->
                                            "مانده ${PersianFormat.formatNumber(item.targetAmountForCycle)} ÷ ${PersianFormat.toPersianDigits(item.daysUntilDue)} روز (تا ${item.nextDueDate.toPersianDayMonth()})"
                                        else ->
                                            "${PersianFormat.formatNumber(item.commitment.monthlyAmount)} ÷ ${PersianFormat.toPersianDigits(item.daysUntilDue)} روز (تا ${item.nextDueDate.toPersianDayMonth()})"
                                    }
                                    RequiredIncomeRow(
                                        title = item.commitment.title,
                                        subtitle = subLabel,
                                        valueText = if (item.isSettledThisCycle) "تسویه شد" else PersianFormat.formatMoney(item.dailyShare, unit),
                                        dotColor = dotColor,
                                        valueColor = when {
                                            item.isSettledThisCycle -> financeColors.income
                                            item.isDueToday -> financeColors.warning
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }

                                if (reserve.savingsGoalMonthly > 0L) {
                                    val savingsSub = if (reserve.isSavingsGoalSettled) {
                                        "${PersianFormat.formatMoney(reserve.savingsGoalMonthly, unit)} • هدف ماه کامل شد"
                                    } else {
                                        "${PersianFormat.formatNumber(reserve.savingsGoalMonthly)} ÷ ${PersianFormat.toPersianDigits(reserve.daysInMonth)} روز (${PersianFormat.toPersianDigits(reserve.daysRemainingInMonth)} روز مانده)"
                                    }
                                    RequiredIncomeRow(
                                        title = "پس‌انداز ${dashboard.jalaliDate.toPersianMonthYear()}",
                                        subtitle = savingsSub,
                                        valueText = if (reserve.isSavingsGoalSettled) "تکمیل شد" else PersianFormat.formatMoney(reserve.savingsGoalDaily, unit),
                                        dotColor = financeColors.savings,
                                        valueColor = if (reserve.isSavingsGoalSettled) financeColors.income else financeColors.savings
                                    )
                                }

                                HorizontalDivider(color = financeColors.hairline)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "جمع کل ماهانه: ${PersianFormat.formatMoney(reserve.totalReservedMonthly, unit)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "روزانه ${PersianFormat.formatMoney(reserve.totalReservedDaily, unit)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Savings Goal Card (Burnished Gold)
            item(key = "savings_vault") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF7D4F07), Color(0xFFB87914))
                            )
                        )
                        .padding(18.dp)
                        .testTag("savings_goal_card")
                ) {
                    val goal = settings.monthlySavingsGoal
                    val deposited = dashboard.mtdSavingsDeposited
                    val pct = if (goal > 0L) ((deposited * 100L) / goal).toInt().coerceIn(0, 100) else 0
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Savings, contentDescription = null, tint = Color(0xFFFFEAB8))
                                Text(
                                    text = "هدف پس‌انداز ماهانه",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { showSavingsDialog = true },
                                modifier = Modifier.testTag("edit_savings_goal_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تنظیم مبلغ", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        Text(
                            text = if (goal > 0L) PersianFormat.formatMoney(goal, unit) else "هنوز تعیین نشده",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )

                        if (goal > 0L) {
                            Text(
                                text = "سهم کنارگذاری روزانه: ${PersianFormat.formatMoney(reserve.savingsGoalDaily, unit)} • واریزشده این ماه: ${PersianFormat.formatMoney(deposited, unit)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFFFFF0C7),
                                trackColor = Color.White.copy(alpha = 0.25f),
                                strokeCap = StrokeCap.Round
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onRecordSavingsDeposit,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("plan_deposit_savings_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF5C3A03)
                                )
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ثبت واریز پس‌انداز", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Commitments list header
            item(key = "commitments_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "اجاره، اقساط و هزینه‌های ثابت (${PersianFormat.toPersianDigits(dashboard.commitmentProgressList.size)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FilledTonalButton(
                        onClick = onAddCommitment,
                        modifier = Modifier.testTag("add_commitment_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("افزودن")
                    }
                }
            }

            if (dashboard.commitmentProgressList.isEmpty()) {
                item(key = "empty_commitments") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, financeColors.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "هنوز تعهد ماهانه‌ای تعریف نکرده‌اید",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "اجاره خانه، اجاره مغازه، اقساط وام و قبوض ثابت ماهانه را اضافه کنید تا هر شب سهم دقیق آن‌ها از درآمدتان کنار گذاشته شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onAddCommitment,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ثبت اولین تعهد ماهانه")
                            }
                        }
                    }
                }
            } else {
                items(dashboard.commitmentProgressList, key = { it.commitment.id }) { item ->
                    CommitmentCard(
                        progress = item,
                        unit = unit,
                        onEdit = { onEditCommitment(item.commitment) },
                        onToggle = { enabled -> onToggleCommitment(item.commitment.id, enabled) },
                        onDelete = { pendingDelete = item.commitment },
                        onPayNow = {
                            val suggested = item.remainingToPay.takeIf { it > 0L } ?: item.commitment.monthlyAmount
                            onRecordCommitmentPayment(item.commitment, suggested)
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    if (showSavingsDialog) {
        SavingsGoalDialog(
            currentGoal = settings.monthlySavingsGoal,
            depositedThisMonth = dashboard.mtdSavingsDeposited,
            daysInMonth = reserve.daysInMonth,
            daysRemainingInMonth = reserve.daysRemainingInMonth,
            unit = unit,
            onDismiss = { showSavingsDialog = false },
            onSave = { newGoal ->
                onUpdateSavingsGoal(newGoal)
                showSavingsDialog = false
            }
        )
    }

    pendingDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف تعهد ماهانه") },
            text = { Text("«${c.title}» حذف شود؟ تراکنش‌های پرداخت‌شده قبلی در تاریخچه باقی می‌مانند.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCommitment(c.id)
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
private fun CommitmentCard(
    progress: CommitmentProgress,
    unit: CurrencyUnit,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onPayNow: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val c = progress.commitment
    val (icon, tint, container) = when (c.resolvedKind()) {
        CommitmentKind.HOME_RENT -> Triple(Icons.Filled.Home, financeColors.home, financeColors.homeContainer)
        CommitmentKind.SHOP_RENT -> Triple(Icons.Filled.Storefront, financeColors.shop, financeColors.shopContainer)
        CommitmentKind.INSTALLMENT -> Triple(Icons.Filled.AccountBalance, financeColors.life, financeColors.lifeContainer)
        CommitmentKind.UTILITY -> Triple(Icons.Filled.Bolt, financeColors.savings, financeColors.savingsContainer)
        CommitmentKind.OTHER -> Triple(Icons.Filled.Receipt, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
    }
    val fullyPaid = progress.remainingToPay == 0L && progress.paidThisMonth > 0L

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("commitment_card_${c.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (c.active) financeColors.hairline else financeColors.hairline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = c.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${c.resolvedKind().persianLabel} • سررسید ${PersianFormat.toPersianDigits(c.dueDay)} هر ماه",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = c.active, onCheckedChange = onToggle)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("مبلغ ماهانه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = PersianFormat.formatMoney(c.monthlyAmount, unit),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val dailyCaption = when {
                        !c.active -> "سهم روزانه"
                        progress.isSettledThisCycle -> "تا سررسید ${progress.nextDueDate.toPersianDayMonth()}"
                        progress.isDueToday -> "امروز سررسید (۱ روز)"
                        else -> "سهم هر شب (${PersianFormat.toPersianDigits(progress.daysUntilDue)} روز تا ${progress.nextDueDate.toPersianDayMonth()})"
                    }
                    Text(
                        text = dailyCaption,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (c.active && progress.isDueToday && !progress.isSettledThisCycle) {
                            financeColors.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = when {
                            !c.active -> "غیرفعال"
                            progress.isSettledThisCycle -> "تسویه شد"
                            else -> PersianFormat.formatMoney(progress.dailyShare, unit)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !c.active -> MaterialTheme.colorScheme.onSurfaceVariant
                            progress.isSettledThisCycle -> financeColors.income
                            progress.isDueToday -> financeColors.warning
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            if (c.active && progress.autoReservedPriorDays > 0L && !progress.isSettledThisCycle) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "کنارگذاشته‌شده در ${PersianFormat.toPersianDigits(progress.priorIncomeDaysCount)} شب قبل: ${PersianFormat.formatMoney(progress.autoReservedPriorDays, unit)} • مانده این دوره: ${PersianFormat.formatMoney(progress.targetAmountForCycle, unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Paid-this-month progress
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "پرداخت‌شده این ماه: ${PersianFormat.formatMoney(progress.paidThisMonth, unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fullyPaid) financeColors.income else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PersianFormat.formatPercent(progress.paidPercent),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (fullyPaid) financeColors.income else tint
                    )
                }
                LinearProgressIndicator(
                    progress = { progress.paidPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (fullyPaid) financeColors.income else tint,
                    trackColor = container,
                    strokeCap = StrokeCap.Round
                )
            }

            if (!c.note.isNullOrBlank()) {
                Text(
                    text = c.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPayNow,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (fullyPaid) Icons.Filled.CheckCircle else Icons.Filled.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (fullyPaid) financeColors.income else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (fullyPaid) "تسویه شد (پرداخت مجدد)" else "ثبت پرداخت این ماه",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش تعهد", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف تعهد", modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RequiredIncomeRow(
    title: String,
    subtitle: String,
    valueText: String,
    dotColor: Color,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun SavingsGoalDialog(
    currentGoal: Long,
    depositedThisMonth: Long,
    daysInMonth: Int,
    daysRemainingInMonth: Int,
    unit: CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var digits by remember(currentGoal) { mutableStateOf(if (currentGoal > 0L) currentGoal.toString() else "") }
    val amountTransformation = remember { PersianAmountVisualTransformation() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val parsed = remember(digits) { PersianFormat.parseAmountInput(digits) ?: 0L }
    val daily = remember(parsed, daysInMonth) { FinanceCalculator.ceilDiv(parsed, daysInMonth) }
    val remaining = remember(parsed, depositedThisMonth) { (parsed - depositedThisMonth).coerceAtLeast(0L) }
    val catchUpDaily = remember(remaining, daysRemainingInMonth) {
        FinanceCalculator.ceilDiv(remaining, daysRemainingInMonth)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعیین هدف پس‌انداز ماهانه") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "مشخص کنید در ماه چقدر نیاز به پس‌انداز دارید تا برنامه هر شب سهم روزانه آن را کنار بگذارد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = digits,
                    onValueChange = { digits = PersianFormat.sanitizeAmountDigits(it) },
                    visualTransformation = amountTransformation,
                    label = { Text("مبلغ ماهانه (${unit.persianLabel})") },
                    suffix = { Text(unit.persianLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("savings_goal_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "سهم عادی هر شب (${PersianFormat.toPersianDigits(daysInMonth)} روز ماه): ${PersianFormat.formatMoney(daily, unit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (parsed > 0L && remaining == 0L) {
                            Text(
                                text = "با توجه به واریزی این ماه (${PersianFormat.formatMoney(depositedThisMonth, unit)})، هدف تکمیل شده است.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else if (parsed > 0L && daysRemainingInMonth < daysInMonth) {
                            Text(
                                text = "برای تکمیل مانده (${PersianFormat.formatNumber(remaining)}) در ${PersianFormat.toPersianDigits(daysRemainingInMonth)} روز باقیمانده ماه: ${PersianFormat.formatMoney(catchUpDaily, unit)} در روز",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onSave(parsed)
                },
                modifier = Modifier.testTag("savings_goal_confirm")
            ) {
                Text("ذخیره هدف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
