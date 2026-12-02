package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.SecureSessionCodec
import com.example.data.auth.SecureSessionStore
import com.example.data.firebase.friendlyArabicError
import com.example.data.model.AbuseCategory
import com.example.data.model.AccountStatus
import com.example.data.model.AppConfig
import com.example.data.model.AppNotification
import com.example.data.model.City
import com.example.data.model.FollowedStation
import com.example.data.model.FuelReport
import com.example.data.model.ModerationStatus
import com.example.data.model.PendingOfflineReport
import com.example.data.model.PhoneConsentState
import com.example.data.model.PhoneExchange
import com.example.data.model.PricingConstants
import com.example.data.model.PrivateChat
import com.example.data.model.PrivateMessage
import com.example.data.model.ReportFlag
import com.example.data.model.Station
import com.example.data.model.StationMessage
import com.example.data.model.UserActivity
import com.example.data.model.UserProfile
import com.example.data.notifications.NotificationRepository
import com.example.data.offline.NetworkConnectivityMonitor
import com.example.data.offline.OfflineReportQueue
import com.example.data.repository.BenzeneRepository
import com.example.data.repository.WalletRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class BenzeneViewModel(
  private val repository: BenzeneRepository,
  private val notificationRepository: NotificationRepository,
  private val connectivityMonitor: NetworkConnectivityMonitor,
  private val offlineReportQueue: OfflineReportQueue,
  val currentUserId: String,
  val userDisplayName: String,
  val userPhotoUrl: String?,
  private val userEmail: String?,
  private val isEmailVerified: Boolean,
  private val sessionStore: SecureSessionStore? = null,
) : ViewModel() {

  private val _isAdmin = MutableStateFlow(false)
  val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

  private val _selectedCityId = MutableStateFlow("")
  val selectedCityId: StateFlow<String> = _selectedCityId.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _isSubmitting = MutableStateFlow(false)
  val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _sessionInvalidationReason = MutableStateFlow<String?>(null)
  val sessionInvalidationReason: StateFlow<String?> = _sessionInvalidationReason.asStateFlow()

  val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnline

  val pendingOfflineReports: StateFlow<List<PendingOfflineReport>> =
    offlineReportQueue.pendingReports.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = emptyList(),
    )

  init {
    viewModelScope.launch {
      repository.ensureUserProfile(currentUserId, userDisplayName, userPhotoUrl)
      _isAdmin.value = repository.checkIsAdmin(currentUserId, userEmail, isEmailVerified)
      notificationRepository.syncFcmToken()
    }
    viewModelScope.launch {
      combine(isOnline, offlineReportQueue.pendingReports, stationsState) { online, queue, stations ->
        Triple(online, queue, (stations as? UiState.Success)?.data.orEmpty())
      }.collect { (online, queue, stations) ->
        if (online && queue.isNotEmpty() && stations.isNotEmpty()) {
          flushOfflineQueue(queue, stations)
        }
      }
    }
  }

  override fun onCleared() {
    connectivityMonitor.unregister()
    super.onCleared()
  }

  val appConfig: StateFlow<AppConfig> =
    repository
      .observeAppConfig()
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Using default appConfig", firestoreError ?: error)
        emit(AppConfig())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AppConfig(),
      )

  val userProfileState: StateFlow<UiState<UserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .map<UserProfile?, UiState<UserProfile?>> { profile ->
        if (profile != null) {
          if (profile.selectedCityId.isNotBlank() && _selectedCityId.value.isBlank()) {
            _selectedCityId.value = profile.selectedCityId
          }
          if (profile.isBanned) {
            _sessionInvalidationReason.value =
              if (profile.banReason.isNotBlank()) "تم حظر حسابك من الإدارة: ${profile.banReason}"
              else "تم حظر حسابك من الإدارة."
          } else if (sessionStore != null) {
            val stored = sessionStore.currentSession()
            if (
              SecureSessionCodec.shouldInvalidateSession(
                stored = stored,
                currentUid = currentUserId,
                remoteSessionVersion = profile.activeSessionVersion,
                isBanned = false,
              )
            ) {
              _sessionInvalidationReason.value =
                "تم إنهاء الجلسة لدواعي الأمان بعد تغيير كلمة المرور أو إيقاف الجلسة. يرجى تسجيل الدخول مجدداً."
            } else if (stored == null || stored.uid != currentUserId) {
              sessionStore.saveActiveSession(
                currentUserId,
                profile.bwUserCode,
                profile.activeSessionVersion.coerceAtLeast(1L),
              )
            }
          }
        }
        UiState.Success(profile)
      }
      .catch { error -> emit(unwrapFlowError(error, "Error observing user profile")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val userActivityState: StateFlow<UiState<List<UserActivity>>> =
    repository
      .observeUserActivity(currentUserId)
      .map<List<UserActivity>, UiState<List<UserActivity>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFlowError(error, "Error observing user activity")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val followedStationsState: StateFlow<List<FollowedStation>> =
    notificationRepository
      .observeFollowedStations(currentUserId)
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(emptyList())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val notificationsState: StateFlow<UiState<List<AppNotification>>> =
    notificationRepository
      .observeNotifications(currentUserId)
      .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFlowError(error, "Error observing notifications")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val citiesState: StateFlow<UiState<List<City>>> =
    _isAdmin
      .flatMapLatest { admin -> repository.observeCities(includeInactive = admin) }
      .map<List<City>, UiState<List<City>>> { cities ->
        if (_selectedCityId.value.isBlank() && cities.isNotEmpty()) {
          val defaultCity =
            cities.firstOrNull { it.active && it.nameAr.contains("بورتسودان") }
              ?: cities.firstOrNull { it.active }
              ?: cities.first()
          _selectedCityId.value = defaultCity.id
        }
        UiState.Success(cities)
      }
      .catch { error -> emit(unwrapFlowError(error, "Error observing cities")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val stationsState: StateFlow<UiState<List<Station>>> =
    combine(_selectedCityId, _isAdmin) { cityId, admin -> cityId to admin }
      .flatMapLatest { (cityId, admin) ->
        if (cityId.isBlank()) flowOf(emptyList())
        else repository.observeStations(cityId = cityId, includeInactive = admin)
      }
      .map<List<Station>, UiState<List<Station>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFlowError(error, "Error observing stations")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val homeReportsState: StateFlow<UiState<List<FuelReport>>> =
    combine(_selectedCityId, _isAdmin, userProfileState) { cityId, admin, profileState ->
      val lowData = (profileState as? UiState.Success)?.data?.lowDataMode ?: true
      Triple(cityId, admin, if (lowData) 25L else 60L)
    }
      .flatMapLatest { (cityId, admin, limitCount) ->
        if (cityId.isBlank()) flowOf(emptyList())
        else repository.observeHomeReports(cityId, includeHiddenForAdmin = admin, limitCount = limitCount)
      }
      .map<List<FuelReport>, UiState<List<FuelReport>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFlowError(error, "Error observing home reports")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val privateChatsState: StateFlow<UiState<List<PrivateChat>>> =
    repository
      .observePrivateChats(currentUserId)
      .map<List<PrivateChat>, UiState<List<PrivateChat>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFlowError(error, "Error observing private chats")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val pendingFlagsState: StateFlow<UiState<List<ReportFlag>>> =
    _isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else repository.observePendingFlags()
      }
      .map<List<ReportFlag>, UiState<List<ReportFlag>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapFlowError(error, "Error observing flags")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  fun selectCity(cityId: String) {
    _selectedCityId.value = cityId
    val profile = (userProfileState.value as? UiState.Success)?.data
    if (profile != null) {
      viewModelScope.launch {
        repository.updateUserPreferences(
          userId = currentUserId,
          selectedCityId = cityId,
          alertsEnabled = profile.alertsEnabled,
          lowDataMode = profile.lowDataMode,
        )
      }
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun publishReport(
    station: Station,
    queueStatusLabel: String,
    fuelAvailable: Boolean = true,
    onSuccess: () -> Unit = {},
  ) {
    val profile = (userProfileState.value as? UiState.Success)?.data
    if (profile?.isBlockedFromCommunity() == true) {
      _feedbackMessage.value = "حسابك مقيد أو محظور حالياً من نشر التقارير. يمكنك مراجعة الإدارة."
      return
    }
    viewModelScope.launch {
      _isSubmitting.value = true
      if (!isOnline.value) {
        offlineReportQueue.enqueue(
          PendingOfflineReport(
            localId = UUID.randomUUID().toString(),
            stationId = station.id,
            stationName = station.name,
            cityId = station.cityId,
            queueStatusLabel = queueStatusLabel,
            createdAtMs = System.currentTimeMillis(),
            fuelAvailable = fuelAvailable,
          )
        )
        _isSubmitting.value = false
        _feedbackMessage.value =
          "لا يوجد اتصال بالإنترنت — تم حفظ التقرير مؤقتاً وسيتم إرساله تلقائياً عند عودة الشبكة."
        onSuccess()
        return@launch
      }

      val result =
        repository.publishReport(
          station = station,
          queueStatusLabel = queueStatusLabel,
          profile = profile,
          fallbackName = userDisplayName,
          fallbackPhotoUrl = userPhotoUrl,
          fuelAvailable = fuelAvailable,
        )
      _isSubmitting.value = false
      result
        .onSuccess {
          _feedbackMessage.value =
            if (fuelAvailable) "شكراً لك! تم نشر التقرير في الرئيسية والمحادثة العامة."
            else "تم نشر تنبيه نفاد البنزين في الرئيسية والمحادثة العامة."
          onSuccess()
        }
        .onFailure { err ->
          if (isTransientNetworkError(err)) {
            offlineReportQueue.enqueue(
              PendingOfflineReport(
                localId = UUID.randomUUID().toString(),
                stationId = station.id,
                stationName = station.name,
                cityId = station.cityId,
                queueStatusLabel = queueStatusLabel,
                createdAtMs = System.currentTimeMillis(),
                fuelAvailable = fuelAvailable,
              )
            )
            _feedbackMessage.value =
              "تعذر الإرسال لضعف الشبكة — تم حفظ التقرير للمحاولة التلقائية."
            onSuccess()
          } else {
            _feedbackMessage.value = err.message ?: friendlyArabicError(err)
          }
        }
    }
  }

  fun confirmReportStatus(report: FuelReport, stillAvailable: Boolean) {
    val profile = (userProfileState.value as? UiState.Success)?.data
    if (profile?.isBlockedFromCommunity() == true) {
      _feedbackMessage.value = "حسابك مقيد حالياً من التفاعل مع التقارير."
      return
    }
    viewModelScope.launch {
      repository
        .confirmReportStatus(report, stillAvailable, profile)
        .onSuccess {
          _feedbackMessage.value =
            if (stillAvailable) "تم تسجيل تأكيدك لتوفر البنزين في ${report.stationName}."
            else "تم تسجيل بلاغك بانتهاء البنزين في ${report.stationName}."
        }
        .onFailure { _feedbackMessage.value = it.message ?: friendlyArabicError(it) }
    }
  }

  fun updateMyProfile(
    displayName: String,
    vehicleType: String,
    googleLinked: Boolean? = null,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isSubmitting.value = true
      val res = repository.updateMyProfile(currentUserId, displayName, vehicleType, googleLinked)
      _isSubmitting.value = false
      res
        .onSuccess {
          _feedbackMessage.value = "تم تحديث بيانات حسابك بنجاح."
          onSuccess()
        }
        .onFailure { _feedbackMessage.value = it.message ?: friendlyArabicError(it) }
    }
  }

  fun retryOfflineQueue() {
    viewModelScope.launch {
      val queue = offlineReportQueue.pendingReports.first()
      val stations = (stationsState.value as? UiState.Success)?.data.orEmpty()
      if (queue.isEmpty()) return@launch
      flushOfflineQueue(queue, stations)
    }
  }

  private suspend fun flushOfflineQueue(
    queue: List<PendingOfflineReport>,
    stations: List<Station>,
  ) {
    val profile = (userProfileState.value as? UiState.Success)?.data
    if (profile?.isBlockedFromCommunity() == true) return
    var sentCount = 0
    for (item in queue) {
      val station =
        stations.firstOrNull { it.id == item.stationId }
          ?: Station(
            id = item.stationId,
            name = item.stationName,
            cityId = item.cityId,
            active = true,
          )
      val res =
        repository.publishReport(
          station = station,
          queueStatusLabel = item.queueStatusLabel,
          profile = profile,
          fallbackName = userDisplayName,
          fallbackPhotoUrl = userPhotoUrl,
          fuelAvailable = item.fuelAvailable,
        )
      if (res.isSuccess) {
        offlineReportQueue.remove(item.localId)
        sentCount++
      }
    }
    if (sentCount > 0) {
      _feedbackMessage.value = "تمت مزامنة وإرسال $sentCount تقرير محفوظ عند عودة الإنترنت."
    }
  }

  private fun isTransientNetworkError(error: Throwable): Boolean {
    val fs =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return fs?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
      fs?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
      error is IOException
  }

  fun flagReport(
    report: FuelReport,
    category: AbuseCategory,
    reason: String,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = repository.flagReport(report, category, reason, userDisplayName)
      _isSubmitting.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تم إرسال البلاغ للمراجعة من الإدارة."
          onSuccess()
        }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun toggleFollowStation(station: Station, follow: Boolean) {
    viewModelScope.launch {
      notificationRepository
        .toggleFollowStation(station, follow)
        .onSuccess {
          _feedbackMessage.value =
            if (follow) "تم تفعيل إشعارات طرمبة ${station.name}."
            else "تم إلغاء متابعة طرمبة ${station.name}."
        }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun markNotificationRead(notificationId: String) {
    viewModelScope.launch { notificationRepository.markNotificationRead(notificationId) }
  }

  fun buildPrivateChatId(otherUserId: String): String =
    repository.buildPrivateChatId(currentUserId, otherUserId)

  fun updatePreferences(alertsEnabled: Boolean, lowDataMode: Boolean) {
    viewModelScope.launch {
      repository
        .updateUserPreferences(
          userId = currentUserId,
          selectedCityId = _selectedCityId.value.takeIf { it.isNotBlank() },
          alertsEnabled = alertsEnabled,
          lowDataMode = lowDataMode,
        )
        .onSuccess {
          if (alertsEnabled) {
            notificationRepository.syncFcmToken()
          }
          _feedbackMessage.value = "تم حفظ الإعدادات بنجاح."
        }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  // --- Admin actions ---

  fun updateAppConfig(
    validityMinutes: Long,
    queueOptions: List<String>,
    privateChatBaseFeeSdg: Long = PricingConstants.BASE_CHAT_FEE_SDG,
    publisherShareSdg: Long = PricingConstants.PUBLISHER_SHARE_SDG,
    exemptionDays: Long = PricingConstants.EXEMPTION_DAYS,
    adCategories: List<String> = AppConfig.DEFAULT_AD_CATEGORIES,
    adPricingSummary: String = "",
    vehicleTypes: List<String> = AppConfig.DEFAULT_VEHICLE_TYPES,
    whatsappTopupEnabled: Boolean = true,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isSubmitting.value = true
      val result =
        repository.updateAppConfig(
          reportValidityMinutes = validityMinutes,
          queueOptions = queueOptions,
          privateChatBaseFeeSdg = privateChatBaseFeeSdg,
          publisherShareSdg = publisherShareSdg,
          exemptionDays = exemptionDays,
          adCategories = adCategories,
          adPricingSummary = adPricingSummary,
          vehicleTypes = vehicleTypes,
          whatsappTopupEnabled = whatsappTopupEnabled,
        )
      _isSubmitting.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تم حفظ إعدادات النظام والتسعير وأنواع المركبات."
          onSuccess()
        }
        .onFailure { _feedbackMessage.value = it.message ?: friendlyArabicError(it) }
    }
  }

  fun moderateReport(reportId: String, status: ModerationStatus, visible: Boolean) {
    viewModelScope.launch {
      repository
        .moderateReport(reportId, status, visible)
        .onSuccess { _feedbackMessage.value = "تم تحديث حالة التقرير: ${status.labelAr}" }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun resolveFlag(flagId: String, status: String) {
    viewModelScope.launch {
      repository
        .resolveFlag(flagId, status)
        .onSuccess { _feedbackMessage.value = "تم تحديث حالة البلاغ." }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun createCity(nameAr: String, nameEn: String, customId: String? = null, onSuccess: () -> Unit = {}) {
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = repository.createCity(nameAr, nameEn, customId)
      _isSubmitting.value = false
      result
        .onSuccess { createdId ->
          _selectedCityId.value = createdId
          _feedbackMessage.value = "تمت إضافة المدينة بنجاح."
          onSuccess()
        }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun toggleCityActive(cityId: String, active: Boolean) {
    viewModelScope.launch {
      repository
        .toggleCityActive(cityId, active)
        .onSuccess { _feedbackMessage.value = if (active) "تم تفعيل المدينة." else "تم إيقاف المدينة." }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun createStation(
    city: City,
    name: String,
    district: String,
    address: String,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = repository.createStation(city, name, district, address)
      _isSubmitting.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تمت إضافة الطرمبة بنجاح."
          onSuccess()
        }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun updateStation(
    stationId: String,
    city: City,
    name: String,
    district: String,
    address: String,
    active: Boolean,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = repository.updateStation(stationId, city, name, district, address, active)
      _isSubmitting.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تم تحديث بيانات الطرمبة."
          onSuccess()
        }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun deleteStation(stationId: String) {
    viewModelScope.launch {
      repository
        .deleteStation(stationId)
        .onSuccess { _feedbackMessage.value = "تم حذف الطرمبة." }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  private fun unwrapFlowError(error: Throwable, logMessage: String): UiState.Error {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w(TAG, logMessage, rootError)
    return UiState.Error(friendlyArabicError(rootError))
  }

  private companion object {
    const val TAG = "BenzeneVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}

class StationDetailViewModel(
  private val repository: BenzeneRepository,
  val currentUserId: String,
  val userDisplayName: String,
  private val stationId: String,
  private val isAdmin: Boolean,
) : ViewModel() {

  private val _isSending = MutableStateFlow(false)
  val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val stationState: StateFlow<UiState<Station?>> =
    repository
      .observeStation(stationId)
      .map<Station?, UiState<Station?>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error)) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val reportsState: StateFlow<UiState<List<FuelReport>>> =
    repository
      .observeStationReports(stationId, includeHiddenForAdmin = isAdmin)
      .map<List<FuelReport>, UiState<List<FuelReport>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error)) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val messagesState: StateFlow<UiState<List<StationMessage>>> =
    repository
      .observeStationMessages(stationId)
      .map<List<StationMessage>, UiState<List<StationMessage>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error)) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun sendMessage(text: String, profile: UserProfile?, onSent: () -> Unit = {}) {
    viewModelScope.launch {
      _isSending.value = true
      val result = repository.sendStationMessage(stationId, text, profile, userDisplayName)
      _isSending.value = false
      result
        .onSuccess { onSent() }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  private fun unwrapError(error: Throwable): UiState.Error {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w("StationDetailVM", "Error observing station", rootError)
    return UiState.Error(friendlyArabicError(rootError))
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PrivateChatViewModel(
  private val repository: BenzeneRepository,
  private val walletRepository: WalletRepository,
  val currentUserId: String,
  val myDisplayName: String,
  val otherUserId: String,
  val otherUserName: String,
  val stationName: String,
) : ViewModel() {

  private val chatId = repository.buildPrivateChatId(currentUserId, otherUserId)

  private val _isSending = MutableStateFlow(false)
  val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

  private val _isUpdatingPhoneConsent = MutableStateFlow(false)
  val isUpdatingPhoneConsent: StateFlow<Boolean> = _isUpdatingPhoneConsent.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val chatState: StateFlow<UiState<PrivateChat?>> =
    walletRepository
      .observePrivateChat(chatId)
      .map<PrivateChat?, UiState<PrivateChat?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(friendlyArabicError(firestoreError ?: error)))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val ownSavedPhone: StateFlow<String> =
    walletRepository
      .observeOwnPrivateContact(currentUserId)
      .map { it?.phoneNumber.orEmpty() }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit("")
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = "",
      )

  // Only subscribes to otherUser's phone_exchange document AFTER both users approve
  val otherSharedPhone: StateFlow<PhoneExchange?> =
    chatState
      .flatMapLatest { state ->
        val chat = (state as? UiState.Success)?.data
        if (chat != null && chat.isBothPhoneApproved()) {
          walletRepository.observeOtherSharedPhone(chatId, otherUserId)
        } else {
          flowOf(null)
        }
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null,
      )

  val messagesState: StateFlow<UiState<List<PrivateMessage>>> =
    repository
      .observePrivateMessages(chatId, currentUserId)
      .map<List<PrivateMessage>, UiState<List<PrivateMessage>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(friendlyArabicError(firestoreError ?: error)))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun sendMessage(text: String, onSent: () -> Unit = {}) {
    viewModelScope.launch {
      _isSending.value = true
      val result =
        repository.sendPrivateMessage(
          otherUserId = otherUserId,
          otherUserName = otherUserName,
          stationName = stationName,
          text = text,
          myDisplayName = myDisplayName,
        )
      _isSending.value = false
      result
        .onSuccess { onSent() }
        .onFailure { _feedbackMessage.value = friendlyArabicError(it) }
    }
  }

  fun respondPhoneConsent(
    consent: PhoneConsentState,
    phoneNumber: String?,
    onDone: () -> Unit = {},
  ) {
    val chat = (chatState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      _isUpdatingPhoneConsent.value = true
      val result = walletRepository.respondPhoneShareConsent(chat, consent, phoneNumber)
      _isUpdatingPhoneConsent.value = false
      result
        .onSuccess {
          _feedbackMessage.value =
            when (consent) {
              PhoneConsentState.APPROVED -> "تم تسجيل موافقتك على مشاركة رقم الهاتف."
              PhoneConsentState.DECLINED -> "تم رفض مشاركة رقم الهاتف حفاظاً على خصوصيتك."
              PhoneConsentState.NONE -> "تم إلغاء طلب مشاركة الرقم."
            }
          onDone()
        }
        .onFailure { _feedbackMessage.value = it.message ?: friendlyArabicError(it) }
    }
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }
}
