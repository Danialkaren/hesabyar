package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun toPersianFirestoreError(error: Throwable): String {
    val fs = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val msg = fs?.message ?: error.message.orEmpty()
    return when (fs?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "دسترسی غیرمجاز به اطلاعات. لطفاً دوباره وارد حساب گوگل شوید."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "ارتباط با سرور موقتاً قطع است. تغییرات در حافظه دستگاه ذخیره می‌شود."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "سقف استفاده روزانه پایگاه داده تکمیل شده است. فردا دوباره بررسی کنید."
        FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
            "مقادیر واردشده معتبر نیست. لطفاً اطلاعات را بررسی کنید."
        else -> if (msg.isNotBlank()) "خطا در ذخیره‌سازی: $msg" else "خطای غیرمنتظره در ارتباط با سرور."
    }
}
