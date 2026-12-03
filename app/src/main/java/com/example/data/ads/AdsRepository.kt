package com.example.data.ads

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdItem
import com.example.data.model.AdMediaType
import com.example.data.model.AdRequest
import com.example.data.model.AdRequestStatus
import com.example.data.model.PricingConstants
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
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")
  }

  fun observeActiveAds(): Flow<List<AdItem>> = flow {
    val uid = requireUserId()
    val path = "ads"
    emitAll(
      db.collection(path)
        .whereEqualTo("active", true)
        .snapshots()
        .map { snap ->
          val nowMs = System.currentTimeMillis()
          snap
            .toObjects(AdItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.isCurrentlyScheduled(nowMs) }
            .sortedWith(compareBy<AdItem> { it.sortOrder }.thenByDescending { it.createdAt ?: Timestamp(0, 0) })
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  fun observeAllAdsForAdmin(): Flow<List<AdItem>> = flow {
    val uid = requireUserId()
    val path = "ads"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snap ->
          snap
            .toObjects(AdItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareBy<AdItem> { it.sortOrder }.thenByDescending { it.createdAt ?: Timestamp(0, 0) })
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  fun observeAllAdRequestsForAdmin(): Flow<List<AdRequest>> = flow {
    val uid = requireUserId()
    val path = "ad_requests"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snap ->
          snap
            .toObjects(AdRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  fun observeUserAdRequests(userId: String): Flow<List<AdRequest>> = flow {
    val uid = requireUserId()
    val path = "ad_requests"
    emitAll(
      db.collection(path)
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap
            .toObjects(AdRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { err ->
          logStreamErrorIfActive(err, uid, OperationType.LIST, path)
          throw err
        }
    )
  }

  suspend fun uploadAdMedia(
    context: Context,
    mediaUri: Uri,
    mediaType: AdMediaType,
  ): Result<String> {
    return try {
      requireUserId()
      val mime = context.contentResolver.getType(mediaUri)?.lowercase()
        ?: throw IllegalArgumentException("تعذر تحديد نوع الملف، جرّب اختيار الملف من معرض الهاتف.")

      val allowedMimeTypes =
        if (mediaType == AdMediaType.VIDEO) {
          setOf("video/mp4", "video/webm", "video/quicktime")
        } else {
          setOf("image/jpeg", "image/png", "image/webp")
        }
      require(mime in allowedMimeTypes) {
        "صيغة الملف غير مدعومة. الصور: JPEG أو PNG أو WebP. الفيديو: MP4 أو WebM أو MOV."
      }

      val maxSizeBytes =
        if (mediaType == AdMediaType.VIDEO) 50L * 1024 * 1024 else 10L * 1024 * 1024
      val reportedSize =
        context.contentResolver.openAssetFileDescriptor(mediaUri, "r")?.use { it.length } ?: -1L
      require(reportedSize != 0L) { "الملف المختار فارغ." }
      require(reportedSize <= 0L || reportedSize <= maxSizeBytes) {
        if (mediaType == AdMediaType.VIDEO) "حجم الفيديو يجب ألا يتجاوز 50 ميجابايت."
        else "حجم الصورة يجب ألا يتجاوز 10 ميجابايت."
      }

      val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        ?: throw IllegalArgumentException("تعذر تحديد امتداد الملف.")
      val fileRef = Firebase.storage.reference.child("ads/${UUID.randomUUID()}.$ext")
      val metadata = StorageMetadata.Builder().setContentType(mime).build()
      fileRef.putFile(mediaUri, metadata).await()
      val downloadUrl = fileRef.downloadUrl.await().toString()
      Result.success(downloadUrl)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(
        IllegalStateException(
          "تعذر رفع الملف إلى Firebase Storage. تأكد من تفعيل Storage وأن حسابك مشرف، أو أدخل رابط HTTPS مباشر للوسائط. (${e.localizedMessage ?: ""})"
        )
      )
    }
  }

  suspend fun saveAd(
    existingId: String?,
    title: String,
    description: String,
    category: String,
    mediaType: AdMediaType,
    mediaUrl: String,
    thumbnailUrl: String,
    contactUrl: String,
    isSponsored: Boolean,
    sortOrder: Long,
    active: Boolean,
    startAt: Timestamp?,
    endAt: Timestamp?,
  ): Result<String> {
    val path = "ads"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(100)
      val cleanDesc = description.trim().take(360)
      val cleanCat = category.trim().take(60)
      val cleanMediaUrl = mediaUrl.trim().take(1000)
      val cleanThumb = thumbnailUrl.trim().take(1000)
      val cleanContact = contactUrl.trim().take(500)

      require(cleanTitle.length >= 2) { "يرجى إدخال عنوان الإعلان" }
      require(cleanCat.isNotEmpty()) { "يرجى اختيار التصنيف" }
      require(
        cleanMediaUrl.startsWith("https://") || cleanMediaUrl.startsWith("http://")
      ) { "يرجى رفع صورة/فيديو أو إدخال رابط وسائط صحيح يبدأ بـ https://" }

      val docRef =
        if (!existingId.isNullOrBlank()) db.collection(path).document(existingId)
        else db.collection(path).document()

      val payload =
        mutableMapOf<String, Any>(
          "title" to cleanTitle,
          "description" to cleanDesc,
          "category" to cleanCat,
          "mediaType" to mediaType.name,
          "mediaUrl" to cleanMediaUrl,
          "thumbnailUrl" to cleanThumb,
          "contactUrl" to cleanContact,
          "isSponsored" to isSponsored,
          "sortOrder" to sortOrder,
          "active" to active,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (startAt != null) payload["startAt"] = startAt
      if (endAt != null) payload["endAt"] = endAt

      if (existingId.isNullOrBlank()) {
        payload["viewsCount"] = 0L
        payload["clicksCount"] = 0L
        payload["createdBy"] = uid
        payload["createdAt"] = FieldValue.serverTimestamp()
        docRef.set(payload).await()
      } else {
        docRef.update(payload).await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleAdActive(adId: String, active: Boolean): Result<Unit> {
    val path = "ads/$adId"
    return try {
      requireUserId()
      db.collection("ads")
        .document(adId)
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

  suspend fun deleteAd(adId: String): Result<Unit> {
    val path = "ads/$adId"
    return try {
      requireUserId()
      db.collection("ads").document(adId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun recordAdMetric(adId: String, isClick: Boolean) {
    if (adId.isBlank() || auth.currentUser == null) return
    val field = if (isClick) "clicksCount" else "viewsCount"
    runCatching {
      db.collection("ads").document(adId).update(field, FieldValue.increment(1L)).await()
    }
  }

  suspend fun submitAdRequest(
    profile: UserProfile?,
    fallbackName: String,
    adType: String,
    businessName: String,
    requestedDuration: String,
    notes: String,
  ): Result<String> {
    val path = "ad_requests"
    return try {
      val uid = requireUserId()
      val cleanType = adType.trim().take(60)
      val cleanBusiness = businessName.trim().take(80)
      val cleanDuration = requestedDuration.trim().take(60)
      val cleanNotes = notes.trim().take(300)
      val bwCode =
        profile?.bwUserCode?.takeIf { it.matches(Regex("^BW-[0-9]{6}$")) } ?: "BW-000000"
      val userName = (profile?.displayName?.ifBlank { fallbackName } ?: fallbackName).trim().take(60)

      require(cleanType.isNotEmpty()) { "يرجى اختيار نوع الإعلان" }
      require(cleanBusiness.length >= 2) { "يرجى إدخال اسم النشاط التجاري" }
      require(cleanDuration.isNotEmpty()) { "يرجى تحديد المدة المطلوبة" }

      val reqRef = db.collection(path).document()
      val activityRef = db.collection("users").document(uid).collection("activity").document()
      val batch = db.batch()
      batch.set(
        reqRef,
        mapOf(
          "userId" to uid,
          "bwUserCode" to bwCode,
          "userName" to userName,
          "adType" to cleanType,
          "businessName" to cleanBusiness,
          "requestedDuration" to cleanDuration,
          "notes" to cleanNotes,
          "status" to AdRequestStatus.PENDING.name,
          "adminNote" to "",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        activityRef,
        mapOf(
          "userId" to uid,
          "actionType" to "AD_REQUEST",
          "title" to "طلب إعلان: $cleanBusiness",
          "detail" to "$cleanType • $cleanDuration",
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(reqRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun reviewAdRequest(
    requestId: String,
    status: AdRequestStatus,
    adminNote: String,
  ): Result<Unit> {
    val path = "ad_requests/$requestId"
    return try {
      val adminUid = requireUserId()
      db.collection("ad_requests")
        .document(requestId)
        .update(
          mapOf(
            "status" to status.name,
            "adminNote" to adminNote.trim().take(240),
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

  private fun logStreamErrorIfActive(
    error: Throwable,
    uid: String,
    operationType: OperationType,
    path: String,
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }
}

fun openWhatsAppAdvertiseWithUs(
  context: Context,
  bwUserCode: String,
  userName: String,
  adType: String,
  businessName: String,
  requestedDuration: String,
  notes: String,
): Boolean {
  val message =
    buildString {
      append("السلام عليكم إدارة تطبيق البنزين وين؟\n")
      append("أرغب في الإعلان عبر التطبيق.\n")
      append("نوع الإعلان: $adType\n")
      append("اسم النشاط: $businessName\n")
      append("المدة المطلوبة: $requestedDuration\n")
      append("معرف المستخدم: $bwUserCode\n")
      append("الاسم: $userName\n")
      if (notes.isNotBlank()) {
        append("ملاحظات: ${notes.trim()}\n")
      }
    }
  val targetUrl =
    "https://wa.me/${PricingConstants.ADMIN_WHATSAPP_E164}?text=${Uri.encode(message)}"
  return openExternalUrlSafely(context, targetUrl)
}

fun openWhatsAppAdminSupport(
  context: Context,
  bwUserCode: String,
  userName: String,
): Boolean {
  val message =
    buildString {
      append("السلام عليكم إدارة تطبيق البنزين وين؟\n")
      append("تواصل من المستخدم: $userName ($bwUserCode)\n")
    }
  val targetUrl =
    "https://wa.me/${PricingConstants.ADMIN_WHATSAPP_E164}?text=${Uri.encode(message)}"
  return openExternalUrlSafely(context, targetUrl)
}

fun openExternalUrlSafely(context: Context, rawUrl: String): Boolean {
  val clean = rawUrl.trim()
  if (
    !clean.startsWith("https://", ignoreCase = true) &&
    !clean.startsWith("http://", ignoreCase = true) &&
    !clean.startsWith("tel:", ignoreCase = true)
  ) {
    return false
  }
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean))
  return try {
    context.startActivity(intent)
    true
  } catch (_: ActivityNotFoundException) {
    false
  }
}
