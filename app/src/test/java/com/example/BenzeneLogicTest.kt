package com.example

import com.example.data.auth.SecureSessionCodec
import com.example.data.auth.StoredSessionMetadata
import com.example.data.model.AbuseCategory
import com.example.data.model.AccountStatus
import com.example.data.model.AdItem
import com.example.data.model.FreshnessState
import com.example.data.model.FuelReport
import com.example.data.model.PendingOfflineReport
import com.example.data.model.PhoneConsentState
import com.example.data.model.PrivateChat
import com.example.data.model.SudanesePhoneValidator
import com.example.data.model.UserProfile
import com.example.data.model.computeReportFreshness
import com.example.data.model.computeStationFreshness
import com.example.data.offline.OfflineQueueCodec
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class BenzeneLogicTest {

  @Test
  fun sudanesePhoneValidatorAcceptsAndNormalizesValidFormats() {
    val p1 = SudanesePhoneValidator.parse("0912345678")
    assertNotNull(p1)
    assertEquals("249912345678", p1?.canonical)
    assertEquals("0912345678", p1?.display)

    val p2 = SudanesePhoneValidator.parse("+249 11-234-5678")
    assertNotNull(p2)
    assertEquals("249112345678", p2?.canonical)
    assertEquals("0112345678", p2?.display)

    val p3 = SudanesePhoneValidator.parse("00249964499266")
    assertNotNull(p3)
    assertEquals("249964499266", p3?.canonical)
    assertEquals("0964499266", p3?.display)

    val arabicDigits = SudanesePhoneValidator.parse("٠٩٦٤٤٩٩٢٦٦")
    assertNotNull(arabicDigits)
    assertEquals("249964499266", arabicDigits?.canonical)

    assertNull(SudanesePhoneValidator.parse("09123"))
    assertNull(SudanesePhoneValidator.parse("0812345678"))
    assertNull(SudanesePhoneValidator.parse("1234567890"))
  }

  @Test
  fun offlineQueueCodecPreservesFuelAvailableFlag() {
    val list =
      listOf(
        PendingOfflineReport(
          localId = "l1",
          stationId = "s1",
          stationName = "طرمبة ١",
          cityId = "portsudan",
          queueStatusLabel = "صف خفيف",
          createdAtMs = 1000L,
          fuelAvailable = true,
        ),
        PendingOfflineReport(
          localId = "l2",
          stationId = "s2",
          stationName = "طرمبة ٢",
          cityId = "portsudan",
          queueStatusLabel = "نفد البنزين / مقطوع",
          createdAtMs = 2000L,
          fuelAvailable = false,
        ),
      )
    val encoded = OfflineQueueCodec.encode(list)
    val decoded = OfflineQueueCodec.decode(encoded)
    assertEquals(2, decoded.size)
    assertTrue(decoded[0].fuelAvailable)
    assertFalse(decoded[1].fuelAvailable)
    assertEquals("نفد البنزين / مقطوع", decoded[1].queueStatusLabel)
  }

  @Test
  fun secureSessionInvalidationChecksBanAndSessionVersion() {
    val stored =
      StoredSessionMetadata(
        uid = "u1",
        bwUserCode = "BW-123456",
        sessionVersion = 2L,
        explicitSignOut = false,
        savedAtMs = 1000L,
      )
    assertFalse(
      SecureSessionCodec.shouldInvalidateSession(
        stored = stored,
        currentUid = "u1",
        remoteSessionVersion = 2L,
        isBanned = false,
      )
    )
    assertTrue(
      SecureSessionCodec.shouldInvalidateSession(
        stored = stored,
        currentUid = "u1",
        remoteSessionVersion = 3L,
        isBanned = false,
      )
    )
    assertTrue(
      SecureSessionCodec.shouldInvalidateSession(
        stored = stored,
        currentUid = "u1",
        remoteSessionVersion = 2L,
        isBanned = true,
      )
    )

    val roundTrip = SecureSessionCodec.decode(SecureSessionCodec.encode(stored))
    assertEquals(stored, roundTrip)
  }

  @Test
  fun profileCompletionAndBanHelpersWorkCorrectly() {
    val incompleteGoogle = UserProfile(userId = "u1", displayName = "محمد")
    assertTrue(incompleteGoogle.needsPhoneRegistration())

    val completeUser =
      UserProfile(
        userId = "u2",
        displayName = "أحمد",
        phoneNumber = "0912345678",
        vehicleType = "سيارة ملاكي",
        isBanned = false,
      )
    assertFalse(completeUser.needsPhoneRegistration())
    assertFalse(completeUser.isBlockedFromCommunity())

    val bannedUser = completeUser.copy(isBanned = true, banReason = "مخالفة")
    assertTrue(bannedUser.isBlockedFromCommunity())

    val report = FuelReport(id = "r1", fuelAvailable = false, confirmationsCount = 3L, outOfFuelCount = 5L)
    assertFalse(report.fuelAvailable)
    assertEquals(3L, report.confirmationsCount)
    assertEquals(5L, report.outOfFuelCount)
  }

  @Test
  fun adScheduleWindowChecksActiveAndBoundaries() {
    val now = 1_700_000_000_000L
    val activeUnbounded = AdItem(id = "ad_1", title = "ورشة", active = true)
    assertTrue(activeUnbounded.isCurrentlyScheduled(now))

    val inactive = AdItem(id = "ad_2", title = "متوقف", active = false)
    assertFalse(inactive.isCurrentlyScheduled(now))

    val futureStart =
      AdItem(
        id = "ad_3",
        title = "قادم",
        active = true,
        startAt = Timestamp(Date(now + 60_000L)),
      )
    assertFalse(futureStart.isCurrentlyScheduled(now))

    val expiredEnd =
      AdItem(
        id = "ad_4",
        title = "منتهي",
        active = true,
        startAt = Timestamp(Date(now - 120_000L)),
        endAt = Timestamp(Date(now - 10_000L)),
      )
    assertFalse(expiredEnd.isCurrentlyScheduled(now))

    val withinWindow =
      AdItem(
        id = "ad_5",
        title = "نشط",
        active = true,
        startAt = Timestamp(Date(now - 60_000L)),
        endAt = Timestamp(Date(now + 60_000L)),
      )
    assertTrue(withinWindow.isCurrentlyScheduled(now))
  }

  @Test
  fun freshnessStatesComputeCorrectly() {
    val now = System.currentTimeMillis()
    assertEquals(FreshnessState.NONE, computeReportFreshness(null, 60L))
    assertEquals(FreshnessState.NONE, computeStationFreshness(null, 60L))

    val tenMinutesAgo = Timestamp(Date(now - 10 * 60_000L))
    assertEquals(FreshnessState.RECENT, computeReportFreshness(tenMinutesAgo, 60L))
    assertEquals(FreshnessState.RECENT, computeStationFreshness(tenMinutesAgo, 60L))

    val twoHoursAgo = Timestamp(Date(now - 120 * 60_000L))
    assertEquals(FreshnessState.STALE, computeReportFreshness(twoHoursAgo, 60L))
    assertEquals(FreshnessState.STALE, computeStationFreshness(twoHoursAgo, 60L))

    val eightHoursAgo = Timestamp(Date(now - 480 * 60_000L))
    assertEquals(FreshnessState.NONE, computeStationFreshness(eightHoursAgo, 60L))
  }

  @Test
  fun userCommissionExemptionAndStatusMapping() {
    val now = 1_700_000_000_000L
    val exemptUser =
      UserProfile(
        userId = "u1",
        bwUserCode = "BW-123456",
        commissionExemptUntil = Timestamp(Date(now + 3_600_000L)),
        accountStatus = "SUSPENDED",
      )
    assertTrue(exemptUser.isCommissionExemptNow(now))
    assertEquals(AccountStatus.SUSPENDED, exemptUser.accountStatusEnum)

    val expiredUser =
      UserProfile(
        userId = "u2",
        bwUserCode = "BW-654321",
        commissionExemptUntil = Timestamp(Date(now - 10_000L)),
        accountStatus = "UNKNOWN_VALUE",
      )
    assertFalse(expiredUser.isCommissionExemptNow(now))
    assertEquals(AccountStatus.ACTIVE, expiredUser.accountStatusEnum)
  }

  @Test
  fun abuseCategoryAndBwIdRegexValidation() {
    assertEquals(AbuseCategory.PROFANITY, AbuseCategory.fromWire("PROFANITY"))
    assertEquals(AbuseCategory.HARASSMENT, AbuseCategory.fromWire("HARASSMENT"))
    assertEquals(AbuseCategory.THREAT, AbuseCategory.fromWire("THREAT"))
    assertEquals(AbuseCategory.SPAM, AbuseCategory.fromWire("SPAM"))
    assertEquals(AbuseCategory.ABUSE, AbuseCategory.fromWire("ABUSE"))
    assertEquals(AbuseCategory.MISINFORMATION, AbuseCategory.fromWire("INVALID"))

    val bwRegex = Regex("^BW-[0-9]{6}$")
    assertTrue(bwRegex.matches("BW-123456"))
    assertFalse(bwRegex.matches("BW-12345"))
    assertFalse(bwRegex.matches("AB-123456"))
  }

  @Test
  fun privateChatMutualPhoneConsentRequiresBothApprovals() {
    val oneSideOnly =
      PrivateChat(
        id = "u1__u2",
        participantIds = listOf("u1", "u2"),
        phoneShareConsent = mapOf("u1" to PhoneConsentState.APPROVED.name, "u2" to PhoneConsentState.NONE.name),
      )
    assertFalse(oneSideOnly.isBothPhoneApproved())

    val declined =
      PrivateChat(
        id = "u1__u2",
        participantIds = listOf("u1", "u2"),
        phoneShareConsent = mapOf("u1" to PhoneConsentState.APPROVED.name, "u2" to PhoneConsentState.DECLINED.name),
      )
    assertFalse(declined.isBothPhoneApproved())

    val mutualApproved =
      PrivateChat(
        id = "u1__u2",
        participantIds = listOf("u1", "u2"),
        phoneShareConsent = mapOf("u1" to PhoneConsentState.APPROVED.name, "u2" to PhoneConsentState.APPROVED.name),
      )
    assertTrue(mutualApproved.isBothPhoneApproved())

    val pendingOffline =
      PendingOfflineReport(
        localId = "local_1",
        stationId = "st_1",
        stationName = "محطة",
        cityId = "portsudan",
        queueStatusLabel = "صف خفيف",
        createdAtMs = 100L,
      )
    assertEquals("st_1", pendingOffline.stationId)
  }
}
