package com.example.data

import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import kotlin.math.max

enum class BudgetAlertLevel {
    NO_PLAN,        // User hasn't added commitments or savings goal yet
    WAITING_INCOME, // Day expenses recorded, tonight's income not yet entered
    SAFE,           // Healthy positive remaining budget
    CAUTION,        // Crossed warning threshold (e.g. >= 80% used)
    OVERSPENT       // Negative remaining budget (spent more than safe-to-spend)
}

data class DailyReserveBreakdown(
    val daysInMonth: Int,
    val homeRentMonthly: Long,
    val shopRentMonthly: Long,
    val installmentsMonthly: Long,
    val utilityMonthly: Long,
    val otherMonthly: Long,
    val totalFixedMonthly: Long,
    val savingsGoalMonthly: Long,
    val totalReservedMonthly: Long,
    val homeRentDaily: Long,
    val shopRentDaily: Long,
    val installmentsDaily: Long,
    val utilityDaily: Long,
    val otherDaily: Long,
    val totalFixedDaily: Long,
    val savingsGoalDaily: Long,
    val totalReservedDaily: Long,
    val savingsRemainingMonthly: Long = savingsGoalMonthly,
    val daysRemainingInMonth: Int = daysInMonth,
    val savingsCatchUpDaily: Long = savingsGoalDaily,
    val isSavingsGoalSettled: Boolean = false
)

data class CommitmentDueSchedule(
    val nextDueDate: JalaliDate,
    val daysUntilDue: Int,
    val isDueToday: Boolean,
    val isNextMonth: Boolean,
    val isSettledThisCycle: Boolean,
    val targetAmountForCycle: Long,
    val dailyShare: Long,
    val autoReservedPriorDays: Long = 0L,
    val priorIncomeDaysCount: Int = 0,
    val alreadyCovered: Long = 0L
)

data class CommitmentProgress(
    val commitment: MonthlyCommitment,
    val dailyShare: Long,
    val daysUntilDue: Int,
    val nextDueDate: JalaliDate,
    val isDueToday: Boolean,
    val isNextMonthDue: Boolean,
    val isSettledThisCycle: Boolean,
    val reservedSoFar: Long,
    val paidThisMonth: Long,
    val remainingToPay: Long,
    val paidPercent: Int,
    val autoReservedPriorDays: Long = 0L,
    val priorIncomeDaysCount: Int = 0,
    val targetAmountForCycle: Long = remainingToPay
)

data class DayTrendPoint(
    val dateKey: String,
    val shortJalaliLabel: String,
    val income: Long,
    val expense: Long
)

data class CategoryTotal(
    val category: String,
    val bucket: FinanceBucket,
    val total: Long,
    val count: Int
)

data class DailyDashboardSummary(
    val selectedDateKey: String,
    val jalaliDate: JalaliDate,
    val weekdayName: String,
    val reserve: DailyReserveBreakdown,
    // Today / selected day totals
    val dayIncome: Long,
    val dayIncomeCount: Int,
    val dayShopExpense: Long,
    val dayHomeExpense: Long,
    val dayLifeExpense: Long,
    val dayLivingExpense: Long,       // HOME + LIFE (+ SHOP if deductShopFromIncome is false)
    val dayFixedPaid: Long,           // Paid toward monthly commitments (tracked in envelope)
    val daySavingsDeposited: Long,    // Manually moved to savings vault
    val dayTransactionCount: Int,
    val netDayIncome: Long,           // dayIncome - dayShopExpense (when deductShopFromIncome == true)
    val daySpendablePool: Long,       // netDayIncome - reserve.totalReservedDaily
    val tonightRemaining: Long,       // daySpendablePool - dayLivingExpense
    val dayBudgetUsedPercent: Int,
    val alertLevel: BudgetAlertLevel,
    val alertTitle: String,
    val alertSubtitle: String,
    // Month-to-date (Jalali month of selectedDateKey) totals
    val daysElapsedInMonth: Int,
    val mtdTransactionCount: Int,
    val mtdIncome: Long,
    val mtdShopExpense: Long,
    val mtdHomeExpense: Long,
    val mtdLifeExpense: Long,
    val mtdLivingExpense: Long,
    val mtdFixedPaid: Long,
    val mtdSavingsDeposited: Long,
    val mtdFixedReservedTarget: Long,
    val mtdSavingsReservedTarget: Long,
    val mtdTotalReservedTarget: Long,
    val mtdSafeBalance: Long,         // Cumulative safe-to-spend across the month so far
    val mtdIncomeDaysLogged: Int,
    val mtdEstimatedSavingsSurplus: Long,
    val commitmentProgressList: List<CommitmentProgress>,
    val categoryTotals: List<CategoryTotal>,
    val last7DaysTrend: List<DayTrendPoint>
)

data class ExpenseImpactPreview(
    val level: BudgetAlertLevel,
    val projectedTonightRemaining: Long,
    val projectedMtdRemaining: Long,
    val message: String
)

/**
 * Pure, exact 64-bit integer calculation engine for shop + home + life + savings.
 * Uses ceiling division for daily reserves so obligations & savings goals are never under-funded.
 */
object FinanceCalculator {

    /** Ceiling division for non-negative Longs without floating-point inaccuracy. */
    fun ceilDiv(amount: Long, days: Int): Long {
        if (amount <= 0L || days <= 0) return 0L
        val d = days.toLong()
        return (amount + d - 1L) / d
    }

    /** Overflow-safe ceiling calculation of `amount * numerator / denominator`. */
    private fun ceilMulDiv(amount: Long, numerator: Int, denominator: Int): Long {
        if (amount <= 0L || numerator <= 0 || denominator <= 0) return 0L
        val num = numerator.toLong()
        val den = denominator.toLong()
        val whole = (amount / den) * num
        val rem = (amount % den) * num
        return whole + ((rem + den - 1L) / den)
    }

    /**
     * Converts an inclusive deadline day count (e.g. `24` days including tonight) from
     * [referenceDate] into its exact target [JalaliDate]. Clamped to `1..daysInMonth`
     * so every day maps 1-to-1 to a valid monthly `dueDay` (1..31).
     */
    fun targetDateForDeadlineDays(referenceDate: JalaliDate, deadlineDays: Int): JalaliDate {
        val maxDays = referenceDate.daysInThisMonth()
        val safeDays = deadlineDays.coerceIn(1, maxDays)
        return JalaliCalendar.addDaysToJalali(referenceDate, safeDays - 1)
    }

    /**
     * Converts an inclusive deadline day count (1..daysInMonth) from [referenceDate]
     * to the exact recurring monthly `dueDay` (1..31) that round-trips back to [deadlineDays].
     */
    fun dueDayForDeadlineDays(referenceDate: JalaliDate, deadlineDays: Int): Int =
        targetDateForDeadlineDays(referenceDate, deadlineDays).day.coerceIn(1, 31)

    /**
     * Simulates exact 1-Toman prior-night auto-reserves for days strictly before [referenceDate]
     * within the active cycle on which the user logged daily income.
     *
     * Why: When a user owes 18,000,000 Toman due in 24 days (750,000/night) and logs income on
     * night 1, tomorrow (23 days left) has 17,250,000 remaining -> STILL 750,000/night instead of
     * spiking to 782,609 -> ... -> 18,000,000 on the final night! If a day is skipped (no income
     * logged), the missed share is automatically spread across the remaining days.
     */
    fun simulatePriorAutoReserve(
        cycleStartDate: JalaliDate,
        anchorDate: JalaliDate,
        referenceDate: JalaliDate,
        nextDueDate: JalaliDate,
        monthlyAmount: Long,
        incomeEpochDays: Set<Long>
    ): Pair<Long, Int> {
        if (monthlyAmount <= 0L || incomeEpochDays.isEmpty()) return 0L to 0
        val startEpoch = max(
            JalaliCalendar.toEpochDay(cycleStartDate),
            JalaliCalendar.toEpochDay(anchorDate)
        )
        val refEpoch = JalaliCalendar.toEpochDay(referenceDate)
        val dueEpoch = JalaliCalendar.toEpochDay(nextDueDate)
        if (startEpoch >= refEpoch || dueEpoch < refEpoch) return 0L to 0

        var reserved = 0L
        var priorDays = 0
        var dayEpoch = startEpoch
        while (dayEpoch < refEpoch && reserved < monthlyAmount) {
            if (dayEpoch in incomeEpochDays) {
                val daysLeftOnThatDay = (dueEpoch - dayEpoch + 1L).coerceAtLeast(1L).toInt()
                val remaining = (monthlyAmount - reserved).coerceAtLeast(0L)
                val share = ceilDiv(remaining, daysLeftOnThatDay).coerceAtMost(remaining)
                reserved += share
                priorDays++
            }
            dayEpoch++
        }
        return reserved.coerceAtMost(monthlyAmount) to priorDays
    }

    /**
     * Computes exact remaining days from [referenceDate] (inclusive of tonight's closeout)
     * until the next occurrence of [dueDay] (clamped to valid Jalali month lengths, 29/30/31),
     * and derives the exact nightly share using remaining unpaid & unreserved balance for the
     * active cycle (taking `max(paidForCycle, autoReservedPriorDays)` to prevent double-counting).
     */
    fun computeCommitmentSchedule(
        referenceDate: JalaliDate,
        dueDay: Int,
        monthlyAmount: Long,
        paidThisMonth: Long = 0L,
        active: Boolean = true,
        autoReservedPriorDays: Long = 0L,
        priorIncomeDaysCount: Int = 0
    ): CommitmentDueSchedule {
        val safeAmount = monthlyAmount.coerceAtLeast(0L)
        val safePaid = paidThisMonth.coerceAtLeast(0L)
        val safePriorReserved = autoReservedPriorDays.coerceIn(0L, safeAmount)
        val daysInMonth = referenceDate.daysInThisMonth()
        val clampedDue = dueDay.coerceIn(1, 31)
        val effectiveDueThisMonth = clampedDue.coerceIn(1, daysInMonth)

        return if (effectiveDueThisMonth >= referenceDate.day) {
            val nextDue = JalaliDate(referenceDate.year, referenceDate.month, effectiveDueThisMonth)
            val daysLeft = (effectiveDueThisMonth - referenceDate.day + 1).coerceAtLeast(1)
            val dueToday = effectiveDueThisMonth == referenceDate.day
            val covered = max(safePaid, safePriorReserved).coerceAtMost(safeAmount)
            val remaining = (safeAmount - covered).coerceAtLeast(0L)
            val settled = safeAmount > 0L && remaining == 0L
            val daily = if (active && !settled) ceilDiv(remaining, daysLeft) else 0L
            CommitmentDueSchedule(
                nextDueDate = nextDue,
                daysUntilDue = daysLeft,
                isDueToday = dueToday,
                isNextMonth = false,
                isSettledThisCycle = settled,
                targetAmountForCycle = if (settled) 0L else remaining,
                dailyShare = daily,
                autoReservedPriorDays = safePriorReserved,
                priorIncomeDaysCount = priorIncomeDaysCount.coerceAtLeast(0),
                alreadyCovered = covered
            )
        } else {
            val (nextY, nextM) = JalaliCalendar.nextJalaliMonth(referenceDate.year, referenceDate.month)
            val daysInNextMonth = JalaliCalendar.daysInJalaliMonth(nextY, nextM)
            val effectiveDueNextMonth = clampedDue.coerceIn(1, daysInNextMonth)
            val nextDue = JalaliDate(nextY, nextM, effectiveDueNextMonth)
            val daysLeft = ((daysInMonth - referenceDate.day) + effectiveDueNextMonth + 1).coerceAtLeast(1)
            // Current month's due date has already passed; `paidThisMonth` settled that past cycle,
            // so only prior-night auto-reserves accumulated for NEXT month's cycle reduce next due.
            val covered = safePriorReserved.coerceAtMost(safeAmount)
            val remaining = (safeAmount - covered).coerceAtLeast(0L)
            val settled = safeAmount > 0L && remaining == 0L
            val daily = if (active && !settled) ceilDiv(remaining, daysLeft) else 0L
            CommitmentDueSchedule(
                nextDueDate = nextDue,
                daysUntilDue = daysLeft,
                isDueToday = false,
                isNextMonth = true,
                isSettledThisCycle = settled,
                targetAmountForCycle = if (settled) 0L else remaining,
                dailyShare = daily,
                autoReservedPriorDays = safePriorReserved,
                priorIncomeDaysCount = priorIncomeDaysCount.coerceAtLeast(0),
                alreadyCovered = covered
            )
        }
    }

    private fun cycleStartFor(referenceDate: JalaliDate, dueDay: Int): Pair<JalaliDate, JalaliDate> {
        val daysInMonth = referenceDate.daysInThisMonth()
        val clampedDue = dueDay.coerceIn(1, 31)
        val effectiveDueThisMonth = clampedDue.coerceIn(1, daysInMonth)
        return if (effectiveDueThisMonth >= referenceDate.day) {
            val nextDue = JalaliDate(referenceDate.year, referenceDate.month, effectiveDueThisMonth)
            val (prevY, prevM) = JalaliCalendar.previousJalaliMonth(referenceDate.year, referenceDate.month)
            val daysInPrev = JalaliCalendar.daysInJalaliMonth(prevY, prevM)
            val prevDue = JalaliDate(prevY, prevM, clampedDue.coerceIn(1, daysInPrev))
            JalaliCalendar.addDaysToJalali(prevDue, 1) to nextDue
        } else {
            val (nextY, nextM) = JalaliCalendar.nextJalaliMonth(referenceDate.year, referenceDate.month)
            val daysInNext = JalaliCalendar.daysInJalaliMonth(nextY, nextM)
            val nextDue = JalaliDate(nextY, nextM, clampedDue.coerceIn(1, daysInNext))
            val passedDue = JalaliDate(referenceDate.year, referenceDate.month, effectiveDueThisMonth)
            JalaliCalendar.addDaysToJalali(passedDue, 1) to nextDue
        }
    }

    private fun computeScheduleForCommitment(
        commitment: MonthlyCommitment,
        referenceDate: JalaliDate,
        paidThisMonth: Long,
        incomeEpochDays: Set<Long>
    ): CommitmentDueSchedule {
        val (autoReserved, priorDays) = if (commitment.active && commitment.monthlyAmount > 0L && incomeEpochDays.isNotEmpty()) {
            val createdJalali = commitment.createdAt?.let {
                JalaliCalendar.epochMillisToJalali(it.toDate().time)
            } ?: referenceDate
            val (cycleStart, nextDue) = cycleStartFor(referenceDate, commitment.dueDay)
            simulatePriorAutoReserve(
                cycleStartDate = cycleStart,
                anchorDate = createdJalali,
                referenceDate = referenceDate,
                nextDueDate = nextDue,
                monthlyAmount = commitment.monthlyAmount,
                incomeEpochDays = incomeEpochDays
            )
        } else {
            0L to 0
        }
        return computeCommitmentSchedule(
            referenceDate = referenceDate,
            dueDay = commitment.dueDay,
            monthlyAmount = commitment.monthlyAmount,
            paidThisMonth = paidThisMonth,
            active = commitment.active,
            autoReservedPriorDays = autoReserved,
            priorIncomeDaysCount = priorDays
        )
    }

    fun calculateReserve(
        commitments: List<MonthlyCommitment>,
        monthlySavingsGoal: Long,
        referenceDate: JalaliDate,
        paidByCommitmentId: Map<String, Long> = emptyMap(),
        incomeEpochDays: Set<Long> = emptySet(),
        mtdSavingsDeposited: Long = 0L
    ): DailyReserveBreakdown {
        val daysInMonth = referenceDate.daysInThisMonth()
        val daysRemainingInMonth = (daysInMonth - referenceDate.day + 1).coerceAtLeast(1)
        val active = commitments.filter { it.active && it.monthlyAmount > 0L }
        var homeRent = 0L
        var shopRent = 0L
        var installments = 0L
        var utility = 0L
        var other = 0L

        var homeRentDaily = 0L
        var shopRentDaily = 0L
        var installmentsDaily = 0L
        var utilityDaily = 0L
        var otherDaily = 0L

        for (c in active) {
            val paid = paidByCommitmentId[c.id] ?: 0L
            val schedule = computeScheduleForCommitment(
                commitment = c,
                referenceDate = referenceDate,
                paidThisMonth = paid,
                incomeEpochDays = incomeEpochDays
            )
            when (c.resolvedKind()) {
                CommitmentKind.HOME_RENT -> {
                    homeRent += c.monthlyAmount
                    homeRentDaily += schedule.dailyShare
                }
                CommitmentKind.SHOP_RENT -> {
                    shopRent += c.monthlyAmount
                    shopRentDaily += schedule.dailyShare
                }
                CommitmentKind.INSTALLMENT -> {
                    installments += c.monthlyAmount
                    installmentsDaily += schedule.dailyShare
                }
                CommitmentKind.UTILITY -> {
                    utility += c.monthlyAmount
                    utilityDaily += schedule.dailyShare
                }
                CommitmentKind.OTHER -> {
                    other += c.monthlyAmount
                    otherDaily += schedule.dailyShare
                }
            }
        }

        val totalFixed = homeRent + shopRent + installments + utility + other
        val safeSavingsGoal = monthlySavingsGoal.coerceAtLeast(0L)
        val safeDeposited = mtdSavingsDeposited.coerceAtLeast(0L)
        val savingsRemaining = (safeSavingsGoal - safeDeposited).coerceAtLeast(0L)
        val isSavingsSettled = safeSavingsGoal > 0L && savingsRemaining == 0L
        val totalReserved = totalFixed + safeSavingsGoal

        val totalFixedDaily = homeRentDaily + shopRentDaily + installmentsDaily + utilityDaily + otherDaily
        val savingsDaily = if (isSavingsSettled) {
            0L
        } else {
            ceilDiv(safeSavingsGoal, daysInMonth).coerceAtMost(savingsRemaining)
        }
        val savingsCatchUpDaily = if (isSavingsSettled) {
            0L
        } else {
            ceilDiv(savingsRemaining, daysRemainingInMonth)
        }
        val totalReservedDaily = totalFixedDaily + savingsDaily

        return DailyReserveBreakdown(
            daysInMonth = daysInMonth,
            homeRentMonthly = homeRent,
            shopRentMonthly = shopRent,
            installmentsMonthly = installments,
            utilityMonthly = utility,
            otherMonthly = other,
            totalFixedMonthly = totalFixed,
            savingsGoalMonthly = safeSavingsGoal,
            totalReservedMonthly = totalReserved,
            homeRentDaily = homeRentDaily,
            shopRentDaily = shopRentDaily,
            installmentsDaily = installmentsDaily,
            utilityDaily = utilityDaily,
            otherDaily = otherDaily,
            totalFixedDaily = totalFixedDaily,
            savingsGoalDaily = savingsDaily,
            totalReservedDaily = totalReservedDaily,
            savingsRemainingMonthly = savingsRemaining,
            daysRemainingInMonth = daysRemainingInMonth,
            savingsCatchUpDaily = savingsCatchUpDaily,
            isSavingsGoalSettled = isSavingsSettled
        )
    }

    fun computeDashboard(
        selectedDateKey: String,
        settings: UserBudgetSettings,
        commitments: List<MonthlyCommitment>,
        allTransactions: List<FinanceTransaction>
    ): DailyDashboardSummary {
        val jalali = JalaliCalendar.dateKeyToJalali(selectedDateKey)
        val monthKey = jalali.toAsciiMonthKey()
        val daysInMonth = jalali.daysInThisMonth()
        val daysElapsed = jalali.day.coerceIn(1, daysInMonth)

        var dayIncome = 0L
        var dayIncomeCount = 0
        var dayShopExpense = 0L
        var dayHomeExpense = 0L
        var dayLifeExpense = 0L
        var dayFixedPaid = 0L
        var daySavingsDeposited = 0L
        var dayTxCount = 0

        var mtdIncome = 0L
        var mtdShopExpense = 0L
        var mtdHomeExpense = 0L
        var mtdLifeExpense = 0L
        var mtdFixedPaid = 0L
        var mtdSavingsDeposited = 0L
        var mtdTxCount = 0
        val incomeDays = HashSet<String>()
        val allIncomeEpochDays = HashSet<Long>()
        val paidByCommitmentId = HashMap<String, Long>()
        val categoryMap = HashMap<Pair<String, FinanceBucket>, Pair<Long, Int>>()

        val dayBucketsForTrend = HashMap<String, Pair<Long, Long>>() // dateKey -> (income, expense)
        val trendKeys = (6 downTo 0).map { JalaliCalendar.addDaysToDateKey(selectedDateKey, -it) }
        val trendKeySet = trendKeys.toHashSet()

        for (tx in allTransactions) {
            val amount = tx.amount.coerceAtLeast(0L)
            val txType = tx.resolvedType()
            val txBucket = tx.resolvedBucket()

            if (txType == TransactionType.INCOME && amount > 0L && tx.dateKey.isNotBlank()) {
                val txJalali = JalaliCalendar.dateKeyToJalali(tx.dateKey)
                allIncomeEpochDays.add(JalaliCalendar.toEpochDay(txJalali))
            }

            if (tx.dateKey in trendKeySet) {
                val prev = dayBucketsForTrend[tx.dateKey] ?: (0L to 0L)
                dayBucketsForTrend[tx.dateKey] = when (txType) {
                    TransactionType.INCOME -> (prev.first + amount) to prev.second
                    TransactionType.EXPENSE -> prev.first to (prev.second + amount)
                    TransactionType.SAVINGS_DEPOSIT -> prev
                }
            }

            if (tx.dateKey == selectedDateKey) {
                dayTxCount++
                when (txType) {
                    TransactionType.INCOME -> {
                        dayIncome += amount
                        dayIncomeCount++
                    }
                    TransactionType.SAVINGS_DEPOSIT -> {
                        daySavingsDeposited += amount
                    }
                    TransactionType.EXPENSE -> when (txBucket) {
                        FinanceBucket.SHOP -> dayShopExpense += amount
                        FinanceBucket.HOME -> dayHomeExpense += amount
                        FinanceBucket.LIFE -> dayLifeExpense += amount
                        FinanceBucket.FIXED_PAYMENT -> dayFixedPaid += amount
                        FinanceBucket.SAVINGS -> daySavingsDeposited += amount
                    }
                }
            }

            if (tx.jalaliMonthKey == monthKey) {
                mtdTxCount++
                when (txType) {
                    TransactionType.INCOME -> {
                        mtdIncome += amount
                        incomeDays.add(tx.dateKey)
                    }
                    TransactionType.SAVINGS_DEPOSIT -> {
                        mtdSavingsDeposited += amount
                    }
                    TransactionType.EXPENSE -> {
                        val key = tx.category.ifBlank { txBucket.shortLabel } to txBucket
                        val prev = categoryMap[key] ?: (0L to 0)
                        categoryMap[key] = (prev.first + amount) to (prev.second + 1)
                        when (txBucket) {
                            FinanceBucket.SHOP -> mtdShopExpense += amount
                            FinanceBucket.HOME -> mtdHomeExpense += amount
                            FinanceBucket.LIFE -> mtdLifeExpense += amount
                            FinanceBucket.FIXED_PAYMENT -> {
                                mtdFixedPaid += amount
                                val cid = tx.commitmentId
                                if (!cid.isNullOrBlank()) {
                                    paidByCommitmentId[cid] = (paidByCommitmentId[cid] ?: 0L) + amount
                                }
                            }
                            FinanceBucket.SAVINGS -> mtdSavingsDeposited += amount
                        }
                    }
                }
            }
        }

        val reserve = calculateReserve(
            commitments = commitments,
            monthlySavingsGoal = settings.monthlySavingsGoal,
            referenceDate = jalali,
            paidByCommitmentId = paidByCommitmentId,
            incomeEpochDays = allIncomeEpochDays,
            mtdSavingsDeposited = mtdSavingsDeposited
        )

        val commitmentProgress = commitments
            .sortedWith(compareByDescending<MonthlyCommitment> { it.active }.thenBy { it.dueDay })
            .map { c ->
                val paid = paidByCommitmentId[c.id] ?: 0L
                val schedule = computeScheduleForCommitment(
                    commitment = c,
                    referenceDate = jalali,
                    paidThisMonth = paid,
                    incomeEpochDays = allIncomeEpochDays
                )
                val effectiveDueThisMonth = c.dueDay.coerceIn(1, daysInMonth)
                val reserved = if (!c.active || c.monthlyAmount <= 0L) {
                    0L
                } else if (daysElapsed >= effectiveDueThisMonth) {
                    c.monthlyAmount
                } else {
                    max(
                        max(paid, schedule.autoReservedPriorDays),
                        ceilMulDiv(c.monthlyAmount, daysElapsed, effectiveDueThisMonth)
                    ).coerceAtMost(c.monthlyAmount)
                }
                val remaining = (c.monthlyAmount - paid).coerceAtLeast(0L)
                val pct = if (c.monthlyAmount > 0L) {
                    ((paid * 100L) / c.monthlyAmount).toInt().coerceIn(0, 100)
                } else 0
                CommitmentProgress(
                    commitment = c,
                    dailyShare = schedule.dailyShare,
                    daysUntilDue = schedule.daysUntilDue,
                    nextDueDate = schedule.nextDueDate,
                    isDueToday = schedule.isDueToday,
                    isNextMonthDue = schedule.isNextMonth,
                    isSettledThisCycle = schedule.isSettledThisCycle,
                    reservedSoFar = reserved,
                    paidThisMonth = paid,
                    remainingToPay = remaining,
                    paidPercent = pct,
                    autoReservedPriorDays = schedule.autoReservedPriorDays,
                    priorIncomeDaysCount = schedule.priorIncomeDaysCount,
                    targetAmountForCycle = schedule.targetAmountForCycle
                )
            }

        val netDayIncome = if (settings.deductShopFromIncome) {
            dayIncome - dayShopExpense
        } else {
            dayIncome
        }
        val dayLivingExpense = if (settings.deductShopFromIncome) {
            dayHomeExpense + dayLifeExpense
        } else {
            dayHomeExpense + dayLifeExpense + dayShopExpense
        }
        val daySpendablePool = netDayIncome - reserve.totalReservedDaily
        val tonightRemaining = daySpendablePool - dayLivingExpense

        // Month-to-date proportional reserve target driven by each commitment's dueDay (capped at monthly total)
        val mtdFixedReservedTarget = commitmentProgress
            .sumOf { it.reservedSoFar }
            .coerceAtMost(reserve.totalFixedMonthly)
        val baseSavingsDaily = ceilDiv(reserve.savingsGoalMonthly, daysInMonth)
        val mtdSavingsReservedTarget = (baseSavingsDaily * daysElapsed)
            .coerceAtMost(reserve.savingsGoalMonthly)
        val mtdTotalReservedTarget = mtdFixedReservedTarget + mtdSavingsReservedTarget

        val mtdNetIncome = if (settings.deductShopFromIncome) {
            mtdIncome - mtdShopExpense
        } else {
            mtdIncome
        }
        val mtdLivingExpense = if (settings.deductShopFromIncome) {
            mtdHomeExpense + mtdLifeExpense
        } else {
            mtdHomeExpense + mtdLifeExpense + mtdShopExpense
        }
        val mtdSafeBalance = mtdNetIncome - mtdTotalReservedTarget - mtdLivingExpense
        val mtdEstimatedSavingsSurplus = mtdNetIncome - mtdLivingExpense - max(mtdFixedPaid, mtdFixedReservedTarget)

        val usedPercent = when {
            dayIncomeCount == 0 -> 0
            daySpendablePool <= 0L -> if (dayLivingExpense > 0L || daySpendablePool < 0L) 100 else 0
            else -> ((dayLivingExpense * 100L) / daySpendablePool).toInt().coerceIn(0, 999)
        }

        val threshold = settings.warningThresholdPercent.coerceIn(50, 100)
        val (alertLevel, alertTitle, alertSubtitle) = when {
            reserve.totalReservedMonthly == 0L && dayTxCount == 0 && mtdTxCount == 0 -> Triple(
                BudgetAlertLevel.NO_PLAN,
                "برنامه ماهانه هنوز تنظیم نشده",
                "اجاره خانه، اجاره مغازه، اقساط و هدف پس‌انداز ماهانه را ثبت کنید تا بودجه امشب خودکار حساب شود."
            )
            dayIncomeCount == 0 -> {
                if (settings.carryOverEnabled && mtdSafeBalance < 0L && mtdIncome > 0L) {
                    Triple(
                        BudgetAlertLevel.OVERSPENT,
                        "هشدار کسری بودجه ماهانه",
                        "تا قبل از ثبت درآمد امشب، خرج‌های این ماه از سهم مجاز جلوتر رفته است."
                    )
                } else {
                    Triple(
                        BudgetAlertLevel.WAITING_INCOME,
                        "در انتظار ثبت درآمد آخر شب",
                        "خریدهای روز را ثبت کنید؛ آخر شب با ثبت فروش روزانه، باقی‌مانده دقیق امشب مشخص می‌شود."
                    )
                }
            }
            tonightRemaining < 0L -> Triple(
                BudgetAlertLevel.OVERSPENT,
                "هشدار: بیشتر از حد مجاز خرج کرده‌اید!",
                "خرج امروز از درآمد خالص پس از کسر سهم اجاره، قسط و پس‌انداز فراتر رفته است."
            )
            usedPercent >= threshold -> Triple(
                BudgetAlertLevel.CAUTION,
                "نزدیک به سقف بودجه امشب",
                "بیش از ${com.example.util.PersianFormat.formatPercent(threshold)} بودجه قابل خرج امشب مصرف شده است."
            )
            else -> Triple(
                BudgetAlertLevel.SAFE,
                "وضعیت مالی امروز متعادل است",
                "سهم اجاره، اقساط و پس‌انداز امروز کنار گذاشته شد."
            )
        }

        val sortedCategories = categoryMap.entries
            .map { (k, v) ->
                CategoryTotal(category = k.first, bucket = k.second, total = v.first, count = v.second)
            }
            .sortedByDescending { it.total }

        val trendPoints = trendKeys.map { key ->
            val j = JalaliCalendar.dateKeyToJalali(key)
            val pair = dayBucketsForTrend[key] ?: (0L to 0L)
            DayTrendPoint(
                dateKey = key,
                shortJalaliLabel = "${com.example.util.PersianFormat.toPersianDigits(j.day)} ${JalaliCalendar.monthName(j.month).take(3)}",
                income = pair.first,
                expense = pair.second
            )
        }

        return DailyDashboardSummary(
            selectedDateKey = selectedDateKey,
            jalaliDate = jalali,
            weekdayName = JalaliCalendar.weekdayNamePersian(selectedDateKey),
            reserve = reserve,
            dayIncome = dayIncome,
            dayIncomeCount = dayIncomeCount,
            dayShopExpense = dayShopExpense,
            dayHomeExpense = dayHomeExpense,
            dayLifeExpense = dayLifeExpense,
            dayLivingExpense = dayLivingExpense,
            dayFixedPaid = dayFixedPaid,
            daySavingsDeposited = daySavingsDeposited,
            dayTransactionCount = dayTxCount,
            netDayIncome = netDayIncome,
            daySpendablePool = daySpendablePool,
            tonightRemaining = tonightRemaining,
            dayBudgetUsedPercent = usedPercent,
            alertLevel = alertLevel,
            alertTitle = alertTitle,
            alertSubtitle = alertSubtitle,
            daysElapsedInMonth = daysElapsed,
            mtdTransactionCount = mtdTxCount,
            mtdIncome = mtdIncome,
            mtdShopExpense = mtdShopExpense,
            mtdHomeExpense = mtdHomeExpense,
            mtdLifeExpense = mtdLifeExpense,
            mtdLivingExpense = mtdLivingExpense,
            mtdFixedPaid = mtdFixedPaid,
            mtdSavingsDeposited = mtdSavingsDeposited,
            mtdFixedReservedTarget = mtdFixedReservedTarget,
            mtdSavingsReservedTarget = mtdSavingsReservedTarget,
            mtdTotalReservedTarget = mtdTotalReservedTarget,
            mtdSafeBalance = mtdSafeBalance,
            mtdIncomeDaysLogged = incomeDays.size,
            mtdEstimatedSavingsSurplus = mtdEstimatedSavingsSurplus,
            commitmentProgressList = commitmentProgress,
            categoryTotals = sortedCategories,
            last7DaysTrend = trendPoints
        )
    }

    /**
     * Live pre-save alert check shown inside the "ثبت خرید" bottom sheet while typing amount.
     */
    fun previewExpenseImpact(
        summary: DailyDashboardSummary,
        settings: UserBudgetSettings,
        candidateAmount: Long,
        candidateBucket: FinanceBucket,
        previousEditingAmount: Long = 0L
    ): ExpenseImpactPreview? {
        if (candidateAmount <= 0L) return null
        if (candidateBucket == FinanceBucket.FIXED_PAYMENT || candidateBucket == FinanceBucket.SAVINGS) {
            return null // Deducted from reserved monthly envelope, not daily discretionary spend
        }
        val delta = candidateAmount - previousEditingAmount
        val projectedTonight = summary.tonightRemaining - delta
        val projectedMtd = summary.mtdSafeBalance - delta
        val unit = settings.resolvedCurrency()

        if (summary.dayIncomeCount > 0) {
            return when {
                projectedTonight < 0L -> ExpenseImpactPreview(
                    level = BudgetAlertLevel.OVERSPENT,
                    projectedTonightRemaining = projectedTonight,
                    projectedMtdRemaining = projectedMtd,
                    message = "هشدار اضافه‌خرج: با این خرید، ${com.example.util.PersianFormat.formatMoney(-projectedTonight, unit)} از باقی‌مانده مجاز امشب بیشتر خرج می‌کنید."
                )
                summary.daySpendablePool > 0L &&
                    (((summary.dayLivingExpense + delta) * 100L) / summary.daySpendablePool) >= settings.warningThresholdPercent ->
                    ExpenseImpactPreview(
                        level = BudgetAlertLevel.CAUTION,
                        projectedTonightRemaining = projectedTonight,
                        projectedMtdRemaining = projectedMtd,
                        message = "احتیاط: پس از این خرید فقط ${com.example.util.PersianFormat.formatMoney(projectedTonight, unit)} از بودجه امشب باقی می‌ماند."
                    )
                else -> ExpenseImpactPreview(
                    level = BudgetAlertLevel.SAFE,
                    projectedTonightRemaining = projectedTonight,
                    projectedMtdRemaining = projectedMtd,
                    message = "پس از این خرید، ${com.example.util.PersianFormat.formatMoney(projectedTonight, unit)} برای امشب باقی می‌ماند."
                )
            }
        } else if (summary.mtdIncome > 0L && projectedMtd < 0L) {
            return ExpenseImpactPreview(
                level = BudgetAlertLevel.CAUTION,
                projectedTonightRemaining = projectedTonight,
                projectedMtdRemaining = projectedMtd,
                message = "توجه: تا پیش از ثبت درآمد امشب، تراز آزاد این ماه ${com.example.util.PersianFormat.formatMoney(projectedMtd, unit)} می‌شود."
            )
        }
        return null
    }
}
