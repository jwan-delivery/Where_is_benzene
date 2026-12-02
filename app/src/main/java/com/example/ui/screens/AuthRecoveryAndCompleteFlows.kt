package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.ads.openExternalUrlSafely
import com.example.data.auth.PhoneAuthRepository
import com.example.data.model.AppConfig
import com.example.data.model.PricingConstants
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg
import kotlinx.coroutines.launch

@Composable
fun RecoveryCodeRevealDialog(
  recoveryCode: String,
  title: String = "احفظ رمز الاستعادة الخاص بك",
  subtitle: String = "هذا الرمز يظهر لمرة واحدة فقط ويُستخدم لاستعادة حسابك عند نسيان كلمة المرور دون الحاجة لرسائل SMS.",
  onConfirmedSaved: () -> Unit,
) {
  @Suppress("DEPRECATION")
  val clipboardManager = LocalClipboardManager.current
  var copied by remember { mutableStateOf(false) }
  var acknowledged by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall)

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = recoveryCode,
              style = MaterialTheme.typography.headlineSmall,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("recovery_code_value"),
            )
            OutlinedButton(
              onClick = {
                clipboardManager.setText(AnnotatedString(recoveryCode))
                copied = true
              },
              modifier = Modifier.heightIn(min = 42.dp).testTag("copy_recovery_code_button"),
            ) {
              Icon(
                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = "نسخ الرمز",
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(if (copied) "تم النسخ" else "نسخ الرمز")
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = StatusLowBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "تنبيه مهم: لا تستطيع الإدارة رؤية كلمة مرورك. احفظ هذا الرمز في مكان آمن.",
            style = MaterialTheme.typography.labelSmall,
            color = StatusLowFg,
            modifier = Modifier.padding(10.dp),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = acknowledged,
            onCheckedChange = { acknowledged = it },
            modifier = Modifier.testTag("recovery_saved_checkbox"),
          )
          Text(
            text = "قمت بحفظ رمز الاستعادة في مكان آمن",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmedSaved,
        enabled = acknowledged,
        modifier = Modifier.heightIn(min = 48.dp).testTag("recovery_confirm_continue_button"),
      ) {
        Text("متابعة")
      }
    },
  )
}

@Composable
fun ForgotPasswordDialog(
  phoneAuthRepository: PhoneAuthRepository,
  initialPhone: String,
  onResetSuccess: (newRecoveryCode: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var hasCodeMode by remember { mutableStateOf(true) }
  var phoneInput by remember { mutableStateOf(initialPhone) }
  var recoveryCodeInput by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPasswords by remember { mutableStateOf(false) }
  var supportNote by remember { mutableStateOf("") }

  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var infoText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("استعادة كلمة المرور", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = hasCodeMode,
            onClick = {
              hasCodeMode = true
              errorText = null
              infoText = null
            },
            label = { Text("لديّ رمز الاستعادة") },
          )
          FilterChip(
            selected = !hasCodeMode,
            onClick = {
              hasCodeMode = false
              errorText = null
              infoText = null
            },
            label = { Text("فقدت الرمز") },
          )
        }

        OutlinedTextField(
          value = phoneInput,
          onValueChange = {
            phoneInput = it.take(20)
            errorText = null
          },
          label = { Text("رقم الهاتف المسجل (09...)") },
          leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("forgot_phone_input"),
        )

        if (hasCodeMode) {
          OutlinedTextField(
            value = recoveryCodeInput,
            onValueChange = {
              recoveryCodeInput = it.take(36)
              errorText = null
            },
            label = { Text("رمز الاستعادة أو الرمز المؤقت") },
            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("forgot_recovery_code_input"),
          )

          OutlinedTextField(
            value = newPassword,
            onValueChange = {
              newPassword = it.take(128)
              errorText = null
            },
            label = { Text("كلمة المرور الجديدة") },
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            trailingIcon = {
              IconButton(onClick = { showPasswords = !showPasswords }) {
                Icon(
                  if (showPasswords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = "إظهار أو إخفاء كلمة المرور",
                )
              }
            },
            visualTransformation =
              if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("forgot_new_password_input"),
          )

          OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
              confirmPassword = it.take(128)
              errorText = null
            },
            label = { Text("تأكيد كلمة المرور الجديدة") },
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            visualTransformation =
              if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("forgot_confirm_password_input"),
          )
        } else {
          Text(
            text =
              "بدون رسائل SMS: يمكنك إرسال طلب للإدارة لإصدار رمز استعادة مؤقت صالح لـ ٣٠ دقيقة بعد التحقق من هويتك عبر واتساب الإدارة ${PricingConstants.ADMIN_WHATSAPP_DISPLAY}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = supportNote,
            onValueChange = { supportNote = it.take(200) },
            label = { Text("ملاحظة أو تفاصيل مساعدة للإدارة (اختياري)") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("forgot_admin_note_input"),
          )
        }

        errorText?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        infoText?.let { msg ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusAvailableBg,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(msg, color = StatusAvailableFg, style = MaterialTheme.typography.bodySmall)
              OutlinedButton(
                onClick = {
                  val waMsg =
                    "السلام عليكم إدارة البنزين وين؟\nأحتاج رمز استعادة مؤقت لحساب رقم الهاتف: $phoneInput"
                  openExternalUrlSafely(
                    context,
                    "https://wa.me/${PricingConstants.ADMIN_WHATSAPP_E164}?text=${Uri.encode(waMsg)}",
                  )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
              ) {
                Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("مراسلة الإدارة عبر واتساب")
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (hasCodeMode) {
        Button(
          onClick = {
            errorText = null
            isBusy = true
            scope.launch {
              val res =
                phoneAuthRepository.resetPasswordWithRecoveryCode(
                  rawPhone = phoneInput,
                  recoveryCode = recoveryCodeInput,
                  newPassword = newPassword,
                  confirmNewPassword = confirmPassword,
                )
              isBusy = false
              res
                .onSuccess { authRes -> onResetSuccess(authRes.recoveryCode) }
                .onFailure { err -> errorText = err.message ?: "تعذر إعادة تعيين كلمة المرور." }
            }
          },
          enabled = !isBusy,
          modifier = Modifier.heightIn(min = 48.dp).testTag("forgot_reset_submit_button"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(6.dp))
          }
          Text("إعادة تعيين كلمة المرور")
        }
      } else {
        Button(
          onClick = {
            errorText = null
            infoText = null
            isBusy = true
            scope.launch {
              val res = phoneAuthRepository.requestAdminRecovery(phoneInput, supportNote)
              isBusy = false
              res
                .onSuccess { msg -> infoText = msg }
                .onFailure { err -> errorText = err.message ?: "تعذر إرسال طلب الاستعادة." }
            }
          },
          enabled = !isBusy,
          modifier = Modifier.heightIn(min = 48.dp).testTag("forgot_admin_request_button"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(6.dp))
          }
          Text("طلب رمز استعادة من الإدارة")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) { Text("إغلاق") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompleteGoogleProfileModal(
  initialName: String,
  vehicleTypes: List<String>,
  phoneAuthRepository: PhoneAuthRepository,
  onCompleted: (recoveryCode: String?) -> Unit,
  onSignOut: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val options = remember(vehicleTypes) { vehicleTypes.ifEmpty { AppConfig.DEFAULT_VEHICLE_TYPES } }

  var fullName by remember(initialName) { mutableStateOf(initialName) }
  var phone by remember { mutableStateOf("") }
  var selectedVehicle by remember(options) { mutableStateOf(options.first()) }
  var vehicleExpanded by remember { mutableStateOf(false) }
  var optionalPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPass by remember { mutableStateOf(false) }

  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    title = { Text("استكمال بيانات الحساب", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "لإتمام تفعيل حسابك في «البنزين وين؟»، يرجى إدخال رقم هاتفك ونوع مركبتك (دون التحقق برسالة SMS).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = fullName,
          onValueChange = {
            fullName = it.take(60)
            errorText = null
          },
          label = { Text("الاسم الكامل") },
          leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("complete_profile_name_input"),
        )

        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it.take(20)
            errorText = null
          },
          label = { Text("رقم الهاتف السوداني (09...)") },
          leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("complete_profile_phone_input"),
        )

        ExposedDropdownMenuBox(
          expanded = vehicleExpanded,
          onExpandedChange = { vehicleExpanded = !vehicleExpanded },
        ) {
          OutlinedTextField(
            value = selectedVehicle,
            onValueChange = {},
            readOnly = true,
            label = { Text("نوع المركبة") },
            leadingIcon = { Icon(Icons.Rounded.DirectionsCar, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vehicleExpanded) },
            modifier =
              Modifier.fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .testTag("complete_profile_vehicle_dropdown"),
          )
          ExposedDropdownMenu(
            expanded = vehicleExpanded,
            onDismissRequest = { vehicleExpanded = false },
          ) {
            options.forEach { option ->
              DropdownMenuItem(
                text = { Text(option) },
                onClick = {
                  selectedVehicle = option
                  vehicleExpanded = false
                },
              )
            }
          }
        }

        OutlinedTextField(
          value = optionalPassword,
          onValueChange = {
            optionalPassword = it.take(128)
            errorText = null
          },
          label = { Text("كلمة مرور للدخول بالهاتف (اختياري)") },
          leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
          trailingIcon = {
            IconButton(onClick = { showPass = !showPass }) {
              Icon(
                if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = "إظهار أو إخفاء",
              )
            }
          },
          visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        if (optionalPassword.isNotBlank()) {
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
              confirmPassword = it.take(128)
              errorText = null
            },
            label = { Text("تأكيد كلمة المرور") },
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        errorText?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          errorText = null
          isBusy = true
          scope.launch {
            val res =
              phoneAuthRepository.completeGoogleProfile(
                fullName = fullName,
                rawPhone = phone,
                vehicleType = selectedVehicle,
                optionalPassword = optionalPassword,
                confirmPassword = confirmPassword,
              )
            isBusy = false
            res
              .onSuccess { authRes -> onCompleted(authRes.recoveryCode) }
              .onFailure { err -> errorText = err.message ?: "تعذر حفظ البيانات." }
          }
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("complete_profile_submit_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
        }
        Text("حفظ ومتابعة")
      }
    },
    dismissButton = {
      TextButton(onClick = onSignOut, enabled = !isBusy) {
        Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error)
      }
    },
  )
}
