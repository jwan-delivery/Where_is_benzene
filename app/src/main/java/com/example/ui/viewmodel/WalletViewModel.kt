package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyArabicError
import com.example.data.model.TopUpRequest
import com.example.data.model.UserProfile
import com.example.data.model.WalletLedgerEntry
import com.example.data.repository.UnlockChatResult
import com.example.data.repository.WalletRepository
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
class WalletViewModel(
  private val walletRepository: WalletRepository,
  val currentUserId: String,
  private val isAdminFlow: StateFlow<Boolean>,
) : ViewModel() {

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val ledgerState: StateFlow<UiState<List<WalletLedgerEntry>>> =
    walletRepository
      .observeWalletLedger(currentUserId)
      .map<List<WalletLedgerEntry>, UiState<List<WalletLedgerEntry>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing ledger")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val userTopUpsState: StateFlow<UiState<List<TopUpRequest>>> =
    walletRepository
      .observeTopUpRequests(currentUserId)
      .map<List<TopUpRequest>, UiState<List<TopUpRequest>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing topup requests")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val adminPendingTopUpsState: StateFlow<UiState<List<TopUpRequest>>> =
    isAdminFlow
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else walletRepository.observePendingTopUpsForAdmin()
      }
      .map<List<TopUpRequest>, UiState<List<TopUpRequest>>> { UiState.Success(it) }
      .catch { error -> emit(unwrapError(error, "Error observing admin pending topups")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun unlockPrivateChat(
    recipientId: String,
    recipientName: String,
    stationName: String,
    reportId: String?,
    idempotencyKey: String,
    onUnlocked: (UnlockChatResult) -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        walletRepository.unlockPrivateChat(
          recipientId = recipientId,
          recipientName = recipientName,
          stationName = stationName,
          reportId = reportId,
          idempotencyKey = idempotencyKey,
        )
      _isBusy.value = false
      result
        .onSuccess { res ->
          if (!res.alreadyUnlocked && res.paidFeeSdg > 0L) {
            _feedbackMessage.value = "تم خصم ${res.paidFeeSdg} ج.س وتفعيل المحادثة الخاصة."
          }
          onUnlocked(res)
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun createPendingTopUpRequest(
    profile: UserProfile?,
    fallbackName: String,
    requestedAmountSdg: Long,
    onCreated: (String) -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        walletRepository.createPendingTopUpRequest(profile, fallbackName, requestedAmountSdg)
      _isBusy.value = false
      result
        .onSuccess { reqId ->
          _feedbackMessage.value =
            "تم تسجيل طلب شحن معلّق. أرسل إثبات الدفع عبر واتساب ليتم التحقق وإضافة الرصيد من الإدارة."
          onCreated(reqId)
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun adminApproveTopUp(
    request: TopUpRequest,
    approvedAmountSdg: Long,
    adminNote: String,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = walletRepository.adminApproveTopUp(request, approvedAmountSdg, adminNote)
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تمت إضافة $approvedAmountSdg ج.س لمحفظة ${request.userName}."
          onDone()
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun adminRejectTopUp(requestId: String, adminNote: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = walletRepository.adminRejectTopUp(requestId, adminNote)
      _isBusy.value = false
      result
        .onSuccess {
          _feedbackMessage.value = "تم رفض طلب الشحن."
          onDone()
        }
        .onFailure { err ->
          _feedbackMessage.value = err.message ?: friendlyArabicError(err)
        }
    }
  }

  fun adminCreditByBwCode(
    bwCode: String,
    amountSdg: Long,
    adminNote: String,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = walletRepository.adminCreditByBwCode(bwCode, amountSdg, adminNote)
      _isBusy.value = false
      result
        .onSuccess { msg ->
          _feedbackMessage.value = msg
          onDone()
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
    Log.w("WalletVM", logMessage, rootError)
    return UiState.Error(friendlyArabicError(rootError))
  }
}
