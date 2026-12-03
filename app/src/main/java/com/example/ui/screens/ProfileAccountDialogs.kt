package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.auth.PhoneAuthRepository
import com.example.data.model.AppConfig
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
  currentName: String,
  currentVehicleType: String,
  vehicleTypes: List<String>,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSave: (displayName: String, vehicleType: String) -> Unit,
) {
  val options =
    remember(vehicleTypes, currentVehicleType) {
      val base = vehicleTypes.ifEmpty { AppConfig.DEFAULT_VEHICLE_TYPES }
      if (currentVehicleType.isNotBlank() && currentVehicleType !in base) base + currentVehicleType
      else base
    }
  var nameInput by remember(currentName) { mutableStateOf(currentName) }
  var selectedVehicle by remember(currentVehicleType, options) {
    mutableStateOf(currentVehicleType.ifBlank { options.first() })
  }
  var vehicleExpanded by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("تعديل بيانات الحساب") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = nameInput,
          onValueChange = {
            nameInput = it.take(60)
            errorText = null
          },
          label = { Text("الاسم الكامل") },
          leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input"),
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
                .testTag("edit_profile_vehicle_dropdown"),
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

        errorText?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanName = nameInput.trim()
          if (cleanName.length !in 2..60) {
            errorText = "الاسم يجب أن يكون بين حرفين و ٦٠ حرفاً."
            return@Button
          }
          onSave(cleanName, selectedVehicle)
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("edit_profile_save_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
        }
        Text("حفظ")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isBusy) { Text("إلغاء") }
    },
  )
}

@Composable
fun ChangePasswordDialog(
  phoneAuthRepository: PhoneAuthRepository,
  onSuccess: (generatedRecoveryCode: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var currentPass by remember { mutableStateOf("") }
  var newPass by remember { mutableStateOf("") }
  var confirmPass by remember { mutableStateOf("") }
  var showPass by remember { mutableStateOf(false) }
  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("تغيير كلمة المرور") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "بعد تغيير كلمة المرور سيتم تجديد جلستك الحالية وإلغاء الجلسات المفتوحة في الأجهزة الأخرى.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = currentPass,
          onValueChange = {
            currentPass = it.take(128)
            errorText = null
          },
          label = { Text("كلمة المرور الحالية (اتركها فارغة إن كانت أول كلمة مرور)") },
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
          modifier = Modifier.fillMaxWidth().testTag("change_pass_current_input"),
        )
        OutlinedTextField(
          value = newPass,
          onValueChange = {
            newPass = it.take(128)
            errorText = null
          },
          label = { Text("كلمة المرور الجديدة") },
          leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
          visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("change_pass_new_input"),
        )
        OutlinedTextField(
          value = confirmPass,
          onValueChange = {
            confirmPass = it.take(128)
            errorText = null
          },
          label = { Text("تأكيد كلمة المرور الجديدة") },
          leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
          visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("change_pass_confirm_input"),
        )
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
            val res = phoneAuthRepository.changePassword(currentPass, newPass, confirmPass)
            isBusy = false
            res
              .onSuccess { generatedCode -> onSuccess(generatedCode) }
              .onFailure { err -> errorText = err.message ?: "تعذر تغيير كلمة المرور." }
          }
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("change_pass_submit_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
        }
        Text("تحديث كلمة المرور")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isBusy) { Text("إلغاء") }
    },
  )
}

@Composable
fun RotateRecoveryCodeDialog(
  phoneAuthRepository: PhoneAuthRepository,
  onNewCodeIssued: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var currentPass by remember { mutableStateOf("") }
  var showPass by remember { mutableStateOf(false) }
  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("توليد رمز استعادة جديد") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "سيتم إلغاء رمز الاستعادة القديم فوراً واستبداله برمز جديد.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = currentPass,
          onValueChange = {
            currentPass = it.take(128)
            errorText = null
          },
          label = { Text("أدخل كلمة مرورك الحالية للتأكيد") },
          leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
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
          modifier = Modifier.fillMaxWidth().testTag("rotate_recovery_password_input"),
        )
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
            val res = phoneAuthRepository.rotateRecoveryCode(currentPass)
            isBusy = false
            res
              .onSuccess { code -> onNewCodeIssued(code) }
              .onFailure { err -> errorText = err.message ?: "تعذر توليد رمز جديد." }
          }
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("rotate_recovery_submit_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
        }
        Text("توليد الآن")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isBusy) { Text("إلغاء") }
    },
  )
}

@Composable
fun DeleteAccountDialog(
  bwCode: String,
  phoneAuthRepository: PhoneAuthRepository,
  onDeleted: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var confirmInput by remember { mutableStateOf("") }
  var currentPasswordInput by remember { mutableStateOf("") }
  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = {
      Text(
        "حذف الحساب نهائياً ($bwCode)",
        color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = StatusEmptyBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              "سيتم حذف حسابك، رقم هاتفك، بيانات الدخول، الإشعارات، وسجل نشاطك الخاص نهائياً. أما السجلات المالية المحاسبية المرتبطة بالمعاملات السابقة فتُحفظ بصورة مجهولة الهوية وفق متطلبات المراجعة.",
            style = MaterialTheme.typography.bodySmall,
            color = StatusEmptyFg,
            modifier = Modifier.padding(12.dp),
          )
        }
        Text(
          text = "أدخل كلمة مرورك الحالية لتأكيد ملكية الحساب. اترك الحقل فارغاً إذا كان حسابك مرتبطاً بـ Google فقط:",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
          value = currentPasswordInput,
          onValueChange = {
            currentPasswordInput = it.take(128)
            errorText = null
          },
          label = { Text("كلمة المرور الحالية") },
          leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("delete_account_password_input"),
        )
        Text(
          text = "للتأكيد النهائي، اكتب كلمة «حذف» في الحقل التالي:",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
          value = confirmInput,
          onValueChange = {
            confirmInput = it.take(20)
            errorText = null
          },
          label = { Text("اكتب: حذف") },
          leadingIcon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_input"),
        )
        errorText?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = confirmInput.trim()
          if (trimmed != "حذف" && !trimmed.equals("DELETE", ignoreCase = true)) {
            errorText = "يرجى كتابة كلمة «حذف» للتأكيد."
            return@Button
          }
          errorText = null
          isBusy = true
          scope.launch {
            val res = phoneAuthRepository.requestAccountDeletion(currentPasswordInput, trimmed)
            isBusy = false
            res
              .onSuccess { onDeleted() }
              .onFailure { err -> errorText = err.message ?: "تعذر حذف الحساب." }
          }
        },
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.heightIn(min = 48.dp).testTag("delete_account_submit_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
        }
        Text("تأكيد حذف الحساب")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isBusy) { Text("إلغاء") }
    },
  )
}
