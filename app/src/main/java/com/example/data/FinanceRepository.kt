package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.JalaliCalendar
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

private const val REPO_TAG = "FinanceRepo"
private const val WRITE_ACK_GRACE_MS = 350L
private const val BATCH_ACK_GRACE_MS = 1_200L
private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
private val TIME_TEXT_REGEX = Regex("^[0-9]{2}:[0-9]{2}$")

enum class WriteSyncState {
    /** Confirmed by remote Firestore server within grace window. */
    SYNCED,
    /** Durably committed to local persistent cache & visible live; syncing to cloud in background. */
    QUEUED_LOCAL
}

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    private val settingsExistsByUser = ConcurrentHashMap<String, Boolean>()
    private val _asyncErrors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** Surfaces any delayed server-side rejection for writes that already returned locally. */
    val asyncErrors: SharedFlow<String> = _asyncErrors.asSharedFlow()

    companion object {
        fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            try {
                // Ensure unlimited local persistent cache so 300+ tx/month stay fast & safe offline.
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        }
                    )
                    .build()
                instance.firestoreSettings = settings
            } catch (e: IllegalStateException) {
                // Already initialized earlier in process lifecycle — safe to ignore.
                Log.d(REPO_TAG, "Firestore settings already locked: ${e.message}")
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "کاربر باید ابتدا با حساب گوگل وارد شود."
        }
        return uid
    }

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun commitmentsCol(uid: String) = userDocRef(uid).collection("commitments")
    private fun transactionsCol(uid: String) = userDocRef(uid).collection("transactions")

    fun observeSettings(userId: String): Flow<UserBudgetSettings?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDocRef(userId)
                .snapshots()
                .map { snapshot ->
                    settingsExistsByUser[userId] = snapshot.exists()
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserBudgetSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(error, userId, OperationType.GET, path)
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    fun observeCommitments(userId: String): Flow<List<MonthlyCommitment>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/commitments"
        emitAll(
            commitmentsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MonthlyCommitment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<MonthlyCommitment> { it.active }
                            .thenBy { it.dueDay }
                            .thenBy { it.title }
                    )
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/transactions"
        emitAll(
            transactionsCol(userId)
                .orderBy("epochMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinanceTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    private fun logListenerErrorIfStillSignedIn(
        error: Throwable,
        expectedUid: String,
        op: OperationType,
        path: String
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val exceptionToLog = fsError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    /**
     * Firestore writes commit immediately to the local persistent SQLite cache and trigger active
     * snapshot listeners right away, whereas `Task.await()` only completes after remote server ACK.
     * Wait briefly so fast server ACKs or immediate rule rejections resolve inline; if slow/offline,
     * unblock the UI immediately while attaching a failure listener for any delayed rejection.
     */
    private suspend fun awaitWriteOptimistically(
        task: Task<Void>,
        operation: OperationType,
        docPath: String,
        graceMs: Long = WRITE_ACK_GRACE_MS,
        onDelayedFailure: ((Exception) -> Boolean)? = null
    ): Result<WriteSyncState> {
        return try {
            val acked = withTimeoutOrNull(graceMs) {
                task.await()
                true
            }
            if (acked == true) {
                Result.success(WriteSyncState.SYNCED)
            } else {
                task.addOnFailureListener { err ->
                    val handled = onDelayedFailure?.invoke(err) == true
                    if (!handled) {
                        handleFirestoreError(err, operation, docPath)
                        _asyncErrors.tryEmit(toPersianFirestoreError(err))
                    }
                }
                Log.d(REPO_TAG, "Write queued locally (syncing in background): $operation $docPath")
                Result.success(WriteSyncState.QUEUED_LOCAL)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, operation, docPath)
            Result.failure(e)
        }
    }

    private suspend fun getCachedDocExists(
        ref: com.google.firebase.firestore.DocumentReference
    ): Boolean? = try {
        ref.get(Source.CACHE).await().exists()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Creates initial settings doc only if absent, never overwriting existing user data on upgrade. */
    suspend fun ensureSettingsDocument(displayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            docPath = ref.path
            if (settingsExistsByUser[uid] == true) return Result.success(Unit)
            val cachedExists = getCachedDocExists(ref)
            if (cachedExists == true) {
                settingsExistsByUser[uid] = true
                return Result.success(Unit)
            }
            val serverSnap = withTimeoutOrNull(2_000L) { ref.get().await() }
            if (serverSnap != null) {
                if (serverSnap.exists()) {
                    settingsExistsByUser[uid] = true
                    return Result.success(Unit)
                }
            } else if (cachedExists != null) {
                // Offline and no doc in cache yet; fall through to create optimistically below
            } else {
                // Wait for listener or first explicit settings save to avoid blind overwrite while offline
                return Result.success(Unit)
            }
            val safeName = displayName.trim().take(80)
            val payload = mapOf(
                "userId" to uid,
                "schemaVersion" to CURRENT_SCHEMA_VERSION,
                "displayName" to safeName,
                "shopName" to "",
                "currencyUnit" to CurrencyUnit.TOMAN.name,
                "monthlySavingsGoal" to 0L,
                "warningThresholdPercent" to 80,
                "deductShopFromIncome" to true,
                "carryOverEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            settingsExistsByUser[uid] = true
            awaitWriteOptimistically(ref.set(payload), OperationType.CREATE, docPath).map { }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        displayName: String,
        shopName: String,
        currencyUnit: CurrencyUnit,
        monthlySavingsGoal: Long,
        warningThresholdPercent: Int,
        deductShopFromIncome: Boolean,
        carryOverEnabled: Boolean
    ): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(monthlySavingsGoal in 0L..MAX_ALLOWED_AMOUNT) { "مبلغ هدف پس‌انداز معتبر نیست." }
            val safeThreshold = warningThresholdPercent.coerceIn(50, 100)
            val safeDisplay = displayName.trim().take(80)
            val safeShop = shopName.trim().take(80)
            val ref = userDocRef(uid)
            docPath = ref.path

            val updatePayload = mapOf(
                "schemaVersion" to CURRENT_SCHEMA_VERSION,
                "displayName" to safeDisplay,
                "shopName" to safeShop,
                "currencyUnit" to currencyUnit.name,
                "monthlySavingsGoal" to monthlySavingsGoal,
                "warningThresholdPercent" to safeThreshold,
                "deductShopFromIncome" to deductShopFromIncome,
                "carryOverEnabled" to carryOverEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val createPayload = updatePayload + mapOf(
                "userId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Resolve document existence from live listener/cache without blocking on slow network get()
            val exists = settingsExistsByUser[uid]
                ?: getCachedDocExists(ref)
                ?: withTimeoutOrNull(450L) { ref.get().await().exists() }
                ?: false

            if (exists) {
                val res = awaitWriteOptimistically(
                    task = ref.update(updatePayload),
                    operation = OperationType.UPDATE,
                    docPath = docPath,
                    onDelayedFailure = { err ->
                        val fsErr = err as? FirebaseFirestoreException
                        if (fsErr?.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            settingsExistsByUser[uid] = true
                            ref.set(createPayload).addOnFailureListener { retryErr ->
                                handleFirestoreError(retryErr, OperationType.CREATE, docPath)
                                _asyncErrors.tryEmit(toPersianFirestoreError(retryErr))
                            }
                            true
                        } else false
                    }
                )
                val failure = res.exceptionOrNull() as? FirebaseFirestoreException
                if (failure?.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    settingsExistsByUser[uid] = true
                    awaitWriteOptimistically(ref.set(createPayload), OperationType.CREATE, docPath)
                } else {
                    res
                }
            } else {
                settingsExistsByUser[uid] = true
                val res = awaitWriteOptimistically(
                    task = ref.set(createPayload),
                    operation = OperationType.CREATE,
                    docPath = docPath,
                    onDelayedFailure = { err ->
                        val fsErr = err as? FirebaseFirestoreException
                        if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            // Document already existed on server (createdAt immutability) — retry as partial update
                            ref.update(updatePayload).addOnFailureListener { retryErr ->
                                handleFirestoreError(retryErr, OperationType.UPDATE, docPath)
                                _asyncErrors.tryEmit(toPersianFirestoreError(retryErr))
                            }
                            true
                        } else false
                    }
                )
                val failure = res.exceptionOrNull() as? FirebaseFirestoreException
                if (failure?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    awaitWriteOptimistically(ref.update(updatePayload), OperationType.UPDATE, docPath)
                } else {
                    res
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCommitment(
        existingId: String?,
        title: String,
        kind: CommitmentKind,
        monthlyAmount: Long,
        dueDay: Int,
        active: Boolean,
        note: String?
    ): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/commitments"
        val isUpdate = !existingId.isNullOrBlank()
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "عنوان تعهد ماهانه را وارد کنید." }
            require(monthlyAmount in 1L..MAX_ALLOWED_AMOUNT) { "مبلغ تعهد باید بزرگ‌تر از صفر باشد." }
            val safeDueDay = dueDay.coerceIn(1, 31)
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }

            if (isUpdate) {
                val id = existingId!!
                require(VALID_ID_REGEX.matches(id)) { "شناسه تعهد نامعتبر است." }
                val ref = commitmentsCol(uid).document(id)
                docPath = ref.path
                val updates = mutableMapOf<String, Any?>(
                    "schemaVersion" to CURRENT_SCHEMA_VERSION,
                    "title" to cleanTitle,
                    "kind" to kind.name,
                    "monthlyAmount" to monthlyAmount,
                    "dueDay" to safeDueDay,
                    "active" to active,
                    "note" to (cleanNote ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                awaitWriteOptimistically(
                    task = ref.update(updates.filterValues { it != null }),
                    operation = OperationType.UPDATE,
                    docPath = docPath
                )
            } else {
                val ref = commitmentsCol(uid).document()
                docPath = ref.path
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("schemaVersion", CURRENT_SCHEMA_VERSION)
                    put("title", cleanTitle)
                    put("kind", kind.name)
                    put("monthlyAmount", monthlyAmount)
                    put("dueDay", safeDueDay)
                    put("active", active)
                    if (cleanNote != null) put("note", cleanNote)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                awaitWriteOptimistically(
                    task = ref.set(payload),
                    operation = OperationType.CREATE,
                    docPath = docPath
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCommitmentActive(commitmentId: String, active: Boolean): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/commitments/$commitmentId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(commitmentId)) { "شناسه نامعتبر است." }
            val ref = commitmentsCol(uid).document(commitmentId)
            docPath = ref.path
            awaitWriteOptimistically(
                task = ref.update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ),
                operation = OperationType.UPDATE,
                docPath = docPath
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCommitment(commitmentId: String): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/commitments/$commitmentId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(commitmentId)) { "شناسه نامعتبر است." }
            val ref = commitmentsCol(uid).document(commitmentId)
            docPath = ref.path
            awaitWriteOptimistically(
                task = ref.delete(),
                operation = OperationType.DELETE,
                docPath = docPath
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        bucket: FinanceBucket,
        category: String,
        title: String,
        amount: Long,
        paymentMethod: PaymentMethod,
        dateKey: String,
        timeText: String,
        quantityNote: String? = null,
        note: String? = null,
        commitmentId: String? = null
    ): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        val isUpdate = !existingId.isNullOrBlank()
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanCategory = category.trim().ifEmpty { bucket.shortLabel }.take(60)
            require(cleanTitle.isNotEmpty()) { "شرح تراکنش را وارد کنید." }
            require(amount in 1L..MAX_ALLOWED_AMOUNT) { "مبلغ تراکنش باید بزرگ‌تر از صفر باشد." }
            val safeDateKey = if (DATE_KEY_REGEX.matches(dateKey)) dateKey else JalaliCalendar.todayGregorianKey()
            val safeTime = if (TIME_TEXT_REGEX.matches(timeText)) timeText else JalaliCalendar.currentTimeText()
            val jalali = JalaliCalendar.dateKeyToJalali(safeDateKey)
            val epoch = JalaliCalendar.epochMillisFor(safeDateKey, safeTime)
            val cleanQty = quantityNote?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val cleanCommitId = commitmentId?.trim()?.takeIf { it.isNotEmpty() && VALID_ID_REGEX.matches(it) }

            if (isUpdate) {
                val id = existingId!!
                require(VALID_ID_REGEX.matches(id)) { "شناسه تراکنش نامعتبر است." }
                val ref = transactionsCol(uid).document(id)
                docPath = ref.path
                val updates = mapOf<String, Any>(
                    "schemaVersion" to CURRENT_SCHEMA_VERSION,
                    "type" to type.name,
                    "bucket" to bucket.name,
                    "category" to cleanCategory,
                    "title" to cleanTitle,
                    "amount" to amount,
                    "paymentMethod" to paymentMethod.name,
                    "dateKey" to safeDateKey,
                    "jalaliDate" to jalali.toAsciiSlash(),
                    "jalaliMonthKey" to jalali.toAsciiMonthKey(),
                    "timeText" to safeTime,
                    "epochMillis" to epoch,
                    "quantityNote" to (cleanQty ?: ""),
                    "note" to (cleanNote ?: ""),
                    "commitmentId" to (cleanCommitId ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                awaitWriteOptimistically(
                    task = ref.update(updates),
                    operation = OperationType.UPDATE,
                    docPath = docPath
                )
            } else {
                val ref = transactionsCol(uid).document()
                docPath = ref.path
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("schemaVersion", CURRENT_SCHEMA_VERSION)
                    put("type", type.name)
                    put("bucket", bucket.name)
                    put("category", cleanCategory)
                    put("title", cleanTitle)
                    put("amount", amount)
                    put("paymentMethod", paymentMethod.name)
                    put("dateKey", safeDateKey)
                    put("jalaliDate", jalali.toAsciiSlash())
                    put("jalaliMonthKey", jalali.toAsciiMonthKey())
                    put("timeText", safeTime)
                    put("epochMillis", epoch)
                    if (cleanQty != null) put("quantityNote", cleanQty)
                    if (cleanNote != null) put("note", cleanNote)
                    if (cleanCommitId != null) put("commitmentId", cleanCommitId)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                awaitWriteOptimistically(
                    task = ref.set(payload),
                    operation = OperationType.CREATE,
                    docPath = docPath
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(transactionId)) { "شناسه تراکنش نامعتبر است." }
            val ref = transactionsCol(uid).document(transactionId)
            docPath = ref.path
            awaitWriteOptimistically(
                task = ref.delete(),
                operation = OperationType.DELETE,
                docPath = docPath
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Restores a parsed JSON backup in safe atomic chunks (<= 400 ops/batch).
     * Skips already-existing IDs so restoring a backup never duplicates records or breaks createdAt immutability.
     */
    suspend fun restoreBackup(
        payload: BackupPayload,
        existingCommitmentIds: Set<String>,
        existingTransactionIds: Set<String>
    ): Result<RestoreStats> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            var importedCommitments = 0
            var importedTransactions = 0
            var skippedDuplicates = 0

            payload.settings?.let { s ->
                saveSettings(
                    displayName = s.displayName,
                    shopName = s.shopName,
                    currencyUnit = s.resolvedCurrency(),
                    monthlySavingsGoal = s.monthlySavingsGoal.coerceIn(0L, MAX_ALLOWED_AMOUNT),
                    warningThresholdPercent = s.warningThresholdPercent.coerceIn(50, 100),
                    deductShopFromIncome = s.deductShopFromIncome,
                    carryOverEnabled = s.carryOverEnabled
                ).getOrThrow()
            }

            val pendingOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            for (c in payload.commitments) {
                if (c.monthlyAmount !in 1L..MAX_ALLOWED_AMOUNT || c.title.isBlank()) continue
                val safeId = c.id.takeIf { it.isNotBlank() && VALID_ID_REGEX.matches(it) }
                if (safeId != null && safeId in existingCommitmentIds) {
                    skippedDuplicates++
                    continue
                }
                val ref = if (safeId != null) commitmentsCol(uid).document(safeId) else commitmentsCol(uid).document()
                val map = buildMap<String, Any> {
                    put("userId", uid)
                    put("schemaVersion", CURRENT_SCHEMA_VERSION)
                    put("title", c.title.trim().take(80))
                    put("kind", c.resolvedKind().name)
                    put("monthlyAmount", c.monthlyAmount)
                    put("dueDay", c.dueDay.coerceIn(1, 31))
                    put("active", c.active)
                    c.note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                pendingOps.add(ref to map)
                importedCommitments++
            }

            for (t in payload.transactions) {
                if (t.amount !in 1L..MAX_ALLOWED_AMOUNT || t.title.isBlank()) continue
                val safeId = t.id.takeIf { it.isNotBlank() && VALID_ID_REGEX.matches(it) }
                if (safeId != null && safeId in existingTransactionIds) {
                    skippedDuplicates++
                    continue
                }
                val safeDateKey = if (DATE_KEY_REGEX.matches(t.dateKey)) t.dateKey else JalaliCalendar.todayGregorianKey()
                val safeTime = if (TIME_TEXT_REGEX.matches(t.timeText)) t.timeText else "12:00"
                val jalali = JalaliCalendar.dateKeyToJalali(safeDateKey)
                val ref = if (safeId != null) transactionsCol(uid).document(safeId) else transactionsCol(uid).document()
                val map = buildMap<String, Any> {
                    put("userId", uid)
                    put("schemaVersion", CURRENT_SCHEMA_VERSION)
                    put("type", t.resolvedType().name)
                    put("bucket", t.resolvedBucket().name)
                    put("category", t.category.trim().ifEmpty { t.resolvedBucket().shortLabel }.take(60))
                    put("title", t.title.trim().take(120))
                    put("amount", t.amount)
                    put("paymentMethod", t.resolvedPayment().name)
                    put("dateKey", safeDateKey)
                    put("jalaliDate", jalali.toAsciiSlash())
                    put("jalaliMonthKey", jalali.toAsciiMonthKey())
                    put("timeText", safeTime)
                    put("epochMillis", t.epochMillis.coerceAtLeast(0L))
                    t.quantityNote?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { put("quantityNote", it) }
                    t.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
                    t.commitmentId?.trim()?.takeIf { it.isNotEmpty() && VALID_ID_REGEX.matches(it) }?.let { put("commitmentId", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                pendingOps.add(ref to map)
                importedTransactions++
            }

            // Firestore batch limit is 500; chunk safely at 400.
            for (chunk in pendingOps.chunked(400)) {
                val batch = db.batch()
                for ((ref, data) in chunk) {
                    docPath = ref.path
                    batch.set(ref, data)
                }
                awaitWriteOptimistically(
                    task = batch.commit(),
                    operation = OperationType.WRITE,
                    docPath = docPath,
                    graceMs = BATCH_ACK_GRACE_MS
                ).getOrThrow()
            }

            Result.success(
                RestoreStats(
                    importedCommitments = importedCommitments,
                    importedTransactions = importedTransactions,
                    skippedDuplicates = skippedDuplicates
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
