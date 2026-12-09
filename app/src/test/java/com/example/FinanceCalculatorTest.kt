package com.example

import com.example.data.BackupManager
import com.example.data.BudgetAlertLevel
import com.example.data.CommitmentKind
import com.example.data.CurrencyUnit
import com.example.data.FinanceBucket
import com.example.data.FinanceCalculator
import com.example.data.FinanceTransaction
import com.example.data.MonthlyCommitment
import com.example.data.PaymentMethod
import com.example.data.TransactionType
import com.example.data.UserBudgetSettings
import androidx.compose.ui.text.AnnotatedString
import com.example.ui.components.PersianAmountVisualTransformation
import com.example.ui.components.PersianDigitsVisualTransformation
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FinanceCalculatorTest {

    @Test
    fun jalaliRoundTripAndLeapYears() {
        // 1403 is a Jalali leap year (30 days in Esfand); 1404 & 1405 have 29 days
        assertTrue(JalaliCalendar.isJalaliLeapYear(1403))
        assertFalse(JalaliCalendar.isJalaliLeapYear(1404))
        assertFalse(JalaliCalendar.isJalaliLeapYear(1405))
        assertEquals(30, JalaliCalendar.daysInJalaliMonth(1403, 12))
        assertEquals(29, JalaliCalendar.daysInJalaliMonth(1405, 12))
        assertEquals(31, JalaliCalendar.daysInJalaliMonth(1405, 1))
        assertEquals(30, JalaliCalendar.daysInJalaliMonth(1405, 9))

        val date = JalaliDate(1405, 9, 14)
        val gregKey = date.toGregorianDateKey()
        val back = JalaliCalendar.dateKeyToJalali(gregKey)
        assertEquals(date, back)
    }

    @Test
    fun nightlyCalculationReservesRentInstallmentAndSavings() {
        val dateKey = JalaliDate(1405, 9, 10).toGregorianDateKey()
        val settings = UserBudgetSettings(
            currencyUnit = CurrencyUnit.TOMAN.name,
            monthlySavingsGoal = 15_000_000L, // 500,000 / day for 30-day Azar
            warningThresholdPercent = 80,
            deductShopFromIncome = true,
            carryOverEnabled = true
        )
        val commitments = listOf(
            // On 1405/09/10 (30-day Azar), dueDay = 9 targets 1405/10/09 -> exactly 30 days until next due date
            MonthlyCommitment(id = "c1", title = "اجاره خانه", kind = CommitmentKind.HOME_RENT.name, monthlyAmount = 12_000_000L, dueDay = 9, active = true),
            MonthlyCommitment(id = "c2", title = "اجاره مغازه", kind = CommitmentKind.SHOP_RENT.name, monthlyAmount = 18_000_000L, dueDay = 9, active = true),
            MonthlyCommitment(id = "c3", title = "قسط بانک", kind = CommitmentKind.INSTALLMENT.name, monthlyAmount = 6_000_000L, dueDay = 9, active = true)
        )
        // Total fixed = 36,000,000 -> 1,200,000/day; Savings = 15,000,000 -> 500,000/day; Total reserve = 1,700,000/day
        val transactions = listOf(
            FinanceTransaction(id = "t1", type = TransactionType.INCOME.name, bucket = FinanceBucket.SHOP.name, title = "فروش امشب", amount = 5_000_000L, dateKey = dateKey, jalaliDate = "1405/09/10", jalaliMonthKey = "1405-09"),
            FinanceTransaction(id = "t2", type = TransactionType.EXPENSE.name, bucket = FinanceBucket.SHOP.name, title = "خرید جنس عمده", amount = 1_500_000L, dateKey = dateKey, jalaliDate = "1405/09/10", jalaliMonthKey = "1405-09"),
            FinanceTransaction(id = "t3", type = TransactionType.EXPENSE.name, bucket = FinanceBucket.HOME.name, title = "خواربار", amount = 600_000L, dateKey = dateKey, jalaliDate = "1405/09/10", jalaliMonthKey = "1405-09"),
            FinanceTransaction(id = "t4", type = TransactionType.EXPENSE.name, bucket = FinanceBucket.LIFE.name, title = "بنزین", amount = 200_000L, dateKey = dateKey, jalaliDate = "1405/09/10", jalaliMonthKey = "1405-09"),
            // Paying full rent on this day deducts from the rent envelope, NOT from tonight's discretionary spend!
            FinanceTransaction(id = "t5", type = TransactionType.EXPENSE.name, bucket = FinanceBucket.FIXED_PAYMENT.name, title = "پرداخت اجاره خانه", amount = 12_000_000L, dateKey = dateKey, jalaliDate = "1405/09/10", jalaliMonthKey = "1405-09", commitmentId = "c1")
        )

        val summary = FinanceCalculator.computeDashboard(dateKey, settings, commitments, transactions)
        assertEquals(1_200_000L, summary.reserve.totalFixedDaily)
        assertEquals(500_000L, summary.reserve.savingsGoalDaily)
        assertEquals(1_700_000L, summary.reserve.totalReservedDaily)
        // Net income = 5,000,000 - 1,500,000 = 3,500,000
        // Spendable pool = 3,500,000 - 1,700,000 = 1,800,000
        // Living expense = 600,000 + 200,000 = 800,000
        // Tonight remaining = 1,000,000
        assertEquals(3_500_000L, summary.netDayIncome)
        assertEquals(1_800_000L, summary.daySpendablePool)
        assertEquals(1_000_000L, summary.tonightRemaining)
        assertEquals(BudgetAlertLevel.SAFE, summary.alertLevel)
        assertEquals(12_000_000L, summary.commitmentProgressList.first { it.commitment.id == "c1" }.paidThisMonth)

        // Pre-save overspend preview when candidate exceeds 1,000,000 remaining
        val overspendPreview = FinanceCalculator.previewExpenseImpact(summary, settings, 1_350_000L, FinanceBucket.LIFE)
        assertEquals(BudgetAlertLevel.OVERSPENT, overspendPreview?.level)
        assertEquals(-350_000L, overspendPreview?.projectedTonightRemaining)
    }

    @Test
    fun dueDayChangesDailyReserveDynamically() {
        val ref = JalaliDate(1405, 9, 14) // 14 Azar 1405

        // 18,000,000 Tomans due on 37th day (not possible in 30-day month, or due day 8 next month) -> let's test due day 37 -> clamped to 30 Azar (17 days: 14..30)
        // Or test 18,000,000 Tomans with 24 days left: dueDay = 14 + 24 - 1 = 37 (clamped to 30) -> let's set dueDay = 30 -> 17 days -> 18,000,000 / 17 = 1,058,824
        // To test exactly 24 days remaining from 14 Azar: 14 + 24 - 1 = 37 -> dueDay 37 clamps to 30 Azar (17 days), or if we set reference to 7 Azar, dueDay 30 -> 30 - 7 + 1 = 24 days!
        val ref7 = JalaliDate(1405, 9, 7)
        val rent24Days = FinanceCalculator.computeCommitmentSchedule(ref7, dueDay = 30, monthlyAmount = 18_000_000L)
        assertEquals(24, rent24Days.daysUntilDue)
        assertEquals(750_000L, rent24Days.dailyShare) // 18,000,000 / 24 = 750,000

        // Due today (14 Azar) -> 1 day left -> full amount (10,000,000 / 1 = 10,000,000)
        val dueToday = FinanceCalculator.computeCommitmentSchedule(ref, dueDay = 14, monthlyAmount = 10_000_000L)
        assertEquals(1, dueToday.daysUntilDue)
        assertTrue(dueToday.isDueToday)
        assertFalse(dueToday.isNextMonth)
        assertEquals(10_000_000L, dueToday.dailyShare)

        // Due in 5 days (18 Azar, inclusive 14..18 -> 5 days) -> 10,000,000 / 5 = 2,000,000
        val due18 = FinanceCalculator.computeCommitmentSchedule(ref, dueDay = 18, monthlyAmount = 10_000_000L)
        assertEquals(5, due18.daysUntilDue)
        assertEquals(JalaliDate(1405, 9, 18), due18.nextDueDate)
        assertEquals(2_000_000L, due18.dailyShare)

        // Partial payment reduces active cycle nightly share proportionally
        val partial = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = ref,
            dueDay = 19, // 6 days (14..19)
            monthlyAmount = 10_000_000L,
            paidThisMonth = 4_000_000L
        )
        assertEquals(6, partial.daysUntilDue)
        assertEquals(6_000_000L, partial.targetAmountForCycle)
        assertEquals(1_000_000L, partial.dailyShare) // 6,000,000 / 6 = 1,000,000

        // Full payment before due date marks this cycle settled (0/night)
        val settled = FinanceCalculator.computeCommitmentSchedule(
            referenceDate = ref,
            dueDay = 20,
            monthlyAmount = 10_000_000L,
            paidThisMonth = 10_000_000L
        )
        assertTrue(settled.isSettledThisCycle)
        assertEquals(0L, settled.dailyShare)

        // Non-leap Esfand (29 days): dueDay 31 clamps to 29 Esfand; dueDay 1 rolls into 1 Farvardin next year
        val esfandRef = JalaliDate(1405, 12, 20)
        val esfand31 = FinanceCalculator.computeCommitmentSchedule(esfandRef, dueDay = 31, monthlyAmount = 10_000_000L)
        assertEquals(10, esfand31.daysUntilDue)
        assertEquals(JalaliDate(1405, 12, 29), esfand31.nextDueDate)
        val farvardin1 = FinanceCalculator.computeCommitmentSchedule(esfandRef, dueDay = 1, monthlyAmount = 11_000_000L)
        assertEquals(11, farvardin1.daysUntilDue)
        assertEquals(JalaliDate(1406, 1, 1), farvardin1.nextDueDate)
        assertEquals(1_000_000L, farvardin1.dailyShare)
    }

    @Test
    fun highVolume350TransactionsZeroDrift() {
        val month = 9
        val year = 1405
        val txs = mutableListOf<FinanceTransaction>()
        var expectedIncome = 0L
        var expectedHome = 0L
        for (i in 1..350) {
            val day = ((i - 1) % 30) + 1
            val j = JalaliDate(year, month, day)
            val dk = j.toGregorianDateKey()
            if (i % 10 == 0) {
                val amt = 4_123_456L
                expectedIncome += amt
                txs.add(
                    FinanceTransaction(
                        id = "inc_$i",
                        type = TransactionType.INCOME.name,
                        bucket = FinanceBucket.SHOP.name,
                        category = "فروش روزانه",
                        title = "فروش #$i",
                        amount = amt,
                        paymentMethod = PaymentMethod.CARD.name,
                        dateKey = dk,
                        jalaliDate = j.toAsciiSlash(),
                        jalaliMonthKey = j.toAsciiMonthKey(),
                        timeText = "22:00",
                        epochMillis = i.toLong()
                    )
                )
            } else {
                val amt = 137_500L + i
                expectedHome += amt
                txs.add(
                    FinanceTransaction(
                        id = "exp_$i",
                        type = TransactionType.EXPENSE.name,
                        bucket = FinanceBucket.HOME.name,
                        category = "خواربار",
                        title = "خرید #$i",
                        amount = amt,
                        paymentMethod = PaymentMethod.CARD.name,
                        dateKey = dk,
                        jalaliDate = j.toAsciiSlash(),
                        jalaliMonthKey = j.toAsciiMonthKey(),
                        timeText = "12:15",
                        epochMillis = i.toLong()
                    )
                )
            }
        }
        val lastDayKey = JalaliDate(year, month, 30).toGregorianDateKey()
        val summary = FinanceCalculator.computeDashboard(lastDayKey, UserBudgetSettings(), emptyList(), txs)
        assertEquals(350, summary.mtdTransactionCount)
        assertEquals(expectedIncome, summary.mtdIncome)
        assertEquals(expectedHome, summary.mtdHomeExpense)
    }

    @Test
    fun persianDigitsAndBackupRoundTrip() {
        assertEquals(1_250_000L, PersianFormat.parseAmountInput("۱٬۲۵۰٬۰۰۰"))
        val settings = UserBudgetSettings(displayName = "دانیال", shopName = "مغازه", monthlySavingsGoal = 9_000_000L)
        val commits = listOf(MonthlyCommitment(id = "c1", title = "اجاره", kind = CommitmentKind.SHOP_RENT.name, monthlyAmount = 20_000_000L, dueDay = 5, active = true))
        val txs = listOf(FinanceTransaction(id = "t1", type = TransactionType.EXPENSE.name, bucket = FinanceBucket.LIFE.name, category = "رفت‌وآمد", title = "اسنپ", amount = 85_000L, dateKey = "2026-12-05", jalaliDate = "1405/09/14", jalaliMonthKey = "1405-09", timeText = "09:30", epochMillis = 12345L))

        val json = BackupManager.encodeToJson(settings, commits, txs)
        val decoded = BackupManager.decodeFromJson(json).getOrThrow()
        assertEquals("مغازه", decoded.settings?.shopName)
        assertEquals(9_000_000L, decoded.settings?.monthlySavingsGoal)
        assertEquals(1, decoded.commitments.size)
        assertEquals("c1", decoded.commitments.first().id)
        assertEquals(1, decoded.transactions.size)
        assertEquals(85_000L, decoded.transactions.first().amount)
    }

    @Test
    fun persianAmountVisualTransformationOffsetMappingIsValid() {
        val amountTx = PersianAmountVisualTransformation()
        val cases = listOf(
            "" to "",
            "5" to "۵",
            "250" to "۲۵۰",
            "1000" to "۱٬۰۰۰",
            "1250000" to "۱٬۲۵۰٬۰۰۰",
            "99999999999999" to "۹۹٬۹۹۹٬۹۹۹٬۹۹۹٬۹۹۹"
        )
        for ((raw, expected) in cases) {
            val res = amountTx.filter(AnnotatedString(raw))
            assertEquals(expected, res.text.text)
            val mapping = res.offsetMapping
            val tLen = res.text.length

            var prevTrans = 0
            for (o in 0..raw.length) {
                val mapped = mapping.originalToTransformed(o)
                assertTrue("origToTrans($o) out of bounds for '$raw': $mapped", mapped in 0..tLen)
                assertTrue("origToTrans not monotonic for '$raw' at $o", mapped >= prevTrans)
                prevTrans = mapped
            }

            var prevOrig = 0
            for (t in 0..tLen) {
                val mapped = mapping.transformedToOriginal(t)
                assertTrue("transToOrig($t) out of bounds for '$raw': $mapped", mapped in 0..raw.length)
                assertTrue("transToOrig not monotonic for '$raw' at $t", mapped >= prevOrig)
                prevOrig = mapped
            }
        }

        val digitsTx = PersianDigitsVisualTransformation()
        val timeRes = digitsTx.filter(AnnotatedString("21:45"))
        assertEquals("۲۱:۴۵", timeRes.text.text)
        assertEquals(5, timeRes.offsetMapping.originalToTransformed(5))
        assertEquals(3, timeRes.offsetMapping.transformedToOriginal(3))
    }
}
