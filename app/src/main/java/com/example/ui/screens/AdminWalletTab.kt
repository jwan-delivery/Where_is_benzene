package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.TopUpRequest
import com.example.ui.components.formatArabicDateTime
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg
import com.example.ui.viewmodel.UiState

@Composable
fun AdminWalletTab(
  pendingTopUpsState: UiState<List<TopUpRequest>>,
  isBusy: Boolean,
  onApproveTopUp: (request: TopUpRequest, approvedAmountSdg: Long, adminNote: String, onDone: () -> Unit) -> Unit,
  onRejectTopUp: (requestId: String, adminNote: String, onDone: () -> Unit) -> Unit,
  onCreditByBwCode: (bwCode: String, amountSdg: Long, adminNote: String, onDone: () -> Unit) -> Unit,
) {
  var bwCodeInput by remember { mutableStateOf("BW-") }
  var manualAmountInput by remember { mutableStateOf("") }
  var manualNoteInput by remember { mutableStateOf("") }
  var manualError by remember { mutableStateOf<String?>(null) }

  var approvingRequest by remember { mutableStateOf<TopUpRequest?>(null) }
  var rejectingRequest by remember { mutableStateOf<TopUpRequest?>(null) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    // Manual direct credit by BW-XXXXXX code
    item {
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("شحن رصيد مباشر بمعرف المستخدم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          Text(
            text = "بعد استلام إشعار الدفع والتحقق منه عبر واتساب، أدخل معرف BW الخاص بالمستخدم والمبلغ المراد إضافته.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = bwCodeInput,
            onValueChange = {
              bwCodeInput = it.uppercase().take(12)
              manualError = null
            },
            label = { Text("معرف المستخدم (مثال: BW-123456)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_manual_bw_code_input"),
          )
          OutlinedTextField(
            value = manualAmountInput,
            onValueChange = {
              manualAmountInput = it.filter { ch -> ch.isDigit() }.take(6)
              manualError = null
            },
            label = { Text("المبلغ بالجنيه السوداني") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_manual_amount_input"),
          )
          OutlinedTextField(
            value = manualNoteInput,
            onValueChange = { manualNoteInput = it.take(120) },
            label = { Text("ملاحظة مرجعية (اختياري)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_manual_note_input"),
          )
          if (manualError != null) {
            Text(manualError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
          Button(
            onClick = {
              val normalized = bwCodeInput.trim().uppercase()
              val amount = manualAmountInput.toLongOrNull()
              if (!Regex("^BW-\\d{6}$").matches(normalized)) {
                manualError = "يرجى إدخال معرف صحيح بصيغة BW-123456"
                return@Button
              }
              if (amount == null || amount !in 100L..500_000L) {
                manualError = "أدخل مبلغاً صحيحاً بين 100 و 500,000 ج.س"
                return@Button
              }
              onCreditByBwCode(normalized, amount, manualNoteInput.trim()) {
                manualAmountInput = ""
                manualNoteInput = ""
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("admin_manual_credit_button"),
          ) {
            if (isBusy) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              Spacer(Modifier.width(8.dp))
            } else {
              Icon(Icons.Rounded.AddCircle, contentDescription = null)
              Spacer(Modifier.width(8.dp))
            }
            Text("إضافة الرصيد للمحفظة", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    item { HorizontalDivider() }

    item {
      val pendingCount = (pendingTopUpsState as? UiState.Success)?.data?.size ?: 0
      Text(
        text = "طلبات الشحن المعلقة عبر واتساب ($pendingCount)",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    when (pendingTopUpsState) {
      is UiState.Loading -> {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Text(pendingTopUpsState.message, color = MaterialTheme.colorScheme.error)
        }
      }
      is UiState.Success -> {
        val requests = pendingTopUpsState.data
        if (requests.isEmpty()) {
          item {
            Card(
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "لا توجد طلبات شحن معلقة حالياً.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(requests, key = { it.id }) { req ->
            Card(
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("admin_topup_card_${req.id}"),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(req.userName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                      text = "${req.bwUserCode} • ${formatArabicDateTime(req.createdAt)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Surface(shape = RoundedCornerShape(50), color = StatusLowBg) {
                    Text(
                      text = "قيد المراجعة",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = StatusLowFg,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = StatusAvailableBg.copy(alpha = 0.7f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "المبلغ المطلوب: ${req.requestedAmountSdg} ج.س",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = StatusAvailableFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = { approvingRequest = req },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("admin_approve_topup_${req.id}"),
                  ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اعتماد وشحن")
                  }
                  OutlinedButton(
                    onClick = { rejectingRequest = req },
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 46.dp).testTag("admin_reject_topup_${req.id}"),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("رفض", color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  approvingRequest?.let { req ->
    ApproveTopUpDialog(
      request = req,
      isBusy = isBusy,
      onDismiss = { approvingRequest = null },
      onConfirm = { amount, note ->
        onApproveTopUp(req, amount, note) {
          approvingRequest = null
        }
      },
    )
  }

  rejectingRequest?.let { req ->
    RejectTopUpDialog(
      request = req,
      isBusy = isBusy,
      onDismiss = { rejectingRequest = null },
      onConfirm = { note ->
        onRejectTopUp(req.id, note) {
          rejectingRequest = null
        }
      },
    )
  }
}

@Composable
private fun ApproveTopUpDialog(
  request: TopUpRequest,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (amountSdg: Long, adminNote: String) -> Unit,
) {
  var amountText by remember(request.id) { mutableStateOf(request.requestedAmountSdg.toString()) }
  var noteText by remember(request.id) { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("تأكيد شحن الرصيد") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "المستخدم: ${request.userName} (${request.bwUserCode})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            amountText = it.filter { ch -> ch.isDigit() }.take(6)
            errorText = null
          },
          label = { Text("المبلغ الفعلي المستلم (ج.س)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_confirm_topup_amount_input"),
        )
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it.take(120) },
          label = { Text("ملاحظة مرجعية (اختياري)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        errorText?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amount = amountText.toLongOrNull()
          if (amount == null || amount !in 100L..500_000L) {
            errorText = "أدخل مبلغاً صحيحاً بين 100 و 500,000 ج.س"
            return@Button
          }
          onConfirm(amount, noteText.trim())
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_confirm_approve_topup_btn"),
      ) {
        Text("إضافة الرصيد")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) { Text("إلغاء") }
    },
  )
}

@Composable
private fun RejectTopUpDialog(
  request: TopUpRequest,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (adminNote: String) -> Unit,
) {
  var noteText by remember(request.id) { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("رفض طلب الشحن") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("رفض طلب ${request.userName} (${request.requestedAmountSdg} ج.س)؟")
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it.take(120) },
          label = { Text("سبب الرفض (اختياري)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(noteText.trim()) },
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_confirm_reject_topup_btn"),
      ) {
        Text("تأكيد الرفض")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) { Text("إلغاء") }
    },
  )
}
