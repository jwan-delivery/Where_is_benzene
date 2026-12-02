package com.example.data.admin

import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAuditLog
import com.example.data.model.RecoveryRequest
import com.example.data.model.TopUpStatus
import com.example.data.model.UserProfile
import com.example.data.repository.BenzeneRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

class AdminGovernanceRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")
  }

  /**
   * Server-verified admin check: checks Firebase Auth Custom Claims (`admin == true`),
   * server `/admins/{uid}` allowlist, or verified bootstrapped admin email.
   * Never trusts any client-writable field on `/users/{uid}`.
   */
  suspend fun verifyIsAdmin(): Boolean {
    val user = auth.currentUser ?: return false
    if (
      user.isEmailVerified &&
        user.email.equals(BenzeneRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    ) {
      return true
    }
    val hasClaim =
      runCatching {
        val tokenResult = user.getIdToken(false).await()
        tokenResult.claims["admin"] == true
      }.getOrDefault(false)
    if (hasClaim) return true

    return try {
      db.collection("admins").document(user.uid).get().await().exists()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }
  }

  fun observeAllUsersForAdmin(limitCount: Long = 120L): Flow<List<UserProfile>> = flow {
    val uid = requireUserId()
    val path = "users"
    emitAll(
      db.collection(path)
        .limit(limitCount)
        .snapshots()
        .map { snap ->
          snap
            .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  fun observeAuditLogs(limitCount: Long = 60L): Flow<List<AdminAuditLog>> = flow {
    val uid = requireUserId()
    val path = "admin_audit_logs"
    emitAll(
      db.collection(path)
        .limit(limitCount)
        .snapshots()
        .map { snap ->
          snap
            .toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  suspend fun writeAuditLog(
    actionType: String,
    targetCollection: String,
    targetId: String,
    summaryAr: String,
    affectedData: String = "",
  ) {
    val user = auth.currentUser ?: return
    val path = "admin_audit_logs"
    runCatching {
      db.collection(path)
        .document()
        .set(
          mapOf(
            "adminUid" to user.uid,
            "adminName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "مدير النظام").take(60),
            "adminEmail" to (user.email.orEmpty()).take(100),
            "actionType" to actionType.take(50),
            "targetCollection" to targetCollection.take(50),
            "targetId" to targetId.take(128),
            "summaryAr" to summaryAr.take(200),
            "affectedData" to affectedData.take(240),
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    }.onFailure { err ->
      Log.w(TAG, "Audit log write failed", err)
    }
  }

  /**
   * Updates user account status (ACTIVE / UNDER_REVIEW / SUSPENDED) while strictly preserving
   * walletBalanceSdg and all wallet_ledger financial history.
   */
  suspend fun updateUserAccountStatus(
    targetUser: UserProfile,
    newStatus: AccountStatus,
    reason: String,
  ): Result<Unit> {
    val path = "users/${targetUser.id}"
    return try {
      requireUserId()
      val cleanReason = reason.trim().take(200)
      db.collection("users")
        .document(targetUser.id)
        .update(
          mapOf(
            "accountStatus" to newStatus.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      writeAuditLog(
        actionType = "USER_STATUS_${newStatus.name}",
        targetCollection = "users",
        targetId = targetUser.id,
        summaryAr = "تغيير حالة حساب ${targetUser.displayName} (${targetUser.bwUserCode}) إلى ${newStatus.labelAr}",
        affectedData = cleanReason.ifBlank { "السجلات المالية محفوظة بالكامل" },
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  fun observeRecoveryRequests(limitCount: Long = 80L): Flow<List<RecoveryRequest>> = flow {
    val uid = requireUserId()
    val path = "recovery_requests"
    emitAll(
      db.collection(path)
        .limit(limitCount)
        .snapshots()
        .map { snap ->
          snap
            .toObjects(RecoveryRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  suspend fun setUserBan(
    targetUser: UserProfile,
    isBanned: Boolean,
    reason: String,
  ): Result<Unit> {
    val path = "users/${targetUser.id}"
    return try {
      requireUserId()
      val cleanReason = reason.trim().take(240)
      val payload =
        JSONObject()
          .put("targetUserId", targetUser.id)
          .put("isBanned", isBanned)
          .put("banReason", cleanReason)
      try {
        callAdminFunction("adminSetUserBan", payload)
      } catch (fnError: Exception) {
        // If Cloud Functions are not yet deployed, apply rule-verified Firestore ban & session bump directly.
        if (fnError.message?.contains("غير منشورة") == true) {
          val nextVer = (targetUser.activeSessionVersion + 1L).coerceAtLeast(2L)
          db.collection("users")
            .document(targetUser.id)
            .update(
              mapOf(
                "isBanned" to isBanned,
                "banReason" to if (isBanned) cleanReason else "",
                "accountStatus" to if (isBanned) AccountStatus.SUSPENDED.name else AccountStatus.ACTIVE.name,
                "activeSessionVersion" to nextVer,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
          writeAuditLog(
            actionType = if (isBanned) "USER_BANNED" else "USER_UNBANNED",
            targetCollection = "users",
            targetId = targetUser.id,
            summaryAr =
              if (isBanned) "حظر حساب ${targetUser.displayName} (${targetUser.bwUserCode})"
              else "فك حظر حساب ${targetUser.displayName} (${targetUser.bwUserCode})",
            affectedData = cleanReason.ifBlank { "تم تحديث حالة الحظر وإبطال الجلسات" },
          )
        } else {
          throw fnError
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun issueTempRecoveryCode(targetUserId: String): Result<String> {
    return try {
      requireUserId()
      val payload = JSONObject().put("targetUserId", targetUserId)
      val res = callAdminFunction("adminIssueTempRecoveryCode", payload)
      val code = res.optString("tempRecoveryCode")
      require(code.isNotBlank()) { "لم يستجب الخادم بالرمز المؤقت." }
      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun resolveRecoveryRequest(
    requestId: String,
    newStatus: TopUpStatus,
    adminNote: String,
  ): Result<Unit> {
    val path = "recovery_requests/$requestId"
    return try {
      val uid = requireUserId()
      db.collection("recovery_requests")
        .document(requestId)
        .update(
          mapOf(
            "status" to newStatus.name,
            "adminNote" to adminNote.trim().take(240),
            "reviewedBy" to uid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      writeAuditLog(
        actionType = "RECOVERY_REQUEST_${newStatus.name}",
        targetCollection = "recovery_requests",
        targetId = requestId,
        summaryAr = "تحديث طلب استعادة حساب إلى ${newStatus.labelAr}",
        affectedData = adminNote.trim().take(200),
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun grantOrRevokeAdminClaim(
    targetUserId: String,
    targetUserName: String,
    grantAdmin: Boolean,
  ): Result<Unit> {
    return try {
      requireUserId()
      val payload =
        JSONObject()
          .put("targetUserId", targetUserId)
          .put("grantAdmin", grantAdmin)
      callAdminFunction("setAdminClaim", payload)
      writeAuditLog(
        actionType = if (grantAdmin) "ADMIN_CLAIM_GRANTED" else "ADMIN_CLAIM_REVOKED",
        targetCollection = "admins",
        targetId = targetUserId,
        summaryAr =
          if (grantAdmin) "منح صلاحية الإدارة (Custom Claim) لـ $targetUserName"
          else "سحب صلاحية الإدارة من $targetUserName",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private suspend fun callAdminFunction(name: String, data: JSONObject): JSONObject {
    val user = auth.currentUser ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")
    val idToken = user.getIdToken(false).await().token.orEmpty()
    val appCheckToken =
      runCatching { FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token }
        .getOrDefault("")
    val projectId = FirebaseApp.getInstance().options.projectId
    require(!projectId.isNullOrBlank()) { "معرّف مشروع Firebase غير متوفر." }

    val endpoint = "https://us-central1-$projectId.cloudfunctions.net/$name"
    return withContext(Dispatchers.IO) {
      val conn = URL(endpoint).openConnection() as HttpURLConnection
      try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        if (idToken.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $idToken")
        if (appCheckToken.isNotBlank()) conn.setRequestProperty("X-Firebase-AppCheck", appCheckToken)

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
          it.write(JSONObject().put("data", data).toString())
        }
        val status = conn.responseCode
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
        if (status == HttpURLConnection.HTTP_NOT_FOUND) {
          throw IllegalStateException(
            "دالة الصلاحيات على الخادم ($name) غير منشورة بعد عبر Firebase CLI."
          )
        }
        if (status !in 200..299) {
          val msg =
            runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }
              .getOrNull()
              ?.takeIf { it.isNotBlank() } ?: "فشل تحديث الصلاحية على الخادم ($status)"
          throw IllegalStateException(msg)
        }
        val parsed = JSONObject(raw)
        parsed.optJSONObject("result") ?: parsed.optJSONObject("data") ?: JSONObject()
      } catch (e: java.io.IOException) {
        throw IllegalStateException(
          "تعذر الاتصال بخادم دوال Firebase ($name). تأكد من الإنترنت ونشر الدوال."
        )
      } finally {
        conn.disconnect()
      }
    }
  }

  private fun logStreamErrorIfActive(
    error: Throwable,
    uid: String,
    operationType: OperationType,
    path: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }

  private companion object {
    const val TAG = "AdminGovernanceRepo"
  }
}
