package com.example.data

import com.example.util.JalaliCalendar
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val backupVersion: Int,
    val exportedAtJalali: String,
    val exportedAtEpoch: Long,
    val settings: UserBudgetSettings?,
    val commitments: List<MonthlyCommitment>,
    val transactions: List<FinanceTransaction>
)

data class RestoreStats(
    val importedCommitments: Int,
    val importedTransactions: Int,
    val skippedDuplicates: Int
)

/**
 * Forward-compatible JSON backup/restore codec.
 * Preserves document IDs and schema versions so installing a newer app version or switching
 * devices restores records cleanly with zero duplication or corruption.
 */
object BackupManager {

    private const val FORMAT_ID = "hesabyar_backup"

    fun encodeToJson(
        settings: UserBudgetSettings,
        commitments: List<MonthlyCommitment>,
        transactions: List<FinanceTransaction>
    ): String {
        val root = JSONObject().apply {
            put("format", FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAtEpoch", System.currentTimeMillis())
            put("exportedAtJalali", JalaliCalendar.todayJalali().toAsciiSlash())
            put("exportedTime", JalaliCalendar.currentTimeText())
            put("settings", JSONObject().apply {
                put("displayName", settings.displayName)
                put("shopName", settings.shopName)
                put("currencyUnit", settings.resolvedCurrency().name)
                put("monthlySavingsGoal", settings.monthlySavingsGoal)
                put("warningThresholdPercent", settings.warningThresholdPercent)
                put("deductShopFromIncome", settings.deductShopFromIncome)
                put("carryOverEnabled", settings.carryOverEnabled)
            })
            put("commitments", JSONArray().apply {
                for (c in commitments) {
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("kind", c.resolvedKind().name)
                        put("monthlyAmount", c.monthlyAmount)
                        put("dueDay", c.dueDay)
                        put("active", c.active)
                        if (!c.note.isNullOrBlank()) put("note", c.note)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                for (t in transactions) {
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("type", t.resolvedType().name)
                        put("bucket", t.resolvedBucket().name)
                        put("category", t.category)
                        put("title", t.title)
                        put("amount", t.amount)
                        put("paymentMethod", t.resolvedPayment().name)
                        put("dateKey", t.dateKey)
                        put("jalaliDate", t.jalaliDate)
                        put("jalaliMonthKey", t.jalaliMonthKey)
                        put("timeText", t.timeText)
                        put("epochMillis", t.epochMillis)
                        if (!t.quantityNote.isNullOrBlank()) put("quantityNote", t.quantityNote)
                        if (!t.note.isNullOrBlank()) put("note", t.note)
                        if (!t.commitmentId.isNullOrBlank()) put("commitmentId", t.commitmentId)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val format = root.optString("format", "")
        require(format == FORMAT_ID) {
            "فایل انتخاب‌شده نسخه پشتیبان معتبر برنامه حساب‌یار نیست."
        }
        val version = root.optInt("schemaVersion", 1)
        require(version in 1..100) {
            "نسخه فایل پشتیبان پشتیبانی نمی‌شود."
        }

        val settingsObj = root.optJSONObject("settings")
        val settings = settingsObj?.let { s ->
            UserBudgetSettings(
                schemaVersion = version,
                displayName = s.optString("displayName", ""),
                shopName = s.optString("shopName", ""),
                currencyUnit = CurrencyUnit.fromRaw(s.optString("currencyUnit", "TOMAN")).name,
                monthlySavingsGoal = s.optLong("monthlySavingsGoal", 0L).coerceIn(0L, MAX_ALLOWED_AMOUNT),
                warningThresholdPercent = s.optInt("warningThresholdPercent", 80).coerceIn(50, 100),
                deductShopFromIncome = s.optBoolean("deductShopFromIncome", true),
                carryOverEnabled = s.optBoolean("carryOverEnabled", true)
            )
        }

        val commitmentsArr = root.optJSONArray("commitments") ?: JSONArray()
        val commitments = buildList {
            for (i in 0 until commitmentsArr.length()) {
                val o = commitmentsArr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim()
                val amount = o.optLong("monthlyAmount", 0L)
                if (title.isEmpty() || amount <= 0L) continue
                add(
                    MonthlyCommitment(
                        id = o.optString("id", ""),
                        schemaVersion = version,
                        title = title.take(80),
                        kind = CommitmentKind.fromRaw(o.optString("kind", "OTHER")).name,
                        monthlyAmount = amount.coerceAtMost(MAX_ALLOWED_AMOUNT),
                        dueDay = o.optInt("dueDay", 1).coerceIn(1, 31),
                        active = o.optBoolean("active", true),
                        note = o.optString("note", "").takeIf { it.isNotBlank() }?.take(240)
                    )
                )
            }
        }

        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        val transactions = buildList {
            for (i in 0 until txArr.length()) {
                val o = txArr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim()
                val amount = o.optLong("amount", 0L)
                if (title.isEmpty() || amount <= 0L) continue
                val dateKey = o.optString("dateKey", JalaliCalendar.todayGregorianKey())
                val jalali = JalaliCalendar.dateKeyToJalali(dateKey)
                val timeText = o.optString("timeText", "12:00")
                add(
                    FinanceTransaction(
                        id = o.optString("id", ""),
                        schemaVersion = version,
                        type = TransactionType.fromRaw(o.optString("type", "EXPENSE")).name,
                        bucket = FinanceBucket.fromRaw(o.optString("bucket", "LIFE")).name,
                        category = o.optString("category", "").take(60),
                        title = title.take(120),
                        amount = amount.coerceAtMost(MAX_ALLOWED_AMOUNT),
                        paymentMethod = PaymentMethod.fromRaw(o.optString("paymentMethod", "CARD")).name,
                        dateKey = dateKey,
                        jalaliDate = o.optString("jalaliDate", jalali.toAsciiSlash()),
                        jalaliMonthKey = o.optString("jalaliMonthKey", jalali.toAsciiMonthKey()),
                        timeText = timeText,
                        epochMillis = o.optLong("epochMillis", JalaliCalendar.epochMillisFor(dateKey, timeText)),
                        quantityNote = o.optString("quantityNote", "").takeIf { it.isNotBlank() }?.take(60),
                        note = o.optString("note", "").takeIf { it.isNotBlank() }?.take(300),
                        commitmentId = o.optString("commitmentId", "").takeIf { it.isNotBlank() }?.take(128)
                    )
                )
            }
        }

        BackupPayload(
            backupVersion = version,
            exportedAtJalali = root.optString("exportedAtJalali", ""),
            exportedAtEpoch = root.optLong("exportedAtEpoch", 0L),
            settings = settings,
            commitments = commitments,
            transactions = transactions
        )
    }
}
