package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.RecoveryRequest
import com.example.data.model.TopUpStatus
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatArabicDateTime
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUsersTab(
  usersState: UiState<List<UserProfile>>,
  recoveryRequestsState: UiState<List<RecoveryRequest>>,
  issuedTempRecovery: Pair<UserProfile, String>?,
  isBusy: Boolean,
  onUpdateStatus: (UserProfile, AccountStatus, String, () -> Unit) -> Unit,
  onSetUserBan: (UserProfile, Boolean, String, () -> Unit) -> Unit,
  onIssueTempRecoveryCode: (UserProfile) -> Unit,
  onResolveRecoveryRequest: (String, TopUpStatus, String, () -> Unit) -> Unit,
  onClearIssuedTempRecovery: () -> Unit,
  onSetAdminRole: (UserProfile, Boolean) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var pendingActionUser by remember { mutableStateOf<Pair<UserProfile, AccountStatus>?>(null) }
  var pendingBanAction by remember { mutableStateOf<Pair<UserProfile, Boolean>?>(null) }
  var actionReason by remember { mutableStateOf("") }

  @Suppress("DEPRECATION")
  val clipboardManager = LocalClipboardManager.current
  var copiedTempCode by remember(issuedTempRecovery) { mutableStateOf(false) }

  val pendingRequests =
    ((recoveryRequestsState as? UiState.Success)?.data.orEmpty()).filter {
      it.statusEnum == TopUpStatus.PENDING
    }

  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it.take(60) },
      placeholder = { Text("ابحث بالاسم، الهاتف، نوع المركبة، أو BW-123456...") },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_users_search_input"),
    )

    when (usersState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(usersState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
      }
      is UiState.Success -> {
        val allUsers = usersState.data
        val filtered =
          remember(allUsers, searchQuery) {
            val q = searchQuery.trim()
            allUsers.filter { user ->
              q.isBlank() ||
                user.displayName.contains(q, ignoreCase = true) ||
                user.bwUserCode.contains(q, ignoreCase = true) ||
                user.phoneNumber.contains(q, ignoreCase = true) ||
                user.vehicleType.contains(q, ignoreCase = true) ||
                user.id.contains(q, ignoreCase = true)
            }
          }

        LazyColumn(
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (pendingRequests.isNotEmpty()) {
            item(key = "recovery_requests_header") {
              Text(
                text = "طلبات استعادة الحساب (${pendingRequests.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            items(pendingRequests, key = { "rec_${it.id}" }) { req ->
              val matchedUser = allUsers.firstOrNull { it.id == req.targetUserId }
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StatusLowBg.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, StatusLowFg.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("admin_recovery_req_${req.id}"),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "طلب استعادة: ${req.targetUserName.ifBlank { "مستخدم" }} (${req.targetBwCode.ifBlank { "—" }})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text("الهاتف: ${req.displayPhone}", style = MaterialTheme.typography.bodySmall)
                  if (req.note.isNotBlank()) {
                    Text("ملاحظة المستخدم: ${req.note}", style = MaterialTheme.typography.bodySmall)
                  }
                  Text(
                    text = "بتاريخ: ${formatArabicDateTime(req.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    if (matchedUser != null) {
                      Button(
                        onClick = { onIssueTempRecoveryCode(matchedUser) },
                        enabled = !isBusy,
                        modifier = Modifier.heightIn(min = 40.dp),
                      ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إصدار رمز مؤقت 30 د")
                      }
                    }
                    OutlinedButton(
                      onClick = {
                        onResolveRecoveryRequest(req.id, TopUpStatus.APPROVED, "تمت المعالجة من الإدارة") {}
                      },
                      enabled = !isBusy,
                      modifier = Modifier.heightIn(min = 40.dp),
                    ) { Text("تم الحل") }
                    OutlinedButton(
                      onClick = {
                        onResolveRecoveryRequest(req.id, TopUpStatus.REJECTED, "تعذر التحقق") {}
                      },
                      enabled = !isBusy,
                      modifier = Modifier.heightIn(min = 40.dp),
                    ) { Text("رفض", color = MaterialTheme.colorScheme.error) }
                  }
                }
              }
            }
          }

          item(key = "users_section_header") {
            Text(
              text = "قائمة المستخدمين (${filtered.size}) — كلمات المرور معزولة تماماً",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          items(filtered, key = { it.id }) { user ->
            val (bg, fg) =
              when {
                user.isBanned -> StatusEmptyBg to StatusEmptyFg
                user.accountStatusEnum == AccountStatus.ACTIVE -> StatusAvailableBg to StatusAvailableFg
                user.accountStatusEnum == AccountStatus.UNDER_REVIEW -> StatusLowBg to StatusLowFg
                else -> StatusEmptyBg to StatusEmptyFg
              }

            Card(
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("admin_user_card_${user.id}"),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  UserAvatar(photoUrl = user.photoUrl, displayName = user.displayName, size = 42.dp)
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(user.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                      text = "${user.bwUserCode} • الرصيد: ${user.walletBalanceSdg} ج.س",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = "UID: ${user.id}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Surface(shape = RoundedCornerShape(50), color = bg) {
                    Text(
                      text = if (user.isBanned) "محظور" else user.accountStatusEnum.labelAr,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = fg,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                      text = "الهاتف: ${user.phoneNumber.ifBlank { "غير مسجل" }}",
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                      text = "المركبة: ${user.vehicleType.ifBlank { "غير محدد" }}",
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                }

                Text(
                  text = "التسجيل: ${formatArabicDateTime(user.createdAt)} • آخر نشاط: ${formatArabicDateTime(user.lastActiveAt ?: user.updatedAt)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (user.isBanned && user.banReason.isNotBlank()) {
                  Text(
                    text = "سبب الحظر: ${user.banReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                  )
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (user.accountStatusEnum != AccountStatus.ACTIVE) {
                    OutlinedButton(
                      onClick = { pendingActionUser = user to AccountStatus.ACTIVE; actionReason = "" },
                      modifier = Modifier.heightIn(min = 42.dp),
                    ) { Text("تفعيل") }
                  }
                  if (user.accountStatusEnum != AccountStatus.UNDER_REVIEW) {
                    OutlinedButton(
                      onClick = { pendingActionUser = user to AccountStatus.UNDER_REVIEW; actionReason = "" },
                      modifier = Modifier.heightIn(min = 42.dp),
                    ) { Text("مراجعة") }
                  }
                  if (user.accountStatusEnum != AccountStatus.SUSPENDED) {
                    OutlinedButton(
                      onClick = { pendingActionUser = user to AccountStatus.SUSPENDED; actionReason = "" },
                      modifier = Modifier.heightIn(min = 42.dp),
                    ) {
                      Text("إيقاف النشر", color = MaterialTheme.colorScheme.error)
                    }
                  }
                  OutlinedButton(
                    onClick = { pendingBanAction = user to !user.isBanned; actionReason = "" },
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 42.dp).testTag("admin_ban_user_${user.id}"),
                  ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = if (user.isBanned) "فك الحظر" else "حظر نهائي",
                      color = if (user.isBanned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                  }
                  OutlinedButton(
                    onClick = { onIssueTempRecoveryCode(user) },
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 42.dp).testTag("admin_temp_recovery_${user.id}"),
                  ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("رمز استعادة مؤقت")
                  }
                  OutlinedButton(
                    onClick = { onSetAdminRole(user, true) },
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 42.dp),
                  ) { Text("ترقية لمشرف") }
                }
              }
            }
          }
        }
      }
    }
  }

  pendingActionUser?.let { (user, newStatus) ->
    AlertDialog(
      onDismissRequest = { if (!isBusy) pendingActionUser = null },
      title = { Text("تغيير حالة ${user.displayName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("الحالة الجديدة: ${newStatus.labelAr}")
          if (newStatus == AccountStatus.SUSPENDED) {
            Text(
              text = "ملاحظة: يتم إيقاف النشر والمحادثات فقط مع الاحتفاظ بكامل رصيد المحفظة وسجل الحركات المالية.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          OutlinedTextField(
            value = actionReason,
            onValueChange = { actionReason = it.take(200) },
            label = { Text("سبب الإجراء (يُسجّل في سجل التدقيق)") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateStatus(user, newStatus, actionReason) {
              pendingActionUser = null
            }
          },
          enabled = !isBusy,
          colors =
            if (newStatus == AccountStatus.SUSPENDED)
              ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            else ButtonDefaults.buttonColors(),
        ) {
          Text("تأكيد")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingActionUser = null }, enabled = !isBusy) { Text("إلغاء") }
      },
    )
  }

  pendingBanAction?.let { (user, ban) ->
    AlertDialog(
      onDismissRequest = { if (!isBusy) pendingBanAction = null },
      title = { Text(if (ban) "حظر ${user.displayName}" else "فك حظر ${user.displayName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              if (ban) "سيتم إنهاء جلسة المستخدم فوراً ومنع دخوله للتطبيق، مع حفظ سجلات المحفظة المالية."
              else "سيتم السماح للمستخدم بتسجيل الدخول واستخدام التطبيق مجدداً.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = actionReason,
            onValueChange = { actionReason = it.take(200) },
            label = { Text("السبب (اختياري)") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSetUserBan(user, ban, actionReason) {
              pendingBanAction = null
            }
          },
          enabled = !isBusy,
          colors =
            if (ban) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            else ButtonDefaults.buttonColors(),
        ) {
          Text(if (ban) "تأكيد الحظر" else "فك الحظر")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingBanAction = null }, enabled = !isBusy) { Text("إلغاء") }
      },
    )
  }

  issuedTempRecovery?.let { (user, tempCode) ->
    AlertDialog(
      onDismissRequest = onClearIssuedTempRecovery,
      title = { Text("رمز الاستعادة المؤقت لـ ${user.displayName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "هذا الرمز صالح للاستخدام لمرة واحدة خلال ٣٠ دقيقة فقط. أرسله للمستخدم عبر واتساب بعد التحقق من هويته. لا تستطيع الإدارة رؤية كلمة مرور المستخدم.",
            style = MaterialTheme.typography.bodySmall,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = tempCode,
              style = MaterialTheme.typography.titleLarge,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(14.dp),
            )
          }
          OutlinedButton(
            onClick = {
              clipboardManager.setText(AnnotatedString(tempCode))
              copiedTempCode = true
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              if (copiedTempCode) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (copiedTempCode) "تم النسخ" else "نسخ الرمز المؤقت")
          }
        }
      },
      confirmButton = {
        Button(onClick = onClearIssuedTempRecovery) { Text("تم") }
      },
    )
  }
}
