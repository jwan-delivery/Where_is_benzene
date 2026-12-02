package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.max

object PricingConstants {
  const val BASE_CHAT_FEE_SDG = 1500L
  const val PUBLISHER_SHARE_SDG = 1000L
  const val APP_COMMISSION_SDG = 500L
  const val EXEMPTION_DAYS = 7L
  const val ADMIN_WHATSAPP_DISPLAY = "0964499266"
  const val ADMIN_WHATSAPP_E164 = "249964499266"
}

data class ParsedSudanesePhone(
  val canonical: String,
  val display: String,
)

object SudanesePhoneValidator {
  fun normalizeDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      when (ch) {
        in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
        in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun parse(rawInput: String): ParsedSudanesePhone? {
    var digits = normalizeDigits(rawInput).replace(Regex("[^0-9]"), "")
    if (digits.startsWith("00")) {
      digits = digits.drop(2)
    }
    return when {
      digits.matches(Regex("^249[91][0-9]{8}$")) ->
        ParsedSudanesePhone(canonical = digits, display = "0" + digits.drop(3))
      digits.matches(Regex("^0[91][0-9]{8}$")) ->
        ParsedSudanesePhone(canonical = "249" + digits.drop(1), display = digits)
      digits.matches(Regex("^[91][0-9]{8}$")) ->
        ParsedSudanesePhone(canonical = "249$digits", display = "0$digits")
      else -> null
    }
  }

  fun isValid(rawInput: String): Boolean = parse(rawInput) != null
}

enum class AccountStatus(val labelAr: String) {
  ACTIVE("نشط"),
  UNDER_REVIEW("قيد المراجعة"),
  SUSPENDED("موقوف");

  companion object {
    fun fromWire(raw: String?): AccountStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
  }
}

enum class ModerationStatus(val labelAr: String) {
  UNVERIFIED("غير مؤكّد بعد"),
  VERIFIED("مؤكّد من الإدارة"),
  FLAGGED("تحت المراجعة"),
  HIDDEN("مخفي"),
  REJECTED("مرفوض");

  companion object {
    fun fromWire(raw: String?): ModerationStatus =
      entries.firstOrNull { it.name == raw } ?: UNVERIFIED
  }
}

enum class FreshnessState(val labelAr: String) {
  RECENT("تحديث حديث"),
  STALE("تحديث قديم"),
  NONE("لا توجد معلومات حديثة"),
}

enum class LedgerEntryType(val labelAr: String) {
  TOP_UP("شحن رصيد"),
  CHAT_PAYMENT("خصم تواصل خاص"),
  PUBLISHER_EARNING("مستحقات تقارير"),
  APP_COMMISSION("عمولة التطبيق");

  companion object {
    fun fromWire(raw: String?): LedgerEntryType =
      entries.firstOrNull { it.name == raw } ?: CHAT_PAYMENT
  }
}

enum class TopUpStatus(val labelAr: String) {
  PENDING("معلقة"),
  APPROVED("مكتملة"),
  REJECTED("مرفوضة");

  companion object {
    fun fromWire(raw: String?): TopUpStatus = entries.firstOrNull { it.name == raw } ?: PENDING
  }
}

enum class PhoneConsentState(val labelAr: String) {
  NONE("غير مفعّل"),
  APPROVED("موافق"),
  DECLINED("مرفوض");

  companion object {
    fun fromWire(raw: String?): PhoneConsentState = entries.firstOrNull { it.name == raw } ?: NONE
  }
}

fun computeReportFreshness(timestamp: Timestamp?, validityMinutes: Long): FreshnessState {
  if (timestamp == null) return FreshnessState.NONE
  val ageMinutes = max(0L, (System.currentTimeMillis() - timestamp.toDate().time) / 60_000L)
  return if (ageMinutes <= validityMinutes) FreshnessState.RECENT else FreshnessState.STALE
}

fun computeStationFreshness(timestamp: Timestamp?, validityMinutes: Long): FreshnessState {
  if (timestamp == null) return FreshnessState.NONE
  val ageMinutes = max(0L, (System.currentTimeMillis() - timestamp.toDate().time) / 60_000L)
  return when {
    ageMinutes <= validityMinutes -> FreshnessState.RECENT
    ageMinutes <= validityMinutes * 6 -> FreshnessState.STALE
    else -> FreshnessState.NONE
  }
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
  @DocumentId val id: String = "settings",
  val reportValidityMinutes: Long = 60L,
  val queueOptions: List<String> = DEFAULT_QUEUE_OPTIONS,
  val privateChatBaseFeeSdg: Long = PricingConstants.BASE_CHAT_FEE_SDG,
  val publisherShareSdg: Long = PricingConstants.PUBLISHER_SHARE_SDG,
  val appCommissionSdg: Long = PricingConstants.APP_COMMISSION_SDG,
  val exemptionDays: Long = PricingConstants.EXEMPTION_DAYS,
  val adCategories: List<String> = DEFAULT_AD_CATEGORIES,
  val adPricingSummary: String = "",
  val vehicleTypes: List<String> = DEFAULT_VEHICLE_TYPES,
  val whatsappTopupEnabled: Boolean = true,
  val updatedBy: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    val DEFAULT_QUEUE_OPTIONS =
      listOf("ما في صف", "صف خفيف", "صف متوسط", "زحمة", "صف طويل")

    val DEFAULT_VEHICLE_TYPES =
      listOf(
        "سيارة ملاكي",
        "تاكسي / مواصلات",
        "موتور / ركشة",
        "حافلة / شاحنة",
        "مركبة حكومية / تجارية",
      )

    val DEFAULT_AD_CATEGORIES =
      listOf(
        "السيارات والمواتر",
        "التأمين",
        "الترخيص",
        "الجمارك",
        "التجار والشركات",
        "العروض والفعاليات",
      )
  }
}

@Keep
@IgnoreExtraProperties
data class City(
  @DocumentId val id: String = "",
  val nameAr: String = "",
  val nameEn: String = "",
  val active: Boolean = true,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Station(
  @DocumentId val id: String = "",
  val cityId: String = "",
  val cityNameAr: String = "",
  val name: String = "",
  val district: String = "",
  val address: String = "",
  val active: Boolean = true,
  val lastFuelAvailable: Boolean = false,
  val lastQueueStatusLabel: String = "لا توجد معلومات حديثة",
  val lastReporterId: String? = null,
  val lastReporterName: String? = null,
  val lastReportAt: Timestamp? = null,
  val reportsCount: Long = 0L,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FuelReport(
  @DocumentId val id: String = "",
  val stationId: String = "",
  val stationName: String = "",
  val cityId: String = "",
  val userId: String = "",
  val authorName: String = "",
  val authorBwId: String = "BW-000000",
  val authorPhotoUrl: String? = null,
  val queueStatusLabel: String = "",
  val fuelAvailable: Boolean = true,
  val moderationStatus: String = ModerationStatus.UNVERIFIED.name,
  val flagsCount: Long = 0L,
  val confirmationsCount: Long = 0L,
  val outOfFuelCount: Long = 0L,
  val visible: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val moderationStatusEnum: ModerationStatus
    get() = ModerationStatus.fromWire(moderationStatus)
}

@Keep
@IgnoreExtraProperties
data class ReportFlag(
  @DocumentId val id: String = "",
  val reportId: String = "",
  val stationId: String = "",
  val reporterId: String = "",
  val reporterName: String = "",
  val category: String = AbuseCategory.MISINFORMATION.name,
  val reason: String = "",
  val status: String = "PENDING",
  val aiRiskLevel: String? = null,
  val aiSummaryAr: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val categoryEnum: AbuseCategory
    get() = AbuseCategory.fromWire(category)
}

@Keep
@IgnoreExtraProperties
data class StationMessage(
  @DocumentId val id: String = "",
  val stationId: String = "",
  val stationName: String = "",
  val userId: String = "",
  val senderName: String = "",
  val senderBwId: String = "BW-000000",
  val text: String = "",
  val messageType: String = "CHAT",
  val queueStatusLabel: String? = null,
  val visible: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateChat(
  @DocumentId val id: String = "",
  val participantIds: List<String> = emptyList(),
  val participantNames: Map<String, String> = emptyMap(),
  val stationName: String = "",
  val reportId: String? = null,
  val initiatorId: String = "",
  val recipientId: String = "",
  val paidFeeSdg: Long = PricingConstants.BASE_CHAT_FEE_SDG,
  val publisherShareSdg: Long = PricingConstants.PUBLISHER_SHARE_SDG,
  val commissionSdg: Long = PricingConstants.APP_COMMISSION_SDG,
  val commissionExemptApplied: Boolean = false,
  val paymentStatus: String = "PAID",
  val phoneShareConsent: Map<String, String> = emptyMap(),
  val phoneRequestedBy: String? = null,
  val lastMessage: String = "",
  val lastSenderId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun consentFor(uid: String): PhoneConsentState =
    PhoneConsentState.fromWire(phoneShareConsent[uid])

  fun isBothPhoneApproved(): Boolean {
    if (participantIds.size != 2) return false
    return consentFor(participantIds[0]) == PhoneConsentState.APPROVED &&
      consentFor(participantIds[1]) == PhoneConsentState.APPROVED
  }
}

@Keep
@IgnoreExtraProperties
data class PhoneExchange(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val participantIds: List<String> = emptyList(),
  val phoneNumber: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPrivateContact(
  @DocumentId val id: String = "",
  val userId: String = "",
  val phoneNumber: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateMessage(
  @DocumentId val id: String = "",
  val participantIds: List<String> = emptyList(),
  val senderId: String = "",
  val senderName: String = "",
  val text: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletLedgerEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val relatedUserId: String? = null,
  val relatedUserName: String? = null,
  val chatId: String? = null,
  val topupRequestId: String? = null,
  val entryType: String = LedgerEntryType.CHAT_PAYMENT.name,
  val direction: String = "DEBIT",
  val amountSdg: Long = 0L,
  val feeChargedSdg: Long = 0L,
  val commissionSdg: Long = 0L,
  val commissionExempt: Boolean = false,
  val note: String = "",
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  val entryTypeEnum: LedgerEntryType
    get() = LedgerEntryType.fromWire(entryType)
}

@Keep
@IgnoreExtraProperties
data class TopUpRequest(
  @DocumentId val id: String = "",
  val userId: String = "",
  val bwUserCode: String = "",
  val userName: String = "",
  val requestedAmountSdg: Long = 0L,
  val approvedAmountSdg: Long? = null,
  val channel: String = "WHATSAPP",
  val whatsappNumber: String = PricingConstants.ADMIN_WHATSAPP_DISPLAY,
  val status: String = TopUpStatus.PENDING.name,
  val adminNote: String? = null,
  val reviewedBy: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val statusEnum: TopUpStatus
    get() = TopUpStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val bwUserCode: String = "",
  val displayName: String = "",
  val phoneNumber: String = "",
  val vehicleType: String = "",
  val photoUrl: String? = null,
  val selectedCityId: String = "",
  val walletBalanceSdg: Long = 0L,
  val accountStatus: String = AccountStatus.ACTIVE.name,
  val isBanned: Boolean = false,
  val banReason: String = "",
  val activeSessionVersion: Long = 1L,
  val googleLinked: Boolean = false,
  val commissionExemptUntil: Timestamp? = null,
  val lastValidReportId: String? = null,
  @ServerTimestamp val lastActiveAt: Timestamp? = null,
  val alertsEnabled: Boolean = true,
  val lowDataMode: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val accountStatusEnum: AccountStatus
    get() = AccountStatus.fromWire(accountStatus)

  fun needsPhoneRegistration(): Boolean =
    phoneNumber.isBlank() || vehicleType.isBlank()

  fun isBlockedFromCommunity(): Boolean =
    isBanned || accountStatusEnum == AccountStatus.SUSPENDED

  fun isCommissionExemptNow(nowMs: Long = System.currentTimeMillis()): Boolean {
    val until = commissionExemptUntil?.toDate()?.time ?: return false
    return until > nowMs
  }
}

@Keep
@IgnoreExtraProperties
data class RecoveryRequest(
  @DocumentId val id: String = "",
  val canonicalPhone: String = "",
  val displayPhone: String = "",
  val targetUserId: String = "",
  val targetUserName: String = "",
  val targetBwCode: String = "",
  val note: String = "",
  val status: String = TopUpStatus.PENDING.name,
  val adminNote: String = "",
  val reviewedBy: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val statusEnum: TopUpStatus
    get() = TopUpStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class UserActivity(
  @DocumentId val id: String = "",
  val userId: String = "",
  val actionType: String = "",
  val title: String = "",
  val detail: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)
