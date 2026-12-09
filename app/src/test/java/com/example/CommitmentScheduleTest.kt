package com.example

import com.example.data.CommitmentKind
import com.example.data.FinanceBucket
import com.example.data.FinanceCalculator
import com.example.data.FinanceTransaction
import com.example.data.MonthlyCommitment
import com.example.data.TransactionType
import com.example.data.UserBudgetSettings
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class CommitmentScheduleTest {

    private fun timestampFor(date: JalaliDate): Timestamp {
        val millis = JalaliCalendar.epochMillisFor(date.toGregorianDateKey(), "12:00")
        return Timestamp(Date(millis))
    }

    private fun incomeTx(id: String, date: JalaliDate, amount: Long = 2_000_000L): FinanceTransaction {
        return FinanceTransaction(
            id = id,
            userId = "u1",
            type = TransactionType.INCOME.name,
            bucket = FinanceBucket.SHOP.name,
            category = "فروش روزانه مغازه",
            title = "فروش",
            amount = amount,
            dateKey = date.toGregorianDateKey(),
            jalaliDate = date.toAsciiSlash(),
            jalaliMonthKey = date.toAsciiMonthKey(),
            timeText = "22:00",
            epochMillis = JalaliCalendar.epochMillisFor(date.toGregorianDateKey(), "22:00")
        )
    }

    @Test
    fun jalaliEpochDay_isMonotonicAcrossLeapAndNonLeapYearBoundaries() {
        // 1403 is a Jalali leap year (30 days in Esfand)
        assertTrue(JalaliCalendar.isJalaliLeapYear(1403))
        assertEquals(
            1,
            JalaliCalendar.daysBetween(JalaliDate(1403, 12, 30), JalaliDate(1404, 1, 1))
        )
        // 1405 is a non-leap year (29 days in Esfand)
        assertFalse(JalaliCalendar.isJalaliLeapYear(1405))
        assertEquals(
            1,
            JalaliCalendar.daysBetween(JalaliDate(1405, 12, 29), JalaliDate(1406, 1, 1))
        )
        // Shahrivar (31) -> Mehr (30)
        assertEquals(
            1,
            JalaliCalendar.daysBetween(JalaliDate(1405, 6, 31), JalaliDate(1405, 7, 1))
        )
        assertEquals(
            24,
            JalaliCalendar.daysBetweenInclusive(JalaliDate(1405, 9, 7), JalaliDate(1405, 9, 30))
        )
        assertEquals(
            24,
            JalaliCalendar.daysBetweenInclusive(JalaliDate(1405, 9, 16), JalaliDate(1405, 10, 9))
        )
    }

    @Test
    fun rent18MillionOver24Days_sameMonthAndCrossMonth() {
        // Same-month: 7 Azar -> 30 Azar (inclusive = 24 days)
        val sameMonthRef = JalaliDate(1405, 9, 7)
        val sameMonthDueDay = FinanceCalculator.dueDayForDeadlineDays(sameMonthRef, 24)
        assertEquals(30, sameMonthDueDay)
        val sameMonthSchedule = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = sameMonthRef,
            dueDay = sameMonthDueDay,
            monthlyAmount = 18_000_000L
        )
        assertEquals(24, sameMonthSchedule.daysUntilDue)
        assertEquals(JalaliDate(1405, 9, 30), sameMonthSchedule.nextDueDate)
        assertFalse(sameMonthSchedule.isNextMonth)
        assertEquals(750_000L, sameMonthSchedule.dailyShare)

        // Cross-month: 16 Azar -> 9 Dey (inclusive = 15 days in Azar + 9 days in Dey = 24 days)
        val crossMonthRef = JalaliDate(1405, 9, 16)
        val crossMonthDueDay = FinanceCalculator.dueDayForDeadlineDays(crossMonthRef, 24)
        assertEquals(9, crossMonthDueDay)
        val crossMonthSchedule = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = crossMonthRef,
            dueDay = crossMonthDueDay,
            monthlyAmount = 18_000_000L
        )
        assertEquals(24, crossMonthSchedule.daysUntilDue)
        assertEquals(JalaliDate(1405, 10, 9), crossMonthSchedule.nextDueDate)
        assertTrue(crossMonthSchedule.isNextMonth)
        assertEquals(750_000L, crossMonthSchedule.dailyShare)
    }

    @Test
    fun deadlineDaysToDueDay_bijectiveRoundTripAcrossBoundaryDates() {
        val boundaryDates = listOf(
            // Leap year 1403
            JalaliDate(1403, 12, 20),
            JalaliDate(1403, 12, 30),
            // Non-leap year 1405
            JalaliDate(1405, 1, 1),
            JalaliDate(1405, 6, 31),
            JalaliDate(1405, 9, 16),
            JalaliDate(1405, 11, 20),
            JalaliDate(1405, 11, 30),
            JalaliDate(1405, 12, 20),
            JalaliDate(1405, 12, 29)
        )

        for (ref in boundaryDates) {
            val maxDays = ref.daysInThisMonth()
            val seenDueDays = mutableSetOf<Int>()
            for (d in 1..maxDays) {
                val target = FinanceCalculator.targetDateForDeadlineDays(ref, d)
                val dueDay = FinanceCalculator.dueDayForDeadlineDays(ref, d)
                assertTrue("dueDay $dueDay out of 1..31 for ref=$ref d=$d", dueDay in 1..31)
                assertTrue(
                    "duplicate dueDay=$dueDay for ref=$ref d=$d",
                    seenDueDays.add(dueDay)
                )
                val schedule = FinanceCalculator.computeCommitmentSchedule(
                    referenceDate = ref,
                    dueDay = dueDay,
                    monthlyAmount = 10_000_000L
                )
                assertEquals("ref=$ref d=$d dueDay=$dueDay target=$target", d, schedule.daysUntilDue)
                assertEquals("ref=$ref d=$d dueDay=$dueDay", target, schedule.nextDueDate)
            }
        }
    }

    @Test
    fun consecutive24NightsWithIncome_keeps18MillionLockedAt750kCrossMonth() {
        val startDate = JalaliDate(1405, 9, 16)
        val dueDay = FinanceCalculator.dueDayForDeadlineDays(startDate, 24) // 9 Dey
        val rent = MonthlyCommitment(
            id = "rent_home",
            userId = "u1",
            title = "اجاره خانه",
            kind = CommitmentKind.HOME_RENT.name,
            monthlyAmount = 18_000_000L,
            dueDay = dueDay,
            active = true,
            createdAt = timestampFor(startDate)
        )

        val incomeEpochs = mutableSetOf<Long>()
        var totalReserved = 0L
        for (i in 0 until 24) {
            val currentDate = JalaliCalendar.addDaysToJalali(startDate, i)
            val reserve = FinanceCalculator.calculateReserve(
                commitments = listOf(rent),
                monthlySavingsGoal = 0L,
                referenceDate = currentDate,
                incomeEpochDays = incomeEpochs
            )
            assertEquals("Night ${i + 1} ($currentDate) should stay at 750,000", 750_000L, reserve.homeRentDaily)
            totalReserved += reserve.homeRentDaily
            // User logs income at end of night i
            incomeEpochs.add(JalaliCalendar.toEpochDay(currentDate))
        }
        assertEquals(18_000_000L, totalReserved)
    }

    @Test
    fun nonDivisible10MillionOver24Nights_sumsExactlyWithoutDrift() {
        val startDate = JalaliDate(1405, 9, 7) // 7 Azar -> 30 Azar (24 days)
        val commitment = MonthlyCommitment(
            id = "rent_shop",
            userId = "u1",
            title = "اجاره مغازه",
            kind = CommitmentKind.SHOP_RENT.name,
            monthlyAmount = 10_000_000L,
            dueDay = 30,
            active = true,
            createdAt = timestampFor(startDate)
        )

        val incomeEpochs = mutableSetOf<Long>()
        var totalReserved = 0L
        for (i in 0 until 24) {
            val currentDate = JalaliCalendar.addDaysToJalali(startDate, i)
            val reserve = FinanceCalculator.calculateReserve(
                commitments = listOf(commitment),
                monthlySavingsGoal = 0L,
                referenceDate = currentDate,
                incomeEpochDays = incomeEpochs
            )
            assertTrue(
                "Night ${i + 1} share=${reserve.shopRentDaily} expected 416666 or 416667",
                reserve.shopRentDaily == 416_666L || reserve.shopRentDaily == 416_667L
            )
            totalReserved += reserve.shopRentDaily
            incomeEpochs.add(JalaliCalendar.toEpochDay(currentDate))
        }
        assertEquals(10_000_000L, totalReserved)
    }

    @Test
    fun missedIncomeNight_autoCompensatesAcrossRemainingDaysAndRestabilizes() {
        val startDate = JalaliDate(1405, 9, 7) // 24 days to 30 Azar
        val rent = MonthlyCommitment(
            id = "rent_home",
            userId = "u1",
            title = "اجاره خانه",
            kind = CommitmentKind.HOME_RENT.name,
            monthlyAmount = 18_000_000L,
            dueDay = 30,
            active = true,
            createdAt = timestampFor(startDate)
        )

        // Night 1 (7 Azar): income logged -> 750,000 reserved
        // Night 2 (8 Azar): NO income logged (shop closed)
        val incomeEpochs = mutableSetOf(JalaliCalendar.toEpochDay(startDate))

        // Night 3 (9 Azar): 22 days left, 17,250,000 remaining -> ceil(17,250,000 / 22) = 784,091
        val night3 = JalaliCalendar.addDaysToJalali(startDate, 2)
        val night3Reserve = FinanceCalculator.calculateReserve(
            commitments = listOf(rent),
            monthlySavingsGoal = 0L,
            referenceDate = night3,
            incomeEpochDays = incomeEpochs
        )
        assertEquals(784_091L, night3Reserve.homeRentDaily)

        // Now log income every remaining night (nights 3..24) and verify total = 18,000,000
        var totalCollected = 750_000L // night 1
        for (i in 2 until 24) {
            val date = JalaliCalendar.addDaysToJalali(startDate, i)
            val r = FinanceCalculator.calculateReserve(
                commitments = listOf(rent),
                monthlySavingsGoal = 0L,
                referenceDate = date,
                incomeEpochDays = incomeEpochs
            )
            assertTrue(
                "Night ${i + 1} share=${r.homeRentDaily} should stabilize near 784,090..784,091",
                r.homeRentDaily in 784_090L..784_091L
            )
            totalCollected += r.homeRentDaily
            incomeEpochs.add(JalaliCalendar.toEpochDay(date))
        }
        assertEquals(18_000_000L, totalCollected)
    }

    @Test
    fun paidThisMonthAndPriorAutoReserve_usesMaxWithoutDoubleCounting() {
        val ref = JalaliDate(1405, 9, 11) // 20 days left to 30 Azar
        // Suppose 4 prior nights auto-reserved 3,000,000 AND user already transferred 3,000,000 to landlord.
        val scheduleEqual = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = ref,
            dueDay = 30,
            monthlyAmount = 18_000_000L,
            paidThisMonth = 3_000_000L,
            autoReservedPriorDays = 3_000_000L,
            priorIncomeDaysCount = 4
        )
        assertEquals(3_000_000L, scheduleEqual.alreadyCovered)
        assertEquals(15_000_000L, scheduleEqual.targetAmountForCycle)
        assertEquals(750_000L, scheduleEqual.dailyShare)

        // If user paid MORE cash (8,000,000) than auto-reserved (3,000,000), cash payment wins.
        val schedulePaidHigher = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = ref,
            dueDay = 30,
            monthlyAmount = 18_000_000L,
            paidThisMonth = 8_000_000L,
            autoReservedPriorDays = 3_000_000L,
            priorIncomeDaysCount = 4
        )
        assertEquals(8_000_000L, schedulePaidHigher.alreadyCovered)
        assertEquals(10_000_000L, schedulePaidHigher.targetAmountForCycle)
        assertEquals(500_000L, schedulePaidHigher.dailyShare)
    }

    @Test
    fun nextMonthCycle_doesNotSubtractPaidThisMonthForPassedDueDate() {
        // Today is 15 Azar; dueDay is 5 (already passed on 5 Azar and paid in full!).
        val ref = JalaliDate(1405, 9, 15)
        val schedule = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = ref,
            dueDay = 5,
            monthlyAmount = 10_500_000L,
            paidThisMonth = 10_500_000L,
            autoReservedPriorDays = 0L
        )
        assertTrue(schedule.isNextMonth)
        assertFalse(schedule.isSettledThisCycle)
        // Remaining days: (30 - 15) + 5 + 1 = 21 days until 5 Dey
        assertEquals(21, schedule.daysUntilDue)
        assertEquals(10_500_000L, schedule.targetAmountForCycle)
        assertEquals(500_000L, schedule.dailyShare)
    }

    @Test
    fun settledSavingsGoal_zerosDailyShareWhilePreservingMtdTarget() {
        val date = JalaliDate(1405, 9, 10) // 30-day month, 10 days elapsed
        val settings = UserBudgetSettings(
            userId = "u1",
            monthlySavingsGoal = 6_000_000L // 200,000/day base -> 2,000,000 MTD target on day 10
        )
        val deposit = FinanceTransaction(
            id = "sav1",
            userId = "u1",
            type = TransactionType.SAVINGS_DEPOSIT.name,
            bucket = FinanceBucket.SAVINGS.name,
            category = "پس‌انداز روزانه",
            title = "تکمیل پس‌انداز",
            amount = 6_000_000L,
            dateKey = date.toGregorianDateKey(),
            jalaliDate = date.toAsciiSlash(),
            jalaliMonthKey = date.toAsciiMonthKey()
        )

        val summary = FinanceCalculator.computeDashboard(
            selectedDateKey = date.toGregorianDateKey(),
            settings = settings,
            commitments = emptyList(),
            allTransactions = listOf(deposit)
        )
        assertTrue(summary.reserve.isSavingsGoalSettled)
        assertEquals(0L, summary.reserve.savingsGoalDaily)
        assertEquals(0L, summary.reserve.savingsCatchUpDaily)
        assertEquals(0L, summary.reserve.savingsRemainingMonthly)
        assertEquals(2_000_000L, summary.mtdSavingsReservedTarget)
    }

    @Test
    fun dashboardRequiredDailyIncome_equalsSumOfActiveCommitmentsAndSavings() {
        val date = JalaliDate(1405, 9, 7) // 30-day Azar
        val created = timestampFor(date)
        val commitments = listOf(
            MonthlyCommitment(
                id = "home",
                userId = "u1",
                title = "اجاره خانه",
                kind = CommitmentKind.HOME_RENT.name,
                monthlyAmount = 18_000_000L,
                dueDay = 30, // 24 days -> 750,000/day
                active = true,
                createdAt = created
            ),
            MonthlyCommitment(
                id = "shop",
                userId = "u1",
                title = "اجاره مغازه",
                kind = CommitmentKind.SHOP_RENT.name,
                monthlyAmount = 10_000_000L,
                dueDay = 26, // 20 days -> 500,000/day
                active = true,
                createdAt = created
            ),
            MonthlyCommitment(
                id = "inactive",
                userId = "u1",
                title = "قسط غیرفعال",
                kind = CommitmentKind.INSTALLMENT.name,
                monthlyAmount = 9_000_000L,
                dueDay = 15,
                active = false,
                createdAt = created
            )
        )
        val settings = UserBudgetSettings(
            userId = "u1",
            monthlySavingsGoal = 6_000_000L // 30 days -> 200,000/day
        )

        val summary = FinanceCalculator.computeDashboard(
            selectedDateKey = date.toGregorianDateKey(),
            settings = settings,
            commitments = commitments,
            allTransactions = listOf(incomeTx("inc1", date, 3_000_000L))
        )

        val activeSum = summary.commitmentProgressList
            .filter { it.commitment.active }
            .sumOf { it.dailyShare }
        assertEquals(750_000L + 500_000L, activeSum)
        assertEquals(200_000L, summary.reserve.savingsGoalDaily)
        assertEquals(activeSum + summary.reserve.savingsGoalDaily, summary.reserve.totalReservedDaily)
        assertEquals(1_450_000L, summary.reserve.totalReservedDaily)
        assertEquals(1_550_000L, summary.tonightRemaining)
    }
}
