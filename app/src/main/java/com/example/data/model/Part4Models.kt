package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AbuseCategory(val labelAr: String) {
  MISINFORMATION("المعلومة المضللة"),
  PROFANITY("الشتائم"),
  HARASSMENT("التحرش"),
  THREAT("التهديد"),
  SPAM("السبام"),
  ABUSE("إساءة الاستخدام");

  companion object {
    fun fromWire(raw: String?): AbuseCategory =
      entries.firstOrNull { it.name == raw } ?: MISINFORMATION
  }
}

enum class AdMediaType(val labelAr: String) {
  IMAGE("صورة"),
  VIDEO("فيديو");

  companion object {
    fun fromWire(raw: String?): AdMediaType =
      entries.firstOrNull { it.name == raw } ?: IMAGE
  }
}

enum class AdRequestStatus(val labelAr: String) {
  PENDING("قيد المراجعة"),
  APPROVED("تمت الموافقة"),
  REJECTED("مرفوض");

  companion object {
    fun fromWire(raw: String?): AdRequestStatus =
      entries.firstOrNull { it.name == raw } ?: PENDING
  }
}

@Keep
@IgnoreExtraProperties
data class AdItem(
  @DocumentId val id: String = "",
  val title: String = "",
  val description: String = "",
  val category: String = "",
  val mediaType: String = AdMediaType.IMAGE.name,
  val mediaUrl: String = "",
  val thumbnailUrl: String = "",
  val contactUrl: String = "",
  val isSponsored: Boolean = true,
  val sortOrder: Long = 0L,
  val active: Boolean = true,
  val startAt: Timestamp? = null,
  val endAt: Timestamp? = null,
  val viewsCount: Long = 0L,
  val clicksCount: Long = 0L,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val mediaTypeEnum: AdMediaType
    get() = AdMediaType.fromWire(mediaType)

  fun isCurrentlyScheduled(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (!active) return false
    val startMs = startAt?.toDate()?.time
    val endMs = endAt?.toDate()?.time
    if (startMs != null && nowMs < startMs) return false
    if (endMs != null && nowMs > endMs) return false
    return true
  }
}

@Keep
@IgnoreExtraProperties
data class AdRequest(
  @DocumentId val id: String = "",
  val userId: String = "",
  val bwUserCode: String = "",
  val userName: String = "",
  val adType: String = "",
  val businessName: String = "",
  val requestedDuration: String = "",
  val notes: String = "",
  val status: String = AdRequestStatus.PENDING.name,
  val adminNote: String = "",
  val reviewedBy: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val statusEnum: AdRequestStatus
    get() = AdRequestStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
  @DocumentId val id: String = "",
  val adminUid: String = "",
  val adminName: String = "",
  val adminEmail: String = "",
  val actionType: String = "",
  val targetCollection: String = "",
  val targetId: String = "",
  val summaryAr: String = "",
  val affectedData: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowedStation(
  @DocumentId val id: String = "",
  val stationId: String = "",
  val stationName: String = "",
  val cityId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
  @DocumentId val id: String = "",
  val userId: String = "",
  val stationId: String = "",
  val stationName: String = "",
  val title: String = "",
  val body: String = "",
  val reportId: String = "",
  val read: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class AiModerationAssessment(
  val riskLevel: String,
  val detectedCategory: String,
  val confidencePercent: Int,
  val reasoningAr: String,
  val recommendedAction: String,
)

data class PendingOfflineReport(
  val localId: String,
  val stationId: String,
  val stationName: String,
  val cityId: String,
  val queueStatusLabel: String,
  val createdAtMs: Long,
  val fuelAvailable: Boolean = true,
)
