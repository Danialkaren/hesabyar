package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream

data class PdfReportRequest(
    val title: String,
    val startDateKey: String,
    val endDateKey: String,
    val bucketFilter: FinanceBucket?, // null = all buckets
    val includeCommitments: Boolean = true
)

/**
 * Generates crisp multi-page A4 Persian RTL PDF financial reports using Android PdfDocument
 * and bundled Vazirmatn Typeface with native HarfBuzz Arabic/Persian shaping via StaticLayout.
 * Scales smoothly to 300+ transactions per month with repeated table headers and page numbers.
 */
object PdfReportGenerator {

    private const val PAGE_WIDTH = 595   // A4 width in PostScript points (72 DPI)
    private const val PAGE_HEIGHT = 842  // A4 height in PostScript points
    private const val MARGIN_X = 28f
    private const val MARGIN_TOP = 28f
    private const val MARGIN_BOTTOM = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)

    private val COLOR_EMERALD = Color.rgb(11, 79, 74)
    private val COLOR_EMERALD_SOFT = Color.rgb(225, 240, 237)
    private val COLOR_GOLD = Color.rgb(184, 121, 20)
    private val COLOR_GOLD_SOFT = Color.rgb(252, 243, 224)
    private val COLOR_INCOME = Color.rgb(21, 122, 87)
    private val COLOR_EXPENSE = Color.rgb(194, 59, 43)
    private val COLOR_INK = Color.rgb(23, 32, 31)
    private val COLOR_MUTED = Color.rgb(92, 106, 103)
    private val COLOR_STRIPE = Color.rgb(248, 246, 241)
    private val COLOR_BORDER = Color.rgb(215, 209, 196)

    fun generateBytes(
        context: Context,
        request: PdfReportRequest,
        settings: UserBudgetSettings,
        commitments: List<MonthlyCommitment>,
        allTransactions: List<FinanceTransaction>
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        writePdf(context, request, settings, commitments, allTransactions, baos)
        return baos.toByteArray()
    }

    fun writeToCacheFile(
        context: Context,
        fileName: String,
        request: PdfReportRequest,
        settings: UserBudgetSettings,
        commitments: List<MonthlyCommitment>,
        allTransactions: List<FinanceTransaction>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { out ->
            writePdf(context, request, settings, commitments, allTransactions, out)
        }
        return file
    }

    fun writePdf(
        context: Context,
        request: PdfReportRequest,
        settings: UserBudgetSettings,
        commitments: List<MonthlyCommitment>,
        allTransactions: List<FinanceTransaction>,
        outputStream: OutputStream
    ) {
        val baseTypeface = ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val unit = settings.resolvedCurrency()

        val filtered = allTransactions
            .filter { it.dateKey >= request.startDateKey && it.dateKey <= request.endDateKey }
            .filter { request.bucketFilter == null || it.resolvedBucket() == request.bucketFilter }
            .sortedWith(compareBy<FinanceTransaction> { it.dateKey }.thenBy { it.epochMillis })

        val totalIncome = filtered.filter { it.resolvedType() == TransactionType.INCOME }.sumOf { it.amount }
        val totalShop = filtered.filter { it.resolvedType() == TransactionType.EXPENSE && it.resolvedBucket() == FinanceBucket.SHOP }.sumOf { it.amount }
        val totalHome = filtered.filter { it.resolvedType() == TransactionType.EXPENSE && it.resolvedBucket() == FinanceBucket.HOME }.sumOf { it.amount }
        val totalLife = filtered.filter { it.resolvedType() == TransactionType.EXPENSE && it.resolvedBucket() == FinanceBucket.LIFE }.sumOf { it.amount }
        val totalFixedPaid = filtered.filter { it.resolvedType() == TransactionType.EXPENSE && it.resolvedBucket() == FinanceBucket.FIXED_PAYMENT }.sumOf { it.amount }
        val totalSavings = filtered.filter { it.resolvedType() == TransactionType.SAVINGS_DEPOSIT || (it.resolvedType() == TransactionType.EXPENSE && it.resolvedBucket() == FinanceBucket.SAVINGS) }.sumOf { it.amount }
        val totalAllExpenses = totalShop + totalHome + totalLife + totalFixedPaid
        val netBalance = totalIncome - totalAllExpenses - totalSavings

        val startJalali = JalaliCalendar.dateKeyToJalali(request.startDateKey).toPersianFull()
        val endJalali = JalaliCalendar.dateKeyToJalali(request.endDateKey).toPersianFull()
        val generatedJalali = "${JalaliCalendar.todayJalali().toPersianSlash()} - ${PersianFormat.toPersianDigits(JalaliCalendar.currentTimeText())}"

        val doc = PdfDocument()
        try {
        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = MARGIN_TOP

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER
            strokeWidth = 0.7f
        }

        fun makeTextPaint(size: Float, color: Int, bold: Boolean = false) =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (bold) boldTypeface else baseTypeface
            }

        fun drawRtlText(
            target: Canvas,
            text: String,
            x: Float,
            topY: Float,
            width: Float,
            paint: TextPaint,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): Float {
            val w = width.toInt().coerceAtLeast(10)
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(1.5f, 1.0f)
                .setIncludePad(false)
                .build()
            target.save()
            target.translate(x, topY)
            layout.draw(target)
            target.restore()
            return layout.height.toFloat()
        }

        fun drawFooter(target: Canvas, currentPage: Int) {
            val lineY = PAGE_HEIGHT - MARGIN_BOTTOM + 6f
            strokePaint.color = COLOR_BORDER
            target.drawLine(MARGIN_X, lineY, PAGE_WIDTH - MARGIN_X, lineY, strokePaint)
            val footerPaint = makeTextPaint(7.5f, COLOR_MUTED)
            drawRtlText(
                target,
                "تهیه‌شده با اپلیکیشن حساب‌یار • تاریخ صدور: $generatedJalali",
                MARGIN_X,
                lineY + 5f,
                CONTENT_WIDTH * 0.72f,
                footerPaint,
                Layout.Alignment.ALIGN_OPPOSITE
            )
            drawRtlText(
                target,
                "صفحه ${PersianFormat.toPersianDigits(currentPage)}",
                MARGIN_X + CONTENT_WIDTH * 0.75f,
                lineY + 5f,
                CONTENT_WIDTH * 0.25f,
                footerPaint,
                Layout.Alignment.ALIGN_NORMAL
            )
        }

        fun startNewPage() {
            page?.let { p ->
                canvas?.let { drawFooter(it, pageNumber) }
                doc.finishPage(p)
            }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = doc.startPage(info)
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = MARGIN_TOP
        }

        // Column widths (sum = CONTENT_WIDTH = 539pt), laid out RIGHT-TO-LEFT!
        // Rightmost: ردیف (28) | تاریخ و ساعت (74) | شرح و توضیحات (169) | بخش و دسته (98) | پرداخت (56) | مبلغ (114)
        val colRow = 28f
        val colDate = 74f
        val colTitle = 169f
        val colCat = 98f
        val colPay = 56f
        val colAmount = CONTENT_WIDTH - (colRow + colDate + colTitle + colCat + colPay) // 114f

        val xAmount = MARGIN_X
        val xPay = xAmount + colAmount
        val xCat = xPay + colPay
        val xTitle = xCat + colCat
        val xDate = xTitle + colTitle
        val xRow = xDate + colDate

        fun drawTableHeader(target: Canvas) {
            val h = 24f
            fillPaint.color = COLOR_EMERALD
            target.drawRoundRect(
                RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + h),
                5f, 5f, fillPaint
            )
            val hp = makeTextPaint(8f, Color.WHITE, bold = true)
            val ty = y + 6f
            drawRtlText(target, "#", xRow + 2f, ty, colRow - 4f, hp, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(target, "تاریخ / ساعت", xDate + 2f, ty, colDate - 4f, hp, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(target, "شرح تراکنش", xTitle + 4f, ty, colTitle - 8f, hp, Layout.Alignment.ALIGN_NORMAL)
            drawRtlText(target, "بخش / دسته", xCat + 4f, ty, colCat - 8f, hp, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(target, "پرداخت", xPay + 2f, ty, colPay - 4f, hp, Layout.Alignment.ALIGN_CENTER)
            drawRtlText(target, "مبلغ (${unit.persianLabel})", xAmount + 4f, ty, colAmount - 8f, hp, Layout.Alignment.ALIGN_CENTER)
            y += h + 2f
        }

        startNewPage()
        val c0 = canvas!!

        // 1. Header Banner
        fillPaint.color = COLOR_EMERALD
        c0.drawRoundRect(
            RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 68f),
            12f, 12f, fillPaint
        )
        val shopSubtitle = settings.shopName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        val filterSubtitle = request.bucketFilter?.let { " • فیلتر: ${it.persianLabel}" } ?: " • همه بخش‌ها"
        drawRtlText(
            c0,
            "گزارش مالی حساب‌یار$shopSubtitle",
            MARGIN_X + 14f,
            y + 11f,
            CONTENT_WIDTH - 28f,
            makeTextPaint(14f, Color.WHITE, bold = true)
        )
        drawRtlText(
            c0,
            "${request.title} | از $startJalali تا $endJalali$filterSubtitle",
            MARGIN_X + 14f,
            y + 34f,
            CONTENT_WIDTH - 28f,
            makeTextPaint(8.8f, Color.rgb(214, 240, 235))
        )
        drawRtlText(
            c0,
            "تعداد کل تراکنش‌ها: ${PersianFormat.toPersianDigits(filtered.size)} مورد",
            MARGIN_X + 14f,
            y + 49f,
            CONTENT_WIDTH - 28f,
            makeTextPaint(8f, Color.rgb(245, 214, 145))
        )
        y += 78f

        // 2. KPI Summary Grid (4 boxes)
        val boxGap = 8f
        val boxW = (CONTENT_WIDTH - boxGap * 3) / 4f
        val boxH = 48f
        val kpis = listOf(
            Triple("جمع درآمد", PersianFormat.formatMoney(totalIncome, unit), COLOR_INCOME),
            Triple("جمع کل هزینه‌ها", PersianFormat.formatMoney(totalAllExpenses, unit), COLOR_EXPENSE),
            Triple("واریز پس‌انداز", PersianFormat.formatMoney(totalSavings, unit), COLOR_GOLD),
            Triple("تراز خالص دوره", PersianFormat.formatMoney(netBalance, unit), if (netBalance >= 0) COLOR_EMERALD else COLOR_EXPENSE)
        )
        for ((idx, kpi) in kpis.withIndex()) {
            // RTL order: index 0 on the right
            val bx = PAGE_WIDTH - MARGIN_X - ((idx + 1) * boxW) - (idx * boxGap)
            fillPaint.color = COLOR_STRIPE
            val rect = RectF(bx, y, bx + boxW, y + boxH)
            c0.drawRoundRect(rect, 8f, 8f, fillPaint)
            strokePaint.color = COLOR_BORDER
            c0.drawRoundRect(rect, 8f, 8f, strokePaint)
            // Accent top bar
            fillPaint.color = kpi.third
            c0.drawRoundRect(RectF(bx, y, bx + boxW, y + 4f), 2f, 2f, fillPaint)

            drawRtlText(
                c0, kpi.first, bx + 6f, y + 10f, boxW - 12f,
                makeTextPaint(7.5f, COLOR_MUTED), Layout.Alignment.ALIGN_CENTER
            )
            drawRtlText(
                c0, kpi.second, bx + 4f, y + 25f, boxW - 8f,
                makeTextPaint(8.8f, kpi.third, bold = true), Layout.Alignment.ALIGN_CENTER
            )
        }
        y += boxH + 10f

        // 3. Bucket Breakdown Strip
        fillPaint.color = COLOR_EMERALD_SOFT
        val stripH = 26f
        c0.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + stripH), 6f, 6f, fillPaint)
        val stripText = "تفکیک هزینه‌ها:   " +
            "مغازه: ${PersianFormat.formatNumber(totalShop)}   |   " +
            "خانه: ${PersianFormat.formatNumber(totalHome)}   |   " +
            "زندگی: ${PersianFormat.formatNumber(totalLife)}   |   " +
            "تعهدات و اقساط: ${PersianFormat.formatNumber(totalFixedPaid)}  ${unit.persianLabel}"
        drawRtlText(
            c0, stripText, MARGIN_X + 8f, y + 7f, CONTENT_WIDTH - 16f,
            makeTextPaint(7.8f, COLOR_EMERALD, bold = true), Layout.Alignment.ALIGN_CENTER
        )
        y += stripH + 10f

        // 4. Monthly Commitments Snapshot (if enabled & non-empty)
        val activeCommitments = commitments.filter { it.active }
        if (request.includeCommitments && (activeCommitments.isNotEmpty() || settings.monthlySavingsGoal > 0L)) {
            val totalFixed = activeCommitments.sumOf { it.monthlyAmount }
            fillPaint.color = COLOR_GOLD_SOFT
            val headerText = "تنظیمات ثابت ماهانه: تعهدات فعال (${PersianFormat.toPersianDigits(activeCommitments.size)} مورد) = ${PersianFormat.formatMoney(totalFixed, unit)}   |   هدف پس‌انداز ماهانه = ${PersianFormat.formatMoney(settings.monthlySavingsGoal, unit)}"
            c0.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 23f), 6f, 6f, fillPaint)
            drawRtlText(
                c0, headerText, MARGIN_X + 8f, y + 6f, CONTENT_WIDTH - 16f,
                makeTextPaint(7.6f, COLOR_GOLD, bold = true), Layout.Alignment.ALIGN_CENTER
            )
            y += 29f
        }

        // 5. Transactions Table
        if (filtered.isEmpty()) {
            drawRtlText(
                c0,
                "در این بازه زمانی هیچ تراکنشی ثبت نشده است.",
                MARGIN_X,
                y + 30f,
                CONTENT_WIDTH,
                makeTextPaint(10f, COLOR_MUTED),
                Layout.Alignment.ALIGN_CENTER
            )
        } else {
            drawTableHeader(c0)
            val rowTextPaint = makeTextPaint(7.6f, COLOR_INK)
            val rowMutedPaint = makeTextPaint(6.8f, COLOR_MUTED)
            val rowIndexPaint = makeTextPaint(7.2f, COLOR_MUTED)
            val incomeAmountPaint = makeTextPaint(7.8f, COLOR_INCOME, bold = true)
            val savingsAmountPaint = makeTextPaint(7.8f, COLOR_GOLD, bold = true)
            val expenseAmountPaint = makeTextPaint(7.8f, COLOR_EXPENSE, bold = true)
            val bottomLimit = PAGE_HEIGHT - MARGIN_BOTTOM - 10f

            for ((index, tx) in filtered.withIndex()) {
                val titleDetail = buildString {
                    append(tx.title)
                    if (!tx.quantityNote.isNullOrBlank()) append(" (${tx.quantityNote})")
                    if (!tx.note.isNullOrBlank()) append("\n${tx.note}")
                }
                val titleLayout = StaticLayout.Builder.obtain(
                    titleDetail, 0, titleDetail.length, rowTextPaint, (colTitle - 8f).toInt()
                )
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setLineSpacing(1.2f, 1.0f)
                    .setIncludePad(false)
                    .build()

                val rowHeight = (titleLayout.height + 10f).coerceAtLeast(22f)
                if (y + rowHeight > bottomLimit) {
                    startNewPage()
                    drawTableHeader(canvas!!)
                }

                val target = canvas!!
                if (index % 2 == 1) {
                    fillPaint.color = COLOR_STRIPE
                    target.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight, fillPaint)
                }

                val txType = tx.resolvedType()
                val amountPaint = when (txType) {
                    TransactionType.INCOME -> incomeAmountPaint
                    TransactionType.SAVINGS_DEPOSIT -> savingsAmountPaint
                    TransactionType.EXPENSE -> expenseAmountPaint
                }
                val sign = when (txType) {
                    TransactionType.INCOME -> "+"
                    TransactionType.SAVINGS_DEPOSIT -> ""
                    TransactionType.EXPENSE -> "−"
                }

                val midY = y + 5f
                drawRtlText(
                    target,
                    PersianFormat.toPersianDigits(index + 1),
                    xRow + 2f, midY, colRow - 4f, rowIndexPaint, Layout.Alignment.ALIGN_CENTER
                )
                drawRtlText(
                    target,
                    "${PersianFormat.toPersianDigits(tx.jalaliDate)}\n${PersianFormat.toPersianDigits(tx.timeText)}",
                    xDate + 2f, y + 3.5f, colDate - 4f, rowMutedPaint, Layout.Alignment.ALIGN_CENTER
                )
                target.save()
                target.translate(xTitle + 4f, midY)
                titleLayout.draw(target)
                target.restore()

                drawRtlText(
                    target,
                    "${tx.resolvedBucket().shortLabel}\n${tx.category}",
                    xCat + 3f, y + 3.5f, colCat - 6f, rowMutedPaint, Layout.Alignment.ALIGN_CENTER
                )
                drawRtlText(
                    target,
                    tx.resolvedPayment().persianLabel,
                    xPay + 2f, midY, colPay - 4f, rowMutedPaint, Layout.Alignment.ALIGN_CENTER
                )
                drawRtlText(
                    target,
                    "\u200E$sign${PersianFormat.formatNumber(tx.amount)}",
                    xAmount + 4f, midY, colAmount - 8f,
                    amountPaint,
                    Layout.Alignment.ALIGN_CENTER
                )

                strokePaint.color = COLOR_BORDER
                target.drawLine(MARGIN_X, y + rowHeight, PAGE_WIDTH - MARGIN_X, y + rowHeight, strokePaint)
                y += rowHeight
            }
        }

        page?.let { p ->
            canvas?.let { drawFooter(it, pageNumber) }
            doc.finishPage(p)
        }
        doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }
}
