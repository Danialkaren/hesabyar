package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.CURRENT_SCHEMA_VERSION
import com.example.data.CurrencyUnit
import com.example.data.FinanceBucket
import com.example.data.FinanceTransaction
import com.example.data.MonthlyCommitment
import com.example.data.PdfReportGenerator
import com.example.data.PdfReportRequest
import com.example.data.UserBudgetSettings
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.theme.LocalFinanceColors
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class ReportRangePreset(val label: String) {
    DAILY("روزانه"),
    WEEKLY("هفتگی (۷ روز)"),
    MONTHLY("ماهانه"),
    CUSTOM("بازه دلخواه")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsBackupScreen(
    settings: UserBudgetSettings,
    userEmail: String?,
    commitments: List<MonthlyCommitment>,
    transactions: List<FinanceTransaction>,
    isSaving: Boolean,
    onSaveSettings: (
        displayName: String,
        shopName: String,
        currencyUnit: CurrencyUnit,
        monthlySavingsGoal: Long,
        warningThresholdPercent: Int,
        deductShopFromIncome: Boolean,
        carryOverEnabled: Boolean
    ) -> Unit,
    onBuildBackupJson: suspend () -> String?,
    onImportBackupJson: (String) -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val financeColors = LocalFinanceColors.current
    val todayKey = remember { JalaliCalendar.todayGregorianKey() }
    val todayJ = remember { JalaliCalendar.todayJalali() }

    // PDF range states
    var preset by remember { mutableStateOf(ReportRangePreset.MONTHLY) }
    var reportMonthYear by remember { mutableIntStateOf(todayJ.year) }
    var reportMonthNum by remember { mutableIntStateOf(todayJ.month) }
    var startDateKey by remember {
        mutableStateOf(JalaliCalendar.jalaliMonthRangeKeys(todayJ.year, todayJ.month).first)
    }
    var endDateKey by remember {
        mutableStateOf(JalaliCalendar.jalaliMonthRangeKeys(todayJ.year, todayJ.month).second)
    }
    var bucketFilter by remember { mutableStateOf<FinanceBucket?>(null) }
    var includeCommitments by remember { mutableStateOf(true) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val matchingCount = remember(transactions, startDateKey, endDateKey, bucketFilter) {
        transactions.count { tx ->
            tx.dateKey >= startDateKey && tx.dateKey <= endDateKey &&
                (bucketFilter == null || tx.resolvedBucket() == bucketFilter)
        }
    }

    fun currentPdfRequest(): PdfReportRequest {
        val label = when (preset) {
            ReportRangePreset.DAILY -> "گزارش روزانه"
            ReportRangePreset.WEEKLY -> "گزارش هفتگی"
            ReportRangePreset.MONTHLY -> "گزارش ماه ${JalaliCalendar.monthName(reportMonthNum)} ${PersianFormat.toPersianDigits(reportMonthYear)}"
            ReportRangePreset.CUSTOM -> "گزارش بازه تاریخ دلخواه"
        }
        val (s, e) = if (startDateKey <= endDateKey) startDateKey to endDateKey else endDateKey to startDateKey
        return PdfReportRequest(
            title = label,
            startDateKey = s,
            endDateKey = e,
            bucketFilter = bucketFilter,
            includeCommitments = includeCommitments
        )
    }

    // Zero-permission SAF PDF save launcher (Google Play compliant!)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExportingPdf = true
            val req = currentPdfRequest()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = PdfReportGenerator.generateBytes(
                        context = context,
                        request = req,
                        settings = settings,
                        commitments = commitments,
                        allTransactions = transactions
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("امکان نوشتن در مسیر انتخاب‌شده وجود ندارد.")
                }
            }
            isExportingPdf = false
            result.onSuccess {
                onNotify("فایل PDF با موفقیت در حافظه دستگاه ذخیره شد.")
            }.onFailure { err ->
                onNotify("خطا در ذخیره PDF: ${err.localizedMessage ?: "نامشخص"}")
            }
        }
    }

    // Zero-permission SAF JSON Backup save launcher (serialization + file I/O off main thread)
    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = runCatching {
                val json = onBuildBackupJson() ?: error("اطلاعاتی برای پشتیبان‌گیری آماده نیست.")
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("خطا در باز کردن فایل خروجی")
                }
            }
            res.onSuccess {
                onNotify("نسخه پشتیبان JSON با موفقیت ذخیره شد.")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onNotify("خطا در پشتیبان‌گیری: ${err.localizedMessage ?: "نامشخص"}")
            }
        }
    }

    // Zero-permission SAF JSON Backup restore launcher
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("فایل قابل خواندن نیست.")
                }
            }
            res.onSuccess { raw -> onImportBackupJson(raw) }
                .onFailure { err -> onNotify("خطا در خواندن فایل: ${err.localizedMessage ?: "نامشخص"}") }
        }
    }

    // Settings editable states synced with Firestore settings doc
    var displayName by remember(settings.displayName) { mutableStateOf(settings.displayName) }
    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var currencyUnit by remember(settings.currencyUnit) { mutableStateOf(settings.resolvedCurrency()) }
    var warningThreshold by remember(settings.warningThresholdPercent) {
        mutableFloatStateOf(settings.warningThresholdPercent.toFloat().coerceIn(50f, 100f))
    }
    var deductShopFromIncome by remember(settings.deductShopFromIncome) { mutableStateOf(settings.deductShopFromIncome) }
    var carryOverEnabled by remember(settings.carryOverEnabled) { mutableStateOf(settings.carryOverEnabled) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "گزارش PDF، حافظه و تنظیمات",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "دریافت PDF فارسی برای هر بازه تاریخی و پشتیبان‌گیری دائمی اطلاعات",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. PDF Export Section
            item(key = "pdf_card") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_export_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(financeColors.dangerContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = financeColors.danger)
                            }
                            Column {
                                Text(
                                    text = "خروجی گزارش PDF رسمی (A4)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "چندصفحه‌ای، فارسی راست‌به‌چپ با جدول دقیق و خلاصه مبالغ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Range Preset Chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (p in ReportRangePreset.entries) {
                                FilterChip(
                                    selected = preset == p,
                                    onClick = {
                                        preset = p
                                        when (p) {
                                            ReportRangePreset.DAILY -> {
                                                startDateKey = todayKey
                                                endDateKey = todayKey
                                            }
                                            ReportRangePreset.WEEKLY -> {
                                                startDateKey = JalaliCalendar.addDaysToDateKey(todayKey, -6)
                                                endDateKey = todayKey
                                            }
                                            ReportRangePreset.MONTHLY -> {
                                                val (s, e) = JalaliCalendar.jalaliMonthRangeKeys(reportMonthYear, reportMonthNum)
                                                startDateKey = s
                                                endDateKey = e
                                            }
                                            ReportRangePreset.CUSTOM -> Unit
                                        }
                                    },
                                    label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Month switcher for Monthly preset
                        if (preset == ReportRangePreset.MONTHLY) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    IconButton(onClick = {
                                        val (ny, nm) = JalaliCalendar.previousJalaliMonth(reportMonthYear, reportMonthNum)
                                        reportMonthYear = ny
                                        reportMonthNum = nm
                                        val (s, e) = JalaliCalendar.jalaliMonthRangeKeys(ny, nm)
                                        startDateKey = s
                                        endDateKey = e
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه قبل")
                                    }
                                    Text(
                                        text = "${JalaliCalendar.monthName(reportMonthNum)} ${PersianFormat.toPersianDigits(reportMonthYear)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = {
                                        val (ny, nm) = JalaliCalendar.nextJalaliMonth(reportMonthYear, reportMonthNum)
                                        reportMonthYear = ny
                                        reportMonthNum = nm
                                        val (s, e) = JalaliCalendar.jalaliMonthRangeKeys(ny, nm)
                                        startDateKey = s
                                        endDateKey = e
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه بعد")
                                    }
                                }
                            }
                        }

                        // Date pickers (always tappable so user can fine-tune any day/week/range!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pickingStartDate = true },
                                modifier = Modifier.weight(1f).testTag("pdf_start_date_btn"),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "از: ${JalaliCalendar.dateKeyToJalali(startDateKey).toPersianSlash()}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            OutlinedButton(
                                onClick = { pickingEndDate = true },
                                modifier = Modifier.weight(1f).testTag("pdf_end_date_btn"),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "تا: ${JalaliCalendar.dateKeyToJalali(endDateKey).toPersianSlash()}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        // Optional bucket filter
                        Text(
                            text = "فیلتر بخش (اختیاری):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = bucketFilter == null,
                                onClick = { bucketFilter = null },
                                label = { Text("همه بخش‌ها", style = MaterialTheme.typography.labelSmall) }
                            )
                            for (b in FinanceBucket.entries) {
                                FilterChip(
                                    selected = bucketFilter == b,
                                    onClick = { bucketFilter = b },
                                    label = { Text(b.shortLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("درج خلاصه تعهدات و پس‌انداز در PDF", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = includeCommitments, onCheckedChange = { includeCommitments = it })
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "تعداد تراکنش‌های این بازه: ${PersianFormat.toPersianDigits(matchingCount)} مورد",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val sJ = JalaliCalendar.dateKeyToJalali(startDateKey).toAsciiSlash().replace("/", "-")
                                    val eJ = JalaliCalendar.dateKeyToJalali(endDateKey).toAsciiSlash().replace("/", "-")
                                    savePdfLauncher.launch("hesabyar_${sJ}_to_${eJ}.pdf")
                                },
                                enabled = !isExportingPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("save_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isExportingPdf) {
                                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("ذخیره PDF", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isExportingPdf = true
                                        val req = currentPdfRequest()
                                        val sJ = JalaliCalendar.dateKeyToJalali(req.startDateKey).toAsciiSlash().replace("/", "-")
                                        val eJ = JalaliCalendar.dateKeyToJalali(req.endDateKey).toAsciiSlash().replace("/", "-")
                                        val fileRes = withContext(Dispatchers.IO) {
                                            runCatching {
                                                PdfReportGenerator.writeToCacheFile(
                                                    context = context,
                                                    fileName = "hesabyar_${sJ}_to_${eJ}.pdf",
                                                    request = req,
                                                    settings = settings,
                                                    commitments = commitments,
                                                    allTransactions = transactions
                                                )
                                            }
                                        }
                                        isExportingPdf = false
                                        fileRes.onSuccess { file ->
                                            val shareUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                                putExtra(Intent.EXTRA_SUBJECT, req.title)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "ارسال یا مشاهده PDF"))
                                        }.onFailure { err ->
                                            onNotify("خطا در آماده‌سازی PDF: ${err.localizedMessage ?: "نامشخص"}")
                                        }
                                    }
                                },
                                enabled = !isExportingPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("share_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ارسال / نمایش", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. Memory, Backup & Upgrade Safety Section
            item(key = "backup_card") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_storage_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(financeColors.incomeContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.CloudDone, contentDescription = null, tint = financeColors.income)
                            }
                            Column {
                                Text(
                                    text = "ذخیره حافظه و پشتیبان‌گیری",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "همگام‌سازی ابری + کش آفلاین نامحدود فعال است",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = financeColors.income
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InfoLine("کل تراکنش‌های ذخیره‌شده", "${PersianFormat.toPersianDigits(transactions.size)} مورد")
                                InfoLine("تعهدات ثابت ماهانه", "${PersianFormat.toPersianDigits(commitments.size)} مورد")
                                InfoLine("نسخه برنامه / ساختار داده", "${BuildConfig.VERSION_NAME} (Schema v$CURRENT_SCHEMA_VERSION)")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = financeColors.income,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "هنگام نصب نسخه‌های جدید، اطلاعات بدون پاک شدن یا بهم‌ریختگی حفظ می‌شوند.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val stamp = todayJ.toAsciiSlash().replace("/", "-")
                                    saveBackupLauncher.launch("hesabyar_backup_$stamp.json")
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_backup_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = financeColors.income)
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ذخیره بکاپ", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    openBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("import_backup_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("بازیابی بکاپ", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 3. Calculation Rules & Account Settings
            item(key = "settings_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "تنظیمات محاسبه و حساب کاربری",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = "حساب متصل گوگل: $userEmail",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = shopName,
                            onValueChange = { shopName = it.take(80) },
                            label = { Text("نام مغازه یا کسب‌وکار (درج در PDF)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_shop_name"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(80) },
                            label = { Text("نام شما") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("واحد پول نمایشی", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (u in CurrencyUnit.entries) {
                                    FilterChip(
                                        selected = currencyUnit == u,
                                        onClick = { currencyUnit = u },
                                        label = { Text(u.persianLabel) }
                                    )
                                }
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("آستانه هشدار مصرف روزانه", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = PersianFormat.formatPercent(warningThreshold.roundToInt()),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = financeColors.warning
                                )
                            }
                            Slider(
                                value = warningThreshold,
                                onValueChange = { warningThreshold = it },
                                valueRange = 50f..100f,
                                steps = 9
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("کسر خرید جنس مغازه از درآمد شب", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "سود خالص مغازه = فروش روزانه منهای خرید جنس",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = deductShopFromIncome, onCheckedChange = { deductShopFromIncome = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("نمایش تراز تجمعی ماه تا امروز", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "انتقال مازاد یا کسری روزهای قبل در کارت ماهانه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = carryOverEnabled, onCheckedChange = { carryOverEnabled = it })
                        }

                        Button(
                            onClick = {
                                onSaveSettings(
                                    displayName,
                                    shopName,
                                    currencyUnit,
                                    settings.monthlySavingsGoal,
                                    warningThreshold.roundToInt(),
                                    deductShopFromIncome,
                                    carryOverEnabled
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_save_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("ذخیره تنظیمات", fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = financeColors.hairline)

                        OutlinedButton(
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروج از حساب گوگل")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    if (pickingStartDate) {
        JalaliDatePickerDialog(
            title = "انتخاب تاریخ شروع گزارش PDF",
            initialDateKey = startDateKey,
            onDismiss = { pickingStartDate = false },
            onDateSelected = { picked ->
                startDateKey = picked
                preset = ReportRangePreset.CUSTOM
                pickingStartDate = false
            }
        )
    }

    if (pickingEndDate) {
        JalaliDatePickerDialog(
            title = "انتخاب تاریخ پایان گزارش PDF",
            initialDateKey = endDateKey,
            onDismiss = { pickingEndDate = false },
            onDateSelected = { picked ->
                endDateKey = picked
                preset = ReportRangePreset.CUSTOM
                pickingEndDate = false
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("خروج از حساب") },
            text = { Text("اطلاعات شما در فضای ابری گوگل محفوظ می‌ماند و با ورود مجدد دوباره نمایش داده می‌شود. خارج می‌شوید؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("خروج")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}
