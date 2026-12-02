package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.admin.AdminGovernanceRepository
import com.example.data.ads.AdsRepository
import com.example.data.firebase.friendlyArabicError
import com.example.data.model.AdItem
import com.example.data.model.AdMediaType
import com.example.data.model.AdRequest
import com.example.data.model.AdRequestStatus
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AdsViewModel(
  private val adsRepository: AdsRepository,
  private val adminGovernanceRepository: AdminGovernanceRepository,
  val currentUserId: String,
  private val isAdminFlow: StateFlow<Boolean>,
) : ViewModel() {

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _isUploadingMedia = MutableStateFlow(false)
  val isUploadingMedia: StateFlow<Boolean> = _isUploadingMedia.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val activeAdsState: StateFlow<UiState<List<AdItem>>> =
    adsRepository
      .observeActiveAds()
      .map<List<AdItem>, UiState<List<AdItem>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing active ads")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val userAdRequestsState: StateFlow<UiState<List<AdRequest>>> =
    adsRepository
      .observeUserAdRequests(currentUserId)
      .map<List<AdRequest>, UiState<List<AdRequest>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing user ad requests")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val adminAllAdsState: StateFlow<UiState<List<AdItem>>> =
    isAdminFlow
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else adsRepository.observeAllAdsForAdmin()
      }
      .map<List<AdItem>, UiState<List<AdItem>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing admin ads")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val adminAdRequestsState: StateFlow<UiState<List<AdRequest>>> =
    isAdminFlow
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else adsRepository.observeAllAdRequestsForAdmin()
      }
      .map<List<AdRequest>, UiState<List<AdRequest>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing admin ad requests")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun trackAdView(adId: String) {
    viewModelScope.launch { adsRepository.recordAdMetric(adId, isClick = false) }
  }

  fun trackAdClick(adId: String) {
    viewModelScope.launch { adsRepository.recordAdMetric(adId, isClick = true) }
  }

  fun submitAdRequest(
    profile: UserProfile?,
    fallbackName: String,
    adType: String,
    businessName: String,
    requestedDuration: String,
    notes: String,
    onSubmitted: () -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        adsRepository.submitAdRequest(
          profile = profile,
          fallbackName = fallbackName,
          adType = adType,
          businessName = businessName,
          requestedDuration = requestedDuration,
          notes = notes,
        )
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value =
            "تم تسجيل طلب الإعلان قيد المراجعة. أكمل التواصل عبر واتساب الإدارة."
          onSubmitted()
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun uploadAdMedia(
    context: Context,
    uri: Uri,
    mediaType: AdMediaType,
    onUploaded: (String) -> Unit,
  ) {
    viewModelScope.launch {
      _isUploadingMedia.value = true
      val result = adsRepository.uploadAdMedia(context, uri, mediaType)
      _isUploadingMedia.value = false
      result
        .onSuccess { url ->
          _feedbackMessage.value = "تم رفع ملف الوسائط بنجاح."
          onUploaded(url)
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun saveAd(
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
    onSuccess: () -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        adsRepository.saveAd(
          existingId = existingId,
          title = title,
          description = description,
          category = category,
          mediaType = mediaType,
          mediaUrl = mediaUrl,
          thumbnailUrl = thumbnailUrl,
          contactUrl = contactUrl,
          isSponsored = isSponsored,
          sortOrder = sortOrder,
          active = active,
          startAt = startAt,
          endAt = endAt,
        )
      _isBusy.value = false
      result
        .onSuccess { adId ->
          adminGovernanceRepository.writeAuditLog(
            actionType = if (existingId.isNullOrBlank()) "AD_CREATED" else "AD_UPDATED",
            targetCollection = "ads",
            targetId = adId,
            summaryAr = "${if (existingId.isNullOrBlank()) "إضافة" else "تحديث"} إعلان: $title ($category)",
          )
          _feedbackMessage.value = "تم حفظ الإعلان بنجاح."
          onSuccess()
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun toggleAdActive(ad: AdItem, active: Boolean) {
    viewModelScope.launch {
      adsRepository
        .toggleAdActive(ad.id, active)
        .onSuccess {
          adminGovernanceRepository.writeAuditLog(
            actionType = if (active) "AD_ENABLED" else "AD_DISABLED",
            targetCollection = "ads",
            targetId = ad.id,
            summaryAr = "${if (active) "تفعيل" else "إيقاف"} إعلان: ${ad.title}",
          )
          _feedbackMessage.value = if (active) "تم تفعيل الإعلان." else "تم إيقاف الإعلان."
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun deleteAd(ad: AdItem) {
    viewModelScope.launch {
      adsRepository
        .deleteAd(ad.id)
        .onSuccess {
          adminGovernanceRepository.writeAuditLog(
            actionType = "AD_DELETED",
            targetCollection = "ads",
            targetId = ad.id,
            summaryAr = "حذف إعلان: ${ad.title}",
          )
          _feedbackMessage.value = "تم حذف الإعلان."
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun reviewAdRequest(request: AdRequest, status: AdRequestStatus, adminNote: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = adsRepository.reviewAdRequest(request.id, status, adminNote)
      _isBusy.value = false
      result
        .onSuccess {
          adminGovernanceRepository.writeAuditLog(
            actionType = "AD_REQUEST_${status.name}",
            targetCollection = "ad_requests",
            targetId = request.id,
            summaryAr = "تحديث طلب إعلان ${request.businessName} إلى ${status.labelAr}",
            affectedData = adminNote,
          )
          _feedbackMessage.value = "تم تحديث حالة طلب الإعلان: ${status.labelAr}"
          onDone()
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  private fun unwrapError(error: Throwable, logMessage: String): UiState.Error {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w("AdsVM", logMessage, rootError)
    return UiState.Error(friendlyArabicError(rootError))
  }
}
