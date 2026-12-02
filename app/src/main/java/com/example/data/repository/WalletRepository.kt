package com.example.data.repository

import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.LedgerEntryType
import com.example.data.model.PhoneConsentState
import com.example.data.model.PhoneExchange
import com.example.data.model.PricingConstants
import com.example.data.model.PrivateChat
import com.example.data.model.TopUpRequest
import com.example.data.model.TopUpStatus
import com.example.data.model.UserPrivateContact
import com.example.data.model.UserProfile
import com.example.data.model.WalletLedgerEntry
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
import java.util.UUID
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

data class UnlockChatResult(
  val chatId: String,
  val alreadyUnlocked: Boolean,
  val paidFeeSdg: Long,
  val commissionSdg: Long,
  val commissionExemptApplied: Boolean,
)

class WalletRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Wallet.")
  }

  fun observeWalletLedger(userId: String, limitCount: Long = 50L): Flow<List<WalletLedgerEntry>> =
    flow {
      val uid = requireUserId()
      val path = "wallet_ledger"
      emitAll(
        db.collection(path)
          .whereEqualTo("userId", userId)
          .limit(limitCount)
          .snapshots()
          .map { snapshot ->
            snapshot
              .toObjects(
                WalletLedgerEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
              .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
          }
          .catch { error ->
            logStreamErrorIfActive(error, uid, OperationType.LIST, path)
            throw error
          }
      )
    }

  fun observeTopUpRequests(userId: String, limitCount: Long = 30L): Flow<List<TopUpRequest>> =
    flow {
      val uid = requireUserId()
      val path = "topup_requests"
      emitAll(
        db.collection(path)
          .whereEqualTo("userId", userId)
          .limit(limitCount)
          .snapshots()
          .map { snapshot ->
            snapshot
              .toObjects(TopUpRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
          }
          .catch { error ->
            logStreamErrorIfActive(error, uid, OperationType.LIST, path)
            throw error
          }
      )
    }

  fun observePendingTopUpsForAdmin(limitCount: Long = 50L): Flow<List<TopUpRequest>> = flow {
    val uid = requireUserId()
    val path = "topup_requests"
    emitAll(
      db.collection(path)
        .whereEqualTo("status", TopUpStatus.PENDING.name)
        .limit(limitCount)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(TopUpRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observePrivateChat(chatId: String): Flow<PrivateChat?> = flow {
    val uid = requireUserId()
    val path = "private_chats/$chatId"
    emitAll(
      db.collection("private_chats")
        .document(chatId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              PrivateChat::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else null
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  fun observeOwnPrivateContact(userId: String): Flow<UserPrivateContact?> = flow {
    val uid = requireUserId()
    val path = "users/$userId/private/contact"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("private")
        .document("contact")
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              UserPrivateContact::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else null
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  fun observeOtherSharedPhone(chatId: String, otherUserId: String): Flow<PhoneExchange?> = flow {
    val uid = requireUserId()
    val path = "private_chats/$chatId/phone_exchange/$otherUserId"
    emitAll(
      db.collection("private_chats")
        .document(chatId)
        .collection("phone_exchange")
        .document(otherUserId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              PhoneExchange::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else null
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  suspend fun createPendingTopUpRequest(
    profile: UserProfile?,
    fallbackName: String,
    requestedAmountSdg: Long,
  ): Result<String> {
    val path = "topup_requests"
    return try {
      val uid = requireUserId()
      require(requestedAmountSdg in 100L..1_000_000L) {
        "مبلغ الشحن يجب أن يكون بين 100 و 1,000,000 ج.س"
      }
      val bwCode =
        profile?.bwUserCode?.takeIf { it.matches(Regex("^BW-[0-9]{6}$")) }
          ?: throw IllegalStateException("لم يكتمل إنشاء معرف BW-ID الخاص بك بعد.")
      val userName = (profile.displayName.ifBlank { fallbackName }).trim().take(60)
      val docRef = db.collection(path).document()
      docRef
        .set(
          mapOf(
            "userId" to uid,
            "bwUserCode" to bwCode,
            "userName" to userName,
            "requestedAmountSdg" to requestedAmountSdg,
            "channel" to "WHATSAPP",
            "whatsappNumber" to PricingConstants.ADMIN_WHATSAPP_DISPLAY,
            "status" to TopUpStatus.PENDING.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  /**
   * Calls the server Cloud Function `unlockPrivateChat` exclusively.
   * Never executes wallet deductions or fee/exemption math locally on the device.
   */
  suspend fun unlockPrivateChat(
    recipientId: String,
    recipientName: String,
    stationName: String,
    reportId: String?,
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): Result<UnlockChatResult> {
    return try {
      val uid = requireUserId()
      require(recipientId.isNotBlank() && recipientId != uid) { "لا يمكن مراسلة نفسك" }

      val payload =
        JSONObject()
          .put("recipientId", recipientId)
          .put("recipientName", recipientName.trim().take(60))
          .put("stationName", stationName.trim().take(80))
          .put("idempotencyKey", idempotencyKey)
      if (!reportId.isNullOrBlank()) {
        payload.put("reportId", reportId)
      }

      val resultJson = callCloudFunction("unlockPrivateChat", payload)
      Result.success(
        UnlockChatResult(
          chatId = resultJson.optString("chatId"),
          alreadyUnlocked = resultJson.optBoolean("alreadyUnlocked", false),
          paidFeeSdg = resultJson.optLong("paidFeeSdg", 0L),
          commissionSdg = resultJson.optLong("commissionSdg", 0L),
          commissionExemptApplied = resultJson.optBoolean("commissionExemptApplied", false),
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "unlockPrivateChat failed", e)
      Result.failure(e)
    }
  }

  suspend fun adminApproveTopUp(
    request: TopUpRequest,
    approvedAmountSdg: Long,
    adminNote: String,
  ): Result<Unit> {
    val path = "topup_requests/${request.id}"
    return try {
      val adminUid = requireUserId()
      require(approvedAmountSdg in 100L..1_000_000L) {
        "المبلغ المعتمد يجب أن يكون بين 100 و 1,000,000 ج.س"
      }
      val cleanNote = adminNote.trim().ifBlank { "شحن عبر واتساب" }.take(200)

      val fnPayload =
        JSONObject()
          .put("targetUserId", request.userId)
          .put("topupRequestId", request.id)
          .put("amountSdg", approvedAmountSdg)
          .put("adminNote", cleanNote)

      val fnSuccess =
        try {
          callCloudFunction("adminCreditWallet", fnPayload)
          true
        } catch (_: CloudFunctionNotDeployedException) {
          false
        }

      if (!fnSuccess) {
        // Admin-only verified atomic transaction fallback when Cloud Functions are not yet deployed
        val userRef = db.collection("users").document(request.userId)
        val reqRef = db.collection("topup_requests").document(request.id)
        val ledgerRef = db.collection("wallet_ledger").document()
        val batch = db.batch()
        batch.update(
          reqRef,
          mapOf(
            "status" to TopUpStatus.APPROVED.name,
            "approvedAmountSdg" to approvedAmountSdg,
            "adminNote" to cleanNote,
            "reviewedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.update(
          userRef,
          mapOf(
            "walletBalanceSdg" to FieldValue.increment(approvedAmountSdg),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.set(
          ledgerRef,
          mapOf(
            "userId" to request.userId,
            "topupRequestId" to request.id,
            "entryType" to LedgerEntryType.TOP_UP.name,
            "direction" to "CREDIT",
            "amountSdg" to approvedAmountSdg,
            "feeChargedSdg" to 0L,
            "commissionSdg" to 0L,
            "commissionExempt" to false,
            "note" to cleanNote,
            "createdBy" to adminUid,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun adminRejectTopUp(requestId: String, adminNote: String): Result<Unit> {
    val path = "topup_requests/$requestId"
    return try {
      val adminUid = requireUserId()
      val cleanNote = adminNote.trim().ifBlank { "لم يثبت الدفع" }.take(200)
      db.collection("topup_requests")
        .document(requestId)
        .update(
          mapOf(
            "status" to TopUpStatus.REJECTED.name,
            "approvedAmountSdg" to 0L,
            "adminNote" to cleanNote,
            "reviewedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp(),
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

  suspend fun adminCreditByBwCode(
    bwCodeInput: String,
    amountSdg: Long,
    adminNote: String,
  ): Result<String> {
    val path = "users"
    return try {
      val adminUid = requireUserId()
      val normalizedCode = bwCodeInput.trim().uppercase()
      require(normalizedCode.matches(Regex("^BW-[0-9]{6}$"))) {
        "صيغة المعرف يجب أن تكون مثل BW-123456"
      }
      require(amountSdg in 100L..1_000_000L) {
        "المبلغ يجب أن يكون بين 100 و 1,000,000 ج.س"
      }
      val snap = db.collection("users").whereEqualTo("bwUserCode", normalizedCode).limit(1).get().await()
      val userDoc = snap.documents.firstOrNull()
        ?: throw IllegalArgumentException("لا يوجد مستخدم بهذا المعرف: $normalizedCode")
      val targetUid = userDoc.id
      val targetName = userDoc.getString("displayName") ?: normalizedCode
      val cleanNote = adminNote.trim().ifBlank { "شحن يدوي من الإدارة" }.take(200)

      val fnPayload =
        JSONObject()
          .put("targetUserId", targetUid)
          .put("amountSdg", amountSdg)
          .put("adminNote", cleanNote)
      val fnSuccess =
        try {
          callCloudFunction("adminCreditWallet", fnPayload)
          true
        } catch (_: CloudFunctionNotDeployedException) {
          false
        }

      if (!fnSuccess) {
        val batch = db.batch()
        batch.update(
          db.collection("users").document(targetUid),
          mapOf(
            "walletBalanceSdg" to FieldValue.increment(amountSdg),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.set(
          db.collection("wallet_ledger").document(),
          mapOf(
            "userId" to targetUid,
            "entryType" to LedgerEntryType.TOP_UP.name,
            "direction" to "CREDIT",
            "amountSdg" to amountSdg,
            "feeChargedSdg" to 0L,
            "commissionSdg" to 0L,
            "commissionExempt" to false,
            "note" to cleanNote,
            "createdBy" to adminUid,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.commit().await()
      }
      Result.success("تمت إضافة $amountSdg ج.س إلى حساب $targetName ($normalizedCode)")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun respondPhoneShareConsent(
    chat: PrivateChat,
    consent: PhoneConsentState,
    myPhoneNumber: String?,
  ): Result<Unit> {
    val uid = requireUserId()
    val path = "private_chats/${chat.id}"
    return try {
      val cleanPhone = myPhoneNumber?.trim().orEmpty()
      if (consent == PhoneConsentState.APPROVED) {
        require(cleanPhone.length in 6..20) { "يرجى إدخال رقم هاتف صحيح من 6 إلى 20 رقماً" }
      }

      val nextConsentMap = chat.phoneShareConsent.toMutableMap()
      chat.participantIds.forEach { p ->
        if (!nextConsentMap.containsKey(p)) nextConsentMap[p] = PhoneConsentState.NONE.name
      }
      nextConsentMap[uid] = consent.name

      val chatUpdate =
        mutableMapOf<String, Any>(
          "phoneShareConsent" to nextConsentMap,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (consent == PhoneConsentState.APPROVED && chat.phoneRequestedBy.isNullOrBlank()) {
        chatUpdate["phoneRequestedBy"] = uid
      }

      // Step 1: update consent field on private_chats/{chatId} first so phone_exchange rule get() sees APPROVED
      db.collection("private_chats").document(chat.id).update(chatUpdate).await()

      val exchangeRef =
        db.collection("private_chats")
          .document(chat.id)
          .collection("phone_exchange")
          .document(uid)

      if (consent == PhoneConsentState.APPROVED) {
        exchangeRef
          .set(
            mapOf(
              "ownerUid" to uid,
              "participantIds" to chat.participantIds,
              "phoneNumber" to cleanPhone,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()

        db.collection("users")
          .document(uid)
          .collection("private")
          .document("contact")
          .set(
            mapOf(
              "userId" to uid,
              "phoneNumber" to cleanPhone,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        try {
          exchangeRef.delete().await()
        } catch (_: Exception) {
          // Document may not exist yet
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun callCloudFunction(name: String, data: JSONObject): JSONObject {
    val user =
      auth.currentUser
        ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")
    val idToken = user.getIdToken(false).await().token.orEmpty()
    val appCheckToken =
      try {
        FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
      } catch (_: Exception) {
        ""
      }
    val projectId = FirebaseApp.getInstance().options.projectId
    require(!projectId.isNullOrBlank()) { "معرّف مشروع Firebase غير متوفر." }

    val endpoint = "https://us-central1-$projectId.cloudfunctions.net/$name"
    return withContext(Dispatchers.IO) {
      val conn = (URL(endpoint).openConnection() as HttpURLConnection)
      try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        if (idToken.isNotBlank()) {
          conn.setRequestProperty("Authorization", "Bearer $idToken")
        }
        if (appCheckToken.isNotBlank()) {
          conn.setRequestProperty("X-Firebase-AppCheck", appCheckToken)
        }

        val body = JSONObject().put("data", data).toString()
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

        val status = conn.responseCode
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()

        if (status == HttpURLConnection.HTTP_NOT_FOUND) {
          throw CloudFunctionNotDeployedException(
            "خدمة الدفع والمحفظة على الخادم غير منشورة بعد في مشروع Firebase ($name)."
          )
        }
        if (status !in 200..299) {
          val errJson = runCatching { JSONObject(raw) }.getOrNull()
          val msg =
            errJson?.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
              ?: "تعذر إتمام العملية المالية على الخادم ($status)."
          throw IllegalStateException(msg)
        }
        val parsed = JSONObject(raw)
        parsed.optJSONObject("result") ?: parsed.optJSONObject("data") ?: JSONObject()
      } catch (e: CloudFunctionNotDeployedException) {
        throw e
      } catch (e: java.io.IOException) {
        throw CloudFunctionNotDeployedException(
          "تعذر الاتصال بخادم العمليات المالية ($name). تأكد من الإنترنت ونشر دوال Firebase."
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

  private class CloudFunctionNotDeployedException(message: String) : Exception(message)

  private companion object {
    const val TAG = "WalletRepository"
  }
}
