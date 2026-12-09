package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val CURRENT_SCHEMA_VERSION = 1
const val MAX_ALLOWED_AMOUNT = 100_000_000_000_000L

enum class CurrencyUnit(val persianLabel: String) {
    TOMAN("تومان"),
    RIAL("ریال");

    companion object {
        fun fromRaw(raw: String?): CurrencyUnit =
            entries.firstOrNull { it.name == raw } ?: TOMAN
    }
}

enum class TransactionType(val persianLabel: String) {
    EXPENSE("هزینه / خرید"),
    INCOME("درآمد روزانه"),
    SAVINGS_DEPOSIT("واریز پس‌انداز");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class FinanceBucket(val persianLabel: String, val shortLabel: String) {
    SHOP("مغازه و کار", "مغازه"),
    HOME("خانه و خانواده", "خانه"),
    LIFE("زندگی و شخصی", "زندگی"),
    FIXED_PAYMENT("پرداخت اجاره و قسط", "تعهدات"),
    SAVINGS("صندوق پس‌انداز", "پس‌انداز");

    companion object {
        fun fromRaw(raw: String?): FinanceBucket =
            entries.firstOrNull { it.name == raw } ?: LIFE
    }
}

enum class CommitmentKind(val persianLabel: String) {
    HOME_RENT("اجاره خانه"),
    SHOP_RENT("اجاره مغازه"),
    INSTALLMENT("قسط وام / چک"),
    UTILITY("قبوض و هزینه ثابت"),
    OTHER("سایر تعهدات ماهانه");

    companion object {
        fun fromRaw(raw: String?): CommitmentKind =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PaymentMethod(val persianLabel: String) {
    CARD("کارت بانکی"),
    CASH("نقدی"),
    TRANSFER("کارت‌به‌کارت");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CARD
    }
}

/**
 * Stored at /users/{userId}.
 * Forward-compatible via @IgnoreExtraProperties + default values + schemaVersion.
 */
@Keep
@IgnoreExtraProperties
data class UserBudgetSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val displayName: String = "",
    val shopName: String = "",
    val currencyUnit: String = CurrencyUnit.TOMAN.name,
    val monthlySavingsGoal: Long = 0L,
    val warningThresholdPercent: Int = 80,
    val deductShopFromIncome: Boolean = true,
    val carryOverEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCurrency(): CurrencyUnit = CurrencyUnit.fromRaw(currencyUnit)
}

/**
 * Stored at /users/{userId}/commitments/{commitmentId}.
 * Note: Boolean uses `active` (never `is`-prefixed) to keep CustomClassMapper and rules aligned.
 */
@Keep
@IgnoreExtraProperties
data class MonthlyCommitment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val title: String = "",
    val kind: String = CommitmentKind.OTHER.name,
    val monthlyAmount: Long = 0L,
    val dueDay: Int = 1,
    val active: Boolean = true,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedKind(): CommitmentKind = CommitmentKind.fromRaw(kind)
}

/**
 * Stored at /users/{userId}/transactions/{transactionId}.
 * All money fields are exact 64-bit Long integers (zero floating-point drift).
 */
@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val type: String = TransactionType.EXPENSE.name,
    val bucket: String = FinanceBucket.HOME.name,
    val category: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val paymentMethod: String = PaymentMethod.CARD.name,
    val dateKey: String = "",
    val jalaliDate: String = "",
    val jalaliMonthKey: String = "",
    val timeText: String = "00:00",
    val epochMillis: Long = 0L,
    val quantityNote: String? = null,
    val note: String? = null,
    val commitmentId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): TransactionType = TransactionType.fromRaw(type)
    fun resolvedBucket(): FinanceBucket = FinanceBucket.fromRaw(bucket)
    fun resolvedPayment(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
}

object CategoryPresets {
    fun categoriesFor(type: TransactionType, bucket: FinanceBucket): List<String> = when (type) {
        TransactionType.INCOME -> listOf(
            "فروش روزانه مغازه",
            "فروش کارتخوان",
            "فروش نقدی",
            "واریز مشتری / تسویه",
            "درآمد جانبی"
        )
        TransactionType.SAVINGS_DEPOSIT -> listOf(
            "پس‌انداز روزانه",
            "پس‌انداز اضطراری",
            "خرید طلا / سرمایه‌گذاری",
            "سپرده بانکی",
            "ذخیره خرید عمده"
        )
        TransactionType.EXPENSE -> when (bucket) {
            FinanceBucket.SHOP -> listOf(
                "خرید جنس و کالا",
                "باربری و پیک",
                "بسته‌بندی و ملزومات",
                "دستمزد شاگرد / همکار",
                "قبض و شارژ مغازه",
                "تعمیرات و تجهیزات",
                "سایر هزینه مغازه"
            )
            FinanceBucket.HOME -> listOf(
                "خواربار و سوپرمارکت",
                "نان، میوه و سبزی",
                "گوشت، مرغ و لبنیات",
                "قبض آب، برق و گاز",
                "شوینده و لوازم منزل",
                "اینترنت و تلفن",
                "سایر هزینه خانه"
            )
            FinanceBucket.LIFE -> listOf(
                "رفت‌وآمد و بنزین",
                "درمان و داروخانه",
                "رستوران و کافه",
                "پوشاک و آرایشگاه",
                "تفریح و سفر",
                "هدیه و کمک",
                "آموزش و فرزند",
                "سایر هزینه شخصی"
            )
            FinanceBucket.FIXED_PAYMENT -> listOf(
                "اجاره خانه",
                "اجاره مغازه",
                "قسط وام",
                "پاس کردن چک",
                "بیمه و مالیات",
                "سایر تعهدات"
            )
            FinanceBucket.SAVINGS -> listOf("پس‌انداز روزانه")
        }
    }
}
