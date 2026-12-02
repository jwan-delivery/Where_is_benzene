package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AbuseCategory
import com.example.data.model.AccountStatus
import com.example.data.model.AppConfig
import com.example.data.model.City
import com.example.data.model.FuelReport
import com.example.data.model.ModerationStatus
import com.example.data.model.PricingConstants
import com.example.data.model.PrivateChat
import com.example.data.model.PrivateMessage
import com.example.data.model.ReportFlag
import com.example.data.model.Station
import com.example.data.model.StationMessage
import com.example.data.model.UserActivity
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BenzeneRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun generateBwUserCode(uid: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
    val value =
      ((digest[0].toInt() and 0xFF) shl 16) or
        ((digest[1].toInt() and 0xFF) shl 8) or
        (digest[2].toInt() and 0xFF)
    val sixDigits = 100_000 + (value % 900_000)
    return "BW-$sixDigits"
  }

  suspend fun checkIsAdmin(userId: String, email: String?, emailVerified: Boolean): Boolean {
    if (userId.isBlank()) return false
    if (emailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
      return true
    }
    val hasClaim =
      runCatching {
        auth.currentUser?.getIdToken(false)?.await()?.claims?.get("admin") == true
      }.getOrDefault(false)
    if (hasClaim) return true
    return try {
      db.collection("admins").document(userId).get().await().exists()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }
  }

  fun observeAppConfig(): Flow<AppConfig> = flow {
    val uid = requireUserId()
    val path = "app_config/settings"
    emitAll(
      db.collection("app_config")
        .document("settings")
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: AppConfig()
          } else {
            AppConfig()
          }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  fun observeCities(includeInactive: Boolean): Flow<List<City>> = flow {
    val uid = requireUserId()
    val path = "cities"
    val query =
      if (includeInactive) db.collection(path) else db.collection(path).whereEqualTo("active", true)
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(City::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.nameAr }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeStations(cityId: String, includeInactive: Boolean): Flow<List<Station>> = flow {
    val uid = requireUserId()
    val path = "stations"
    if (cityId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val query =
      if (includeInactive) db.collection(path).whereEqualTo("cityId", cityId)
      else db.collection(path).whereEqualTo("cityId", cityId).whereEqualTo("active", true)
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(Station::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.lastReportAt ?: it.updatedAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeStation(stationId: String): Flow<Station?> = flow {
    val uid = requireUserId()
    val path = "stations/$stationId"
    emitAll(
      db.collection("stations")
        .document(stationId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(Station::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else null
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  fun observeHomeReports(
    cityId: String,
    includeHiddenForAdmin: Boolean,
    limitCount: Long,
  ): Flow<List<FuelReport>> = flow {
    val uid = requireUserId()
    val path = "reports"
    if (cityId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val query =
      if (includeHiddenForAdmin) {
        db.collection(path).whereEqualTo("cityId", cityId).limit(limitCount)
      } else {
        db.collection(path).whereEqualTo("cityId", cityId).whereEqualTo("visible", true).limit(limitCount)
      }
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(FuelReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeStationReports(
    stationId: String,
    includeHiddenForAdmin: Boolean,
    limitCount: Long = 50L,
  ): Flow<List<FuelReport>> = flow {
    val uid = requireUserId()
    val path = "reports"
    val query =
      if (includeHiddenForAdmin) {
        db.collection(path).whereEqualTo("stationId", stationId).limit(limitCount)
      } else {
        db.collection(path)
          .whereEqualTo("stationId", stationId)
          .whereEqualTo("visible", true)
          .limit(limitCount)
      }
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(FuelReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeStationMessages(stationId: String, limitCount: Long = 60L): Flow<List<StationMessage>> =
    flow {
      val uid = requireUserId()
      val path = "stations/$stationId/messages"
      emitAll(
        db.collection("stations")
          .document(stationId)
          .collection("messages")
          .whereEqualTo("visible", true)
          .limit(limitCount)
          .snapshots()
          .map { snapshot ->
            snapshot
              .toObjects(StationMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedBy { it.createdAt ?: Timestamp(0, 0) }
          }
          .catch { error ->
            logStreamErrorIfActive(error, uid, OperationType.LIST, path)
            throw error
          }
      )
    }

  fun observePrivateChats(userId: String): Flow<List<PrivateChat>> = flow {
    val uid = requireUserId()
    val path = "private_chats"
    emitAll(
      db.collection(path)
        .whereArrayContains("participantIds", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(PrivateChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observePrivateMessages(chatId: String, userId: String): Flow<List<PrivateMessage>> = flow {
    val uid = requireUserId()
    val path = "private_chats/$chatId/messages"
    emitAll(
      db.collection("private_chats")
        .document(chatId)
        .collection("messages")
        .whereArrayContains("participantIds", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(PrivateMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else null
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  fun observeUserActivity(userId: String, limitCount: Long = 30L): Flow<List<UserActivity>> = flow {
    val uid = requireUserId()
    val path = "users/$userId/activity"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("activity")
        .limit(limitCount)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(UserActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observePendingFlags(): Flow<List<ReportFlag>> = flow {
    val uid = requireUserId()
    val path = "report_flags"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(ReportFlag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    photoUrl: String?,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch." }
      val docRef = db.collection("users").document(uid)
      val snap = docRef.get().await()
      val safeName = displayName.trim().ifBlank { "مواطن" }.take(60)
      val safePhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500 }
      val isGoogleProvider =
        auth.currentUser?.providerData?.any { it.providerId == "google.com" } == true

      if (!snap.exists()) {
        val payload =
          mutableMapOf<String, Any>(
            "userId" to uid,
            "bwUserCode" to generateBwUserCode(uid),
            "displayName" to safeName,
            "walletBalanceSdg" to 0L,
            "accountStatus" to "ACTIVE",
            "isBanned" to false,
            "activeSessionVersion" to 1L,
            "googleLinked" to isGoogleProvider,
            "alertsEnabled" to true,
            "lowDataMode" to true,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (safePhoto != null) {
          payload["photoUrl"] = safePhoto
        }
        docRef.set(payload).await()
      } else {
        val updates =
          mutableMapOf<String, Any>(
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        val existingName = snap.getString("displayName").orEmpty()
        if (existingName.isBlank() && safeName.isNotBlank()) {
          updates["displayName"] = safeName
        }
        if (isGoogleProvider && snap.getBoolean("googleLinked") != true) {
          updates["googleLinked"] = true
        }
        if (safePhoto != null && snap.getString("photoUrl").isNullOrBlank()) {
          updates["photoUrl"] = safePhoto
        }
        docRef.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateMyProfile(
    userId: String,
    displayName: String,
    vehicleType: String,
    googleLinked: Boolean? = null,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch." }
      val cleanName = displayName.trim().take(60)
      val cleanVehicle = vehicleType.trim().take(60)
      require(cleanName.length >= 2) { "الاسم يجب أن يكون حرفين على الأقل." }
      require(cleanVehicle.length >= 2) { "يرجى اختيار نوع المركبة." }

      val updates =
        mutableMapOf<String, Any>(
          "displayName" to cleanName,
          "vehicleType" to cleanVehicle,
          "lastActiveAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (googleLinked != null) {
        updates["googleLinked"] = googleLinked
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

  suspend fun updateUserPreferences(
    userId: String,
    selectedCityId: String?,
    alertsEnabled: Boolean,
    lowDataMode: Boolean,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch." }
      val updates =
        mutableMapOf<String, Any>(
          "alertsEnabled" to alertsEnabled,
          "lowDataMode" to lowDataMode,
          "lastActiveAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (!selectedCityId.isNullOrBlank()) {
        updates["selectedCityId"] = selectedCityId.take(128)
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

  suspend fun publishReport(
    station: Station,
    queueStatusLabel: String,
    profile: UserProfile?,
    fallbackName: String,
    fallbackPhotoUrl: String?,
    fuelAvailable: Boolean = true,
  ): Result<Unit> {
    val stationId = station.id
    val path = "reports"
    return try {
      val uid = requireUserId()
      check(profile?.isBlockedFromCommunity() != true) {
        "حسابك مقيد أو محظور حالياً من نشر التقارير. يمكنك التواصل مع الإدارة للمراجعة."
      }
      require(stationId.isNotBlank()) { "يرجى اختيار الطرمبة" }
      val cleanQueue =
        if (fuelAvailable) queueStatusLabel.trim().take(60)
        else "نفد البنزين / مقطوع"
      require(cleanQueue.isNotEmpty()) { "يرجى اختيار حالة الصف" }

      val authorName = (profile?.displayName ?: fallbackName).trim().ifBlank { "مواطن" }.take(60)
      val bwCode =
        profile?.bwUserCode?.takeIf { it.matches(Regex("^BW-[0-9]{6}$")) }
          ?: generateBwUserCode(uid)
      val photo = (profile?.photoUrl ?: fallbackPhotoUrl)?.trim()?.takeIf { it.isNotBlank() && it.length <= 500 }

      val reportRef = db.collection("reports").document()
      val stationRef = db.collection("stations").document(stationId)
      val chatMsgRef = stationRef.collection("messages").document()
      val activityRef = db.collection("users").document(uid).collection("activity").document()

      val reportPayload =
        mutableMapOf<String, Any>(
          "stationId" to stationId,
          "stationName" to station.name.take(80),
          "cityId" to station.cityId,
          "userId" to uid,
          "authorName" to authorName,
          "authorBwId" to bwCode,
          "queueStatusLabel" to cleanQueue,
          "fuelAvailable" to fuelAvailable,
          "moderationStatus" to ModerationStatus.UNVERIFIED.name,
          "flagsCount" to 0L,
          "confirmationsCount" to 0L,
          "outOfFuelCount" to 0L,
          "visible" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (photo != null) {
        reportPayload["authorPhotoUrl"] = photo
      }

      val stationUpdates =
        mapOf(
          "lastFuelAvailable" to fuelAvailable,
          "lastQueueStatusLabel" to cleanQueue,
          "lastReporterId" to uid,
          "lastReporterName" to authorName,
          "lastReportAt" to FieldValue.serverTimestamp(),
          "reportsCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      val statusPrefix = if (fuelAvailable) "تقرير توفر بنزين" else "تنبيه نفاد بنزين"
      val chatEventPayload =
        mapOf(
          "stationId" to stationId,
          "stationName" to station.name.take(80),
          "userId" to uid,
          "senderName" to authorName,
          "senderBwId" to bwCode,
          "text" to "$statusPrefix: ${station.name} • $cleanQueue • $authorName",
          "messageType" to "REPORT_EVENT",
          "queueStatusLabel" to cleanQueue,
          "visible" to true,
          "createdAt" to FieldValue.serverTimestamp(),
        )

      val activityPayload =
        mapOf(
          "userId" to uid,
          "actionType" to if (fuelAvailable) "REPORT_PUBLISHED" else "OUT_OF_FUEL_REPORTED",
          "title" to if (fuelAvailable) "نشر تقرير توفر بنزين" else "إبلاغ عن نفاد البنزين",
          "detail" to "${station.name} • $cleanQueue",
          "createdAt" to FieldValue.serverTimestamp(),
        )

      val batch = db.batch()
      batch.set(reportRef, reportPayload)
      batch.update(stationRef, stationUpdates)
      batch.set(chatMsgRef, chatEventPayload)
      batch.set(activityRef, activityPayload)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun confirmReportStatus(
    report: FuelReport,
    stillAvailable: Boolean,
    profile: UserProfile?,
  ): Result<Unit> {
    val path = "reports/${report.id}"
    return try {
      val uid = requireUserId()
      check(profile?.isBlockedFromCommunity() != true) {
        "حسابك مقيد حالياً من التفاعل مع التقارير."
      }
      val fieldName = if (stillAvailable) "confirmationsCount" else "outOfFuelCount"
      val reportRef = db.collection("reports").document(report.id)
      val activityRef = db.collection("users").document(uid).collection("activity").document()

      val batch = db.batch()
      batch.update(
        reportRef,
        mapOf(
          fieldName to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        activityRef,
        mapOf(
          "userId" to uid,
          "actionType" to if (stillAvailable) "REPORT_CONFIRMED" else "REPORT_OUT_OF_FUEL",
          "title" to if (stillAvailable) "تأكيد توفر البنزين" else "إبلاغ عن انتهاء البنزين",
          "detail" to report.stationName,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun flagReport(
    report: FuelReport,
    category: AbuseCategory,
    reason: String,
    reporterName: String,
  ): Result<Unit> {
    val path = "report_flags"
    return try {
      val uid = requireUserId()
      val cleanReason = reason.trim().take(240)
      require(cleanReason.length >= 2) { "يرجى كتابة سبب البلاغ" }

      val flagRef = db.collection("report_flags").document()
      val reportRef = db.collection("reports").document(report.id)
      val activityRef = db.collection("users").document(uid).collection("activity").document()

      val batch = db.batch()
      batch.set(
        flagRef,
        mapOf(
          "reportId" to report.id,
          "stationId" to report.stationId,
          "reporterId" to uid,
          "reporterName" to reporterName.trim().ifBlank { "مواطن" }.take(60),
          "category" to category.name,
          "reason" to cleanReason,
          "status" to "PENDING",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.update(
        reportRef,
        mapOf(
          "flagsCount" to FieldValue.increment(1L),
          "moderationStatus" to ModerationStatus.FLAGGED.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        activityRef,
        mapOf(
          "userId" to uid,
          "actionType" to "FLAG_SUBMITTED",
          "title" to "بلاغ (${category.labelAr})",
          "detail" to "${report.stationName} • $cleanReason",
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun sendStationMessage(
    stationId: String,
    text: String,
    profile: UserProfile?,
    fallbackName: String,
  ): Result<Unit> {
    val path = "stations/$stationId/messages"
    return try {
      val uid = requireUserId()
      check(profile?.accountStatusEnum != AccountStatus.SUSPENDED) {
        "حسابك موقوف حالياً من المشاركة في المحادثات."
      }
      val cleanText = text.trim().take(500)
      require(cleanText.isNotEmpty()) { "يرجى كتابة رسالة" }
      val senderName = (profile?.displayName ?: fallbackName).trim().ifBlank { "مواطن" }.take(60)
      val bwCode =
        profile?.bwUserCode?.takeIf { it.matches(Regex("^BW-[0-9]{6}$")) }
          ?: generateBwUserCode(uid)

      db.collection("stations")
        .document(stationId)
        .collection("messages")
        .document()
        .set(
          mapOf(
            "stationId" to stationId,
            "userId" to uid,
            "senderName" to senderName,
            "senderBwId" to bwCode,
            "text" to cleanText,
            "messageType" to "CHAT",
            "visible" to true,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  fun buildPrivateChatId(uid1: String, uid2: String): String {
    return listOf(uid1, uid2).sorted().joinToString("__")
  }

  suspend fun sendPrivateMessage(
    otherUserId: String,
    otherUserName: String,
    stationName: String,
    text: String,
    myDisplayName: String,
  ): Result<String> {
    val uid = requireUserId()
    val participants = listOf(uid, otherUserId).sorted()
    val chatId = participants.joinToString("__")
    val path = "private_chats/$chatId"
    return try {
      val cleanText = text.trim().take(500)
      require(cleanText.isNotEmpty()) { "يرجى كتابة رسالة" }
      require(otherUserId.isNotBlank() && otherUserId != uid) { "لا يمكن مراسلة نفسك" }

      val chatRef = db.collection("private_chats").document(chatId)
      val existingChat = chatRef.get().await()
      check(existingChat.exists() && existingChat.getString("paymentStatus") == "PAID") {
        "يجب تفعيل المحادثة الخاصة ودفع الرسوم أولاً."
      }

      val msgRef = chatRef.collection("messages").document()
      val namesMap =
        mapOf(
          uid to myDisplayName.trim().ifBlank { "مواطن" }.take(60),
          otherUserId to otherUserName.trim().ifBlank { "مواطن" }.take(60),
        )

      val updateData =
        mutableMapOf<String, Any>(
          "participantNames" to namesMap,
          "lastMessage" to cleanText,
          "lastSenderId" to uid,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (stationName.isNotBlank()) {
        updateData["stationName"] = stationName.take(80)
      }

      val batch = db.batch()
      batch.update(chatRef, updateData)
      batch.set(
        msgRef,
        mapOf(
          "participantIds" to participants,
          "senderId" to uid,
          "senderName" to myDisplayName.trim().ifBlank { "مواطن" }.take(60),
          "text" to cleanText,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(chatId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  // --- Admin Panel Operations ---

  suspend fun updateAppConfig(
    reportValidityMinutes: Long,
    queueOptions: List<String>,
    privateChatBaseFeeSdg: Long = PricingConstants.BASE_CHAT_FEE_SDG,
    publisherShareSdg: Long = PricingConstants.PUBLISHER_SHARE_SDG,
    exemptionDays: Long = PricingConstants.EXEMPTION_DAYS,
    adCategories: List<String> = AppConfig.DEFAULT_AD_CATEGORIES,
    adPricingSummary: String = "",
    vehicleTypes: List<String> = AppConfig.DEFAULT_VEHICLE_TYPES,
    whatsappTopupEnabled: Boolean = true,
  ): Result<Unit> {
    val path = "app_config/settings"
    return try {
      val uid = requireUserId()
      require(reportValidityMinutes in 5L..1440L) { "مدة الصلاحية يجب أن تكون بين 5 و 1440 دقيقة" }
      val cleanedQueues = queueOptions.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
      require(cleanedQueues.isNotEmpty()) { "يجب وجود خيار واحد على الأقل لحالة الصف" }
      require(privateChatBaseFeeSdg in 100L..100_000L) { "رسوم التواصل الخاص يجب أن تكون بين 100 و 100,000 ج.س" }
      require(publisherShareSdg in 0L..privateChatBaseFeeSdg) { "حصة ناشر التقرير يجب ألا تتجاوز إجمالي الرسوم" }
      require(exemptionDays in 0L..90L) { "أيام الإعفاء يجب أن تكون بين 0 و 90 يوماً" }
      val cleanedCategories = adCategories.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(12)
      require(cleanedCategories.isNotEmpty()) { "يجب وجود تصنيف إعلاني واحد على الأقل" }
      val cleanedVehicles =
        vehicleTypes.map { it.trim().take(60) }.filter { it.length >= 2 }.distinct().take(20)
      require(cleanedVehicles.isNotEmpty()) { "يجب وجود نوع مركبة واحد على الأقل" }

      val commissionSdg = (privateChatBaseFeeSdg - publisherShareSdg).coerceAtLeast(0L)

      val batch = db.batch()
      batch.set(
        db.collection("app_config").document("settings"),
        mapOf(
          "reportValidityMinutes" to reportValidityMinutes,
          "queueOptions" to cleanedQueues,
          "privateChatBaseFeeSdg" to privateChatBaseFeeSdg,
          "publisherShareSdg" to publisherShareSdg,
          "appCommissionSdg" to commissionSdg,
          "exemptionDays" to exemptionDays,
          "adCategories" to cleanedCategories,
          "adPricingSummary" to adPricingSummary.trim().take(500),
          "vehicleTypes" to cleanedVehicles,
          "whatsappTopupEnabled" to whatsappTopupEnabled,
          "updatedBy" to uid,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection("app_config").document("public"),
        mapOf(
          "vehicleTypes" to cleanedVehicles,
          "whatsappTopupEnabled" to whatsappTopupEnabled,
          "updatedBy" to uid,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun moderateReport(
    reportId: String,
    status: ModerationStatus,
    visible: Boolean,
  ): Result<Unit> {
    val path = "reports/$reportId"
    return try {
      requireUserId()
      db.collection("reports")
        .document(reportId)
        .update(
          mapOf(
            "moderationStatus" to status.name,
            "visible" to visible,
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

  suspend fun resolveFlag(flagId: String, status: String): Result<Unit> {
    val path = "report_flags/$flagId"
    return try {
      requireUserId()
      db.collection("report_flags")
        .document(flagId)
        .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun createCity(nameAr: String, nameEn: String, customId: String? = null): Result<String> {
    val path = "cities"
    return try {
      val uid = requireUserId()
      val cleanAr = nameAr.trim()
      val cleanEn = nameEn.trim()
      require(cleanAr.length in 2..60) { "اسم المدينة بالعربية يجب أن يكون بين 2 و 60 حرفاً" }
      require(cleanEn.length in 2..60) { "اسم المدينة بالإنجليزية يجب أن يكون بين 2 و 60 حرفاً" }

      val docRef =
        if (!customId.isNullOrBlank()) db.collection(path).document(customId)
        else db.collection(path).document()

      docRef
        .set(
          mapOf(
            "nameAr" to cleanAr,
            "nameEn" to cleanEn,
            "active" to true,
            "createdBy" to uid,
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

  suspend fun toggleCityActive(cityId: String, active: Boolean): Result<Unit> {
    val path = "cities/$cityId"
    return try {
      requireUserId()
      db.collection("cities")
        .document(cityId)
        .update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun createStation(
    city: City,
    name: String,
    district: String,
    address: String,
  ): Result<String> {
    val path = "stations"
    return try {
      val uid = requireUserId()
      val cleanName = name.trim()
      val cleanDistrict = district.trim()
      val cleanAddress = address.trim()
      require(city.id.isNotBlank()) { "يرجى اختيار المدينة أولاً" }
      require(cleanName.length in 2..80) { "اسم الطرمبة يجب أن يكون بين 2 و 80 حرفاً" }
      require(cleanDistrict.length in 2..80) { "اسم المنطقة يجب أن يكون بين 2 و 80 حرفاً" }
      require(cleanAddress.length <= 160) { "العنوان يجب ألا يتجاوز 160 حرفاً" }

      val docRef = db.collection(path).document()
      val payload =
        mutableMapOf<String, Any>(
          "cityId" to city.id,
          "cityNameAr" to city.nameAr,
          "name" to cleanName,
          "district" to cleanDistrict,
          "active" to true,
          "lastFuelAvailable" to false,
          "lastQueueStatusLabel" to "لا توجد معلومات حديثة",
          "reportsCount" to 0L,
          "createdBy" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (cleanAddress.isNotEmpty()) {
        payload["address"] = cleanAddress
      }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateStation(
    stationId: String,
    city: City,
    name: String,
    district: String,
    address: String,
    active: Boolean,
  ): Result<Unit> {
    val path = "stations/$stationId"
    return try {
      requireUserId()
      val cleanName = name.trim()
      val cleanDistrict = district.trim()
      val cleanAddress = address.trim()
      require(cleanName.length in 2..80) { "اسم الطرمبة يجب أن يكون بين 2 و 80 حرفاً" }
      require(cleanDistrict.length in 2..80) { "اسم المنطقة يجب أن يكون بين 2 و 80 حرفاً" }
      require(cleanAddress.length <= 160) { "العنوان يجب ألا يتجاوز 160 حرفاً" }

      db.collection("stations")
        .document(stationId)
        .update(
          mapOf(
            "cityId" to city.id,
            "cityNameAr" to city.nameAr,
            "name" to cleanName,
            "district" to cleanDistrict,
            "address" to cleanAddress,
            "active" to active,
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

  suspend fun deleteStation(stationId: String): Result<Unit> {
    val path = "stations/$stationId"
    return try {
      requireUserId()
      db.collection("stations").document(stationId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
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

  companion object {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "msbfki115@gmail.com"
  }
}
