package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.admin.AdminGovernanceRepository
import com.example.data.admin.GeminiModerationService
import com.example.data.firebase.friendlyArabicError
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAuditLog
import com.example.data.model.AiModerationAssessment
import com.example.data.model.FuelReport
import com.example.data.model.RecoveryRequest
import com.example.data.model.ReportFlag
import com.example.data.model.TopUpStatus
import com.example.data.model.UserProfile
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
class AdminGovernanceViewModel(
  private val governanceRepository: AdminGovernanceRepository,
  private val geminiModerationService: GeminiModerationService,
  private val isAdminFlow: StateFlow<Boolean>,
) : ViewModel() {

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _analyzingFlagId = MutableStateFlow<String?>(null)
  val analyzingFlagId: StateFlow<String?> = _analyzingFlagId.asStateFlow()

  private val _aiAssessments = MutableStateFlow<Map<String, AiModerationAssessment>>(emptyMap())
  val aiAssessments: StateFlow<Map<String, AiModerationAssessment>> = _aiAssessments.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _issuedTempRecovery = MutableStateFlow<Pair<UserProfile, String>?>(null)
  val issuedTempRecovery: StateFlow<Pair<UserProfile, String>?> = _issuedTempRecovery.asStateFlow()

  val allUsersState: StateFlow<UiState<List<UserProfile>>> =
    isAdminFlow
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else governanceRepository.observeAllUsersForAdmin()
      }
      .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing users")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val recoveryRequestsState: StateFlow<UiState<List<RecoveryRequest>>> =
    isAdminFlow
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else governanceRepository.observeRecoveryRequests()
      }
      .map<List<RecoveryRequest>, UiState<List<RecoveryRequest>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing recovery requests")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val auditLogsState: StateFlow<UiState<List<AdminAuditLog>>> =
    isAdminFlow
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else governanceRepository.observeAuditLogs()
      }
      .map<List<AdminAuditLog>, UiState<List<AdminAuditLog>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing audit logs")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun clearIssuedTempRecovery() {
    _issuedTempRecovery.value = null
  }

  fun updateUserAccountStatus(
    targetUser: UserProfile,
    newStatus: AccountStatus,
    reason: String,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = governanceRepository.updateUserAccountStatus(targetUser, newStatus, reason)
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value =
            "تم تحديث حالة حساب ${targetUser.displayName} إلى ${newStatus.labelAr} (مع حفظ السجل المالي بالكامل)."
          onDone()
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun setUserBan(
    targetUser: UserProfile,
    isBanned: Boolean,
    reason: String,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = governanceRepository.setUserBan(targetUser, isBanned, reason)
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value =
            if (isBanned) "تم حظر ${targetUser.displayName} وإنهاء جلساته النشطة."
            else "تم فك حظر حساب ${targetUser.displayName}."
          onDone()
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun issueTempRecoveryCode(targetUser: UserProfile) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = governanceRepository.issueTempRecoveryCode(targetUser.id)
      _isBusy.value = false
      result
        .onSuccess { code ->
          _issuedTempRecovery.value = targetUser to code
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun resolveRecoveryRequest(
    requestId: String,
    newStatus: TopUpStatus,
    adminNote: String,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = governanceRepository.resolveRecoveryRequest(requestId, newStatus, adminNote)
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تم تحديث حالة طلب الاستعادة."
          onDone()
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun setUserAdminRole(targetUser: UserProfile, grantAdmin: Boolean) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        governanceRepository.grantOrRevokeAdminClaim(
          targetUserId = targetUser.id,
          targetUserName = targetUser.displayName,
          grantAdmin = grantAdmin,
        )
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value =
            if (grantAdmin) "تم منح صلاحية الإدارة لـ ${targetUser.displayName}."
            else "تم سحب صلاحية الإدارة من ${targetUser.displayName}."
        }
        .onFailure { err -> _feedbackMessage.value = err.message ?: friendlyArabicError(err) }
    }
  }

  fun logAdminAction(
    actionType: String,
    targetCollection: String,
    targetId: String,
    summaryAr: String,
    affectedData: String = "",
  ) {
    viewModelScope.launch {
      governanceRepository.writeAuditLog(
        actionType = actionType,
        targetCollection = targetCollection,
        targetId = targetId,
        summaryAr = summaryAr,
        affectedData = affectedData,
      )
    }
  }

  /**
   * Uses Gemini (gemini-3.8-flash via Firebase AI Logic) strictly as an advisory triage helper
   * for human admins reviewing flagged content. Never auto-bans any user.
   */
  fun analyzeFlagWithGemini(flag: ReportFlag, report: FuelReport?) {
    viewModelScope.launch {
      _analyzingFlagId.value = flag.id
      val result = geminiModerationService.assessFlaggedContent(flag, report)
      _analyzingFlagId.value = null
      result
        .onSuccess { assessment ->
          _aiAssessments.value = _aiAssessments.value + (flag.id to assessment)
          _feedbackMessage.value = "تم تحليل البلاغ استشارياً بواسطة Gemini — القرار النهائي بيد الإدارة."
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  private fun unwrapError(error: Throwable, logMessage: String): UiState.Error {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w("AdminGovVM", logMessage, rootError)
    return UiState.Error(friendlyArabicError(rootError))
  }
}
