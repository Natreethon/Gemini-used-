package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UsageRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("กรุณาเข้าสู่ระบบด้วย Google ก่อนเข้าถึงข้อมูล")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("บัญชีผู้ใช้เปลี่ยนแปลง กรุณาลองใหม่อีกครั้ง")
        }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeAccounts(userId: String): Flow<List<GeminiAccount>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            db.collection("users").document(uid).collection("accounts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        GeminiAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUsageLogs(userId: String): Flow<List<UsageLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/usage_logs"
        emitAll(
            db.collection("users").document(uid).collection("usage_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(2000)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        UsageLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAlertEvents(userId: String): Flow<List<QuotaAlertEvent>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/alert_events"
        emitAll(
            db.collection("users").document(uid).collection("alert_events")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        QuotaAlertEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileAndPrimaryAccount(
        userId: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val safeName = displayName.trim().ifBlank { "Google User" }.take(80)
        val safeEmail = email.trim().ifBlank { "user@google.com" }.take(160)
        var currentPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDocRef = db.collection("users").document(uid)
            val profileSnap = userDocRef.get().await()
            if (!profileSnap.exists()) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "currency" to "THB",
                    "thbRate" to 34.5,
                    "globalAlertsEnabled" to true,
                    "defaultAlertThreshold" to 80L,
                    "selectedWidgetAccountId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDocRef.set(profilePayload).await()
            }

            currentPath = "users/$uid/accounts"
            val accountsSnap = userDocRef.collection("accounts").limit(1).get().await()
            if (accountsSnap.isEmpty) {
                val primaryAccountRef = userDocRef.collection("accounts").document()
                currentPath = primaryAccountRef.path
                val primaryPayload = mapOf(
                    "userId" to uid,
                    "label" to "บัญชีหลัก ($safeName)".take(60),
                    "accountEmail" to safeEmail,
                    "providerType" to "GEMINI_API",
                    "planTier" to "PAY_AS_YOU_GO",
                    "dailyTokenLimit" to 1_000_000L,
                    "dailyRequestLimit" to 1_500L,
                    "monthlyBudgetUsd" to 25.0,
                    "alertThresholdPercent" to 80L,
                    "alertsEnabled" to true,
                    "accentColor" to "cyan",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                primaryAccountRef.set(primaryPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        currency: String? = null,
        thbRate: Double? = null,
        globalAlertsEnabled: Boolean? = null,
        defaultAlertThreshold: Long? = null,
        selectedWidgetAccountId: String? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            currency?.let {
                require(it in listOf("THB", "USD")) { "Invalid currency" }
                updates["currency"] = it
            }
            thbRate?.let {
                updates["thbRate"] = it.coerceIn(1.0, 100.0)
            }
            globalAlertsEnabled?.let { updates["globalAlertsEnabled"] = it }
            defaultAlertThreshold?.let {
                updates["defaultAlertThreshold"] = it.coerceIn(10L, 100L)
            }
            selectedWidgetAccountId?.let {
                updates["selectedWidgetAccountId"] = it.take(128)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAccount(
        userId: String,
        label: String,
        accountEmail: String,
        providerType: String,
        planTier: String,
        dailyTokenLimit: Long,
        dailyRequestLimit: Long,
        monthlyBudgetUsd: Double,
        alertThresholdPercent: Long,
        alertsEnabled: Boolean,
        accentColor: String
    ): Result<String> {
        var path = "users/$userId/accounts"
        return try {
            val uid = requireUserId(userId)
            val cleanLabel = label.trim().take(60)
            val cleanEmail = accountEmail.trim().take(160)
            require(cleanLabel.isNotEmpty()) { "กรุณาระบุชื่อบัญชี" }
            require(cleanEmail.length >= 3) { "กรุณาระบุอีเมลบัญชีให้ถูกต้อง" }

            val validProvider = providerType.takeIf {
                it in listOf("GEMINI_APP", "GEMINI_API", "VERTEX_AI")
            } ?: "GEMINI_API"
            val validPlan = planTier.takeIf {
                it in listOf("FREE", "PAY_AS_YOU_GO", "AI_PRO", "AI_ULTRA")
            } ?: "PAY_AS_YOU_GO"
            val validColor = accentColor.takeIf {
                it in listOf("cyan", "indigo", "emerald", "amber", "rose")
            } ?: "cyan"

            val docRef = db.collection("users").document(uid).collection("accounts").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "label" to cleanLabel,
                "accountEmail" to cleanEmail,
                "providerType" to validProvider,
                "planTier" to validPlan,
                "dailyTokenLimit" to dailyTokenLimit.coerceIn(1_000L, 1_000_000_000L),
                "dailyRequestLimit" to dailyRequestLimit.coerceIn(10L, 1_000_000L),
                "monthlyBudgetUsd" to monthlyBudgetUsd.coerceIn(0.0, 100_000.0),
                "alertThresholdPercent" to alertThresholdPercent.coerceIn(10L, 100L),
                "alertsEnabled" to alertsEnabled,
                "accentColor" to validColor,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccount(
        userId: String,
        accountId: String,
        label: String,
        accountEmail: String,
        providerType: String,
        planTier: String,
        dailyTokenLimit: Long,
        dailyRequestLimit: Long,
        monthlyBudgetUsd: Double,
        alertThresholdPercent: Long,
        alertsEnabled: Boolean,
        accentColor: String
    ): Result<Unit> {
        val path = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "Account ID is required" }
            val cleanLabel = label.trim().take(60)
            val cleanEmail = accountEmail.trim().take(160)
            require(cleanLabel.isNotEmpty()) { "กรุณาระบุชื่อบัญชี" }
            require(cleanEmail.length >= 3) { "กรุณาระบุอีเมลบัญชีให้ถูกต้อง" }

            val validProvider = providerType.takeIf {
                it in listOf("GEMINI_APP", "GEMINI_API", "VERTEX_AI")
            } ?: "GEMINI_API"
            val validPlan = planTier.takeIf {
                it in listOf("FREE", "PAY_AS_YOU_GO", "AI_PRO", "AI_ULTRA")
            } ?: "PAY_AS_YOU_GO"
            val validColor = accentColor.takeIf {
                it in listOf("cyan", "indigo", "emerald", "amber", "rose")
            } ?: "cyan"

            val updates = mapOf(
                "label" to cleanLabel,
                "accountEmail" to cleanEmail,
                "providerType" to validProvider,
                "planTier" to validPlan,
                "dailyTokenLimit" to dailyTokenLimit.coerceIn(1_000L, 1_000_000_000L),
                "dailyRequestLimit" to dailyRequestLimit.coerceIn(10L, 1_000_000L),
                "monthlyBudgetUsd" to monthlyBudgetUsd.coerceIn(0.0, 100_000.0),
                "alertThresholdPercent" to alertThresholdPercent.coerceIn(10L, 100L),
                "alertsEnabled" to alertsEnabled,
                "accentColor" to validColor,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("accounts").document(accountId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        val path = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "Account ID is required" }
            val userDoc = db.collection("users").document(uid)

            // Clean up orphaned usage_logs and alert_events belonging to this account
            val logsSnap = userDoc.collection("usage_logs")
                .whereEqualTo("accountId", accountId)
                .get()
                .await()
            val alertsSnap = userDoc.collection("alert_events")
                .whereEqualTo("accountId", accountId)
                .get()
                .await()

            val refsToDelete = logsSnap.documents.map { it.reference } +
                alertsSnap.documents.map { it.reference }
            refsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }

            userDoc.collection("accounts").document(accountId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordUsageLog(
        userId: String,
        accountId: String,
        accountLabel: String,
        modelName: String,
        sourceType: String,
        inputTokens: Long,
        outputTokens: Long,
        latencyMs: Long,
        dayKey: String = todayDayKey(),
        note: String? = null,
        totalTokens: Long? = null,
        planTier: String = "PAY_AS_YOU_GO"
    ): Result<String> {
        var path = "users/$userId/usage_logs"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "Account ID is required" }
            val safeInput = inputTokens.coerceIn(0L, 100_000_000L)
            val safeOutput = outputTokens.coerceIn(0L, 100_000_000L)
            val baseSum = (safeInput + safeOutput).coerceIn(0L, 200_000_000L)
            val safeTotal = (totalTokens ?: baseSum).coerceAtLeast(baseSum).coerceIn(0L, 200_000_000L)
            val thinkingTokens = (safeTotal - baseSum).coerceAtLeast(0L)
            val safeModel = modelName.trim().ifBlank { "gemini-4-hydrogen" }.take(80)
            val safeSource = sourceType.takeIf {
                it in listOf("LIVE_API", "CHAT_ADVISOR", "DEEP_THINKING", "MANUAL_LOG")
            } ?: "LIVE_API"
            val costUsd = GeminiModelCatalog.calculateCostUsd(
                modelId = safeModel,
                inputTokens = safeInput,
                outputTokens = safeOutput,
                thinkingTokens = thinkingTokens,
                planTier = planTier
            )
            val safeDayKey = if (dayKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) {
                dayKey
            } else {
                todayDayKey()
            }
            val cleanNote = note?.trim()?.take(240)?.ifBlank { null }

            val docRef = db.collection("users").document(uid).collection("usage_logs").document()
            path = docRef.path
            val rawMap: Map<String, Any?> = mapOf(
                "userId" to uid,
                "accountId" to accountId,
                "accountLabel" to accountLabel.trim().ifBlank { "Gemini Account" }.take(60),
                "modelName" to safeModel,
                "sourceType" to safeSource,
                "inputTokens" to safeInput,
                "outputTokens" to safeOutput,
                "totalTokens" to safeTotal,
                "costUsd" to costUsd,
                "latencyMs" to latencyMs.coerceIn(0L, 600_000L),
                "dayKey" to safeDayKey,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawMap.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUsageLog(userId: String, logId: String): Result<Unit> {
        val path = "users/$userId/usage_logs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "Log ID is required" }
            db.collection("users").document(uid)
                .collection("usage_logs").document(logId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAlertEvent(
        userId: String,
        accountId: String,
        accountLabel: String,
        severity: String,
        usagePercent: Long,
        message: String
    ): Result<String> {
        var path = "users/$userId/alert_events"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "Account ID is required" }
            val safeSeverity = severity.takeIf {
                it in listOf("WARNING", "CRITICAL", "BUDGET")
            } ?: "WARNING"
            val docRef = db.collection("users").document(uid).collection("alert_events").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "accountId" to accountId,
                "accountLabel" to accountLabel.trim().ifBlank { "Gemini Account" }.take(60),
                "severity" to safeSeverity,
                "usagePercent" to usagePercent.coerceIn(0L, 1000L),
                "message" to message.trim().ifBlank { "แจ้งเตือนโควตาการใช้งาน Gemini" }.take(240),
                "acknowledged" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAlert(userId: String, alertId: String): Result<Unit> {
        val path = "users/$userId/alert_events/$alertId"
        return try {
            val uid = requireUserId(userId)
            require(alertId.isNotBlank()) { "Alert ID is required" }
            db.collection("users").document(uid)
                .collection("alert_events").document(alertId)
                .update(
                    mapOf(
                        "acknowledged" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
