package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhoneEnabled
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PhoneConsentState
import com.example.data.model.PhoneExchange
import com.example.data.model.PrivateChat
import com.example.data.model.PrivateMessage
import com.example.ui.components.RelativeTimeLabel
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatArabicDateTime
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateChatsListScreen(
  chatsState: UiState<List<PrivateChat>>,
  currentUserId: String,
  onOpenDrawer: () -> Unit,
  onOpenChat: (otherUserId: String, otherUserName: String, stationName: String) -> Unit,
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("تواصل خاص", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("private_chats_drawer")) {
            Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
          }
        },
      )
    }
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      when (chatsState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(chatsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
          }
        }
        is UiState.Success -> {
          val chats = chatsState.data
          if (chats.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Chat,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(48.dp),
                )
                Text("لا توجد محادثات خاصة بعد", style = MaterialTheme.typography.titleLarge)
                Text(
                  text = "يمكنك بدء تواصل خاص مع أي ناشر تقرير بالضغط على زر «تواصل خاص» في الرئيسية بعد دفع الرسوم.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(chats, key = { it.id }) { chat ->
                val otherId = chat.participantIds.firstOrNull { it != currentUserId }.orEmpty()
                val otherName = chat.participantNames[otherId] ?: "مواطن"
                Card(
                  onClick = {
                    if (otherId.isNotBlank()) {
                      onOpenChat(otherId, otherName, chat.stationName)
                    }
                  },
                  shape = RoundedCornerShape(18.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth().testTag("private_chat_card_${chat.id}"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    UserAvatar(photoUrl = null, displayName = otherName, size = 44.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                      )
                      if (chat.stationName.isNotBlank()) {
                        Text(
                          text = "بخصوص: ${chat.stationName}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                      Text(
                        text = chat.lastMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      RelativeTimeLabel(timestamp = chat.updatedAt ?: chat.createdAt)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateChatScreen(
  otherUserId: String,
  otherUserName: String,
  stationName: String,
  currentUserId: String,
  chatState: UiState<PrivateChat?>,
  ownSavedPhone: String,
  otherSharedPhone: PhoneExchange?,
  messagesState: UiState<List<PrivateMessage>>,
  isSending: Boolean,
  isUpdatingPhoneConsent: Boolean,
  onBack: () -> Unit,
  onSendMessage: (String, () -> Unit) -> Unit,
  onRespondPhoneConsent: (PhoneConsentState, String?, () -> Unit) -> Unit,
) {
  var messageText by remember { mutableStateOf("") }
  var showApprovePhoneDialog by remember { mutableStateOf(false) }

  val chat = (chatState as? UiState.Success)?.data
  val myConsent = chat?.consentFor(currentUserId) ?: PhoneConsentState.NONE
  val otherConsent = chat?.consentFor(otherUserId) ?: PhoneConsentState.NONE

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(otherUserName.ifBlank { "محادثة خاصة" }, style = MaterialTheme.typography.titleLarge)
            if (stationName.isNotBlank()) {
              Text(
                text = "طرمبة: $stationName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("private_chat_back")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
          }
        },
      )
    },
    bottomBar = {
      if (chat != null) {
        Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = messageText,
              onValueChange = { messageText = it.take(500) },
              placeholder = { Text("اكتب رسالتك الخاصة...") },
              maxLines = 3,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.weight(1f).testTag("private_chat_input"),
            )
            FilledIconButton(
              onClick = {
                val clean = messageText.trim()
                if (clean.isNotEmpty()) {
                  onSendMessage(clean) { messageText = "" }
                }
              },
              enabled = !isSending && messageText.trim().isNotEmpty(),
              modifier = Modifier.size(50.dp).testTag("private_chat_send"),
            ) {
              if (isSending) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال")
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      // Mutual Phone Sharing Banner (never shown automatically)
      if (chat != null) {
        PhoneShareConsentBanner(
          otherUserName = otherUserName,
          myConsent = myConsent,
          otherConsent = otherConsent,
          otherSharedPhone = otherSharedPhone,
          isBusy = isUpdatingPhoneConsent,
          onApproveClick = { showApprovePhoneDialog = true },
          onDeclineClick = { onRespondPhoneConsent(PhoneConsentState.DECLINED, null) {} },
        )
      }

      when (messagesState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(messagesState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
          }
        }
        is UiState.Success -> {
          val messages = messagesState.data
          if (messages.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Text(
                text = "ابدأ المحادثة الخاصة مع $otherUserName بكتابة رسالة أدناه.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == currentUserId
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                ) {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color =
                      if (isMine) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.widthIn(max = 310.dp).testTag("private_msg_${msg.id}"),
                  ) {
                    Column(
                      modifier = Modifier.padding(12.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)
                      Text(
                        text = formatArabicDateTime(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showApprovePhoneDialog) {
    ApprovePhoneShareDialog(
      initialPhone = ownSavedPhone,
      isBusy = isUpdatingPhoneConsent,
      onDismiss = { showApprovePhoneDialog = false },
      onConfirm = { phone ->
        onRespondPhoneConsent(PhoneConsentState.APPROVED, phone) {
          showApprovePhoneDialog = false
        }
      },
    )
  }
}

@Composable
private fun PhoneShareConsentBanner(
  otherUserName: String,
  myConsent: PhoneConsentState,
  otherConsent: PhoneConsentState,
  otherSharedPhone: PhoneExchange?,
  isBusy: Boolean,
  onApproveClick: () -> Unit,
  onDeclineClick: () -> Unit,
) {
  val context = LocalContext.current

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (myConsent == PhoneConsentState.APPROVED &&
        otherConsent == PhoneConsentState.APPROVED &&
        otherSharedPhone != null
      ) {
        Surface(shape = RoundedCornerShape(12.dp), color = StatusAvailableBg, modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "تمت الموافقة المتبادلة على مشاركة الأرقام",
                style = MaterialTheme.typography.labelSmall,
                color = StatusAvailableFg,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "$otherUserName: ${otherSharedPhone.phoneNumber}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = StatusAvailableFg,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilledIconButton(
                onClick = {
                  val cleanDial = otherSharedPhone.phoneNumber.filter { it.isDigit() || it == '+' }
                  if (cleanDial.isNotEmpty()) {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanDial")))
                    }
                  }
                },
                modifier = Modifier.testTag("dial_shared_phone_button"),
              ) {
                Icon(Icons.Rounded.Call, contentDescription = "اتصال")
              }
              OutlinedButton(
                onClick = onDeclineClick,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 44.dp),
              ) {
                Text("إخفاء")
              }
            }
          }
        }
      } else if (myConsent == PhoneConsentState.DECLINED || otherConsent == PhoneConsentState.DECLINED) {
        Surface(shape = RoundedCornerShape(12.dp), color = StatusEmptyBg, modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusEmptyFg, modifier = Modifier.size(18.dp))
            Text(
              text =
                if (myConsent == PhoneConsentState.DECLINED) "تم رفض مشاركة رقم الهاتف من طرفك."
                else "رفض الطرف الآخر مشاركة رقم الهاتف. تبقى الأرقام مخفية للخصوصية.",
              style = MaterialTheme.typography.bodySmall,
              color = StatusEmptyFg,
              modifier = Modifier.weight(1f),
            )
            if (myConsent == PhoneConsentState.DECLINED && otherConsent != PhoneConsentState.DECLINED) {
              OutlinedButton(
                onClick = onApproveClick,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 40.dp),
              ) {
                Text("موافقة")
              }
            }
          }
        }
      } else if (otherConsent == PhoneConsentState.APPROVED && myConsent == PhoneConsentState.NONE) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.PhoneEnabled, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(
            text = "يرغب $otherUserName في مشاركة أرقام الهاتف معك. هل توافق؟",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onApproveClick,
            enabled = !isBusy,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("approve_phone_share_button"),
          ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("موافقة ومشاركة رقمي")
          }
          OutlinedButton(
            onClick = onDeclineClick,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("decline_phone_share_button"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("رفض")
          }
        }
      } else if (myConsent == PhoneConsentState.APPROVED) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
              text = "وافقت على مشاركة رقمك. لن يظهر الرقم إلا بعد موافقة $otherUserName الصريحة.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onDeclineClick,
            enabled = !isBusy,
            modifier = Modifier.heightIn(min = 44.dp),
          ) {
            Text("إلغاء")
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
              text = "أرقام الهاتف مخفية ولا تُشارك إلا بموافقة صريحة من الطرفين.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.width(8.dp))
          OutlinedButton(
            onClick = onApproveClick,
            enabled = !isBusy,
            modifier = Modifier.heightIn(min = 44.dp).testTag("request_phone_share_button"),
          ) {
            Text("مشاركة رقمي")
          }
        }
      }
    }
  }
}

@Composable
private fun ApprovePhoneShareDialog(
  initialPhone: String,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("موافقة على مشاركة رقم الهاتف") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "لن يظهر رقم هاتفك للطرف الآخر إلا إذا وافق هو أيضاً بشكل صريح. يمكنك إلغاء المشاركة أو رفضها في أي وقت. التطبيق لا يتحقق من الرقم برسالة SMS؛ تأكد أن الرقم يخصك وصحيح قبل مشاركته.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(20)
            error = null
          },
          label = { Text("رقم هاتفك (مثال: 0912345678)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          isError = error != null,
          supportingText = error?.let { { Text(it) } },
          modifier = Modifier.fillMaxWidth().testTag("phone_share_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val clean = phone.trim()
          if (clean.length !in 6..20) {
            error = "يرجى إدخال رقم هاتف صحيح (6 إلى 20 خانة)"
            return@Button
          }
          onConfirm(clean)
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_phone_share_button"),
      ) {
        Text("موافق وأرسل الطلب")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("رفض / إلغاء")
      }
    },
  )
}
