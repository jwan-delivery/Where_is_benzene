package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.auth.PhoneAuthRepository
import com.example.data.auth.SecureSessionStore
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.model.AppConfig
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
  onRecoveryCodeIssued: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val sessionStore = remember(context) { SecureSessionStore(context) }
  val phoneAuthRepository = remember(context) { PhoneAuthRepository(context) }

  var isCheckingAutoSignIn by remember { mutableStateOf(true) }
  var isBusy by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  // 0 = Login with Phone+Password, 1 = Register new account
  var selectedMode by remember { mutableIntStateOf(0) }
  var vehicleTypes by remember { mutableStateOf(AppConfig.DEFAULT_VEHICLE_TYPES) }

  // Shared / Login fields
  var phoneInput by remember { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  // Register-only fields
  var fullNameInput by remember { mutableStateOf("") }
  var confirmPasswordInput by remember { mutableStateOf("") }
  var selectedVehicle by remember { mutableStateOf(AppConfig.DEFAULT_VEHICLE_TYPES.first()) }
  var vehicleExpanded by remember { mutableStateOf(false) }

  var showForgotDialog by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    launch {
      val remoteVehicles = phoneAuthRepository.fetchPublicVehicleTypes()
      vehicleTypes = remoteVehicles
      if (selectedVehicle !in remoteVehicles && remoteVehicles.isNotEmpty()) {
        selectedVehicle = remoteVehicles.first()
      }
    }
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isCheckingAutoSignIn = false
        onAuthSuccess()
      },
      onUnauthenticated = { isCheckingAutoSignIn = false },
      scope = scope,
      sessionStore = sessionStore,
    )
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
              )
          )
        )
        .systemBarsPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 560.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Card(
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_portsudan_banner),
          contentDescription = "صورة توضيحية لمحطة وقود في بورتسودان",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxWidth().height(145.dp),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineLarge,
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
        )
        Text(
          text = stringResource(R.string.app_name_en),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "اعرف أماكن توفر البنزين وحالة الصف لحظة بلحظة في بورتسودان.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
              selected = selectedMode == 0,
              onClick = {
                selectedMode = 0
                errorMessage = null
              },
              shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
              modifier = Modifier.testTag("auth_tab_login"),
            ) {
              Text("تسجيل الدخول", fontWeight = FontWeight.Bold)
            }
            SegmentedButton(
              selected = selectedMode == 1,
              onClick = {
                selectedMode = 1
                errorMessage = null
              },
              shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
              modifier = Modifier.testTag("auth_tab_register"),
            ) {
              Text("حساب جديد", fontWeight = FontWeight.Bold)
            }
          }

          if (selectedMode == 1) {
            OutlinedTextField(
              value = fullNameInput,
              onValueChange = {
                fullNameInput = it.take(60)
                errorMessage = null
              },
              label = { Text("الاسم الكامل") },
              leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("register_name_input"),
            )
          }

          OutlinedTextField(
            value = phoneInput,
            onValueChange = {
              phoneInput = it.take(20)
              errorMessage = null
            },
            label = { Text("رقم الهاتف (مثال: 0912345678)") },
            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_phone_input"),
          )

          if (selectedMode == 1) {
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
                trailingIcon = {
                  ExposedDropdownMenuDefaults.TrailingIcon(expanded = vehicleExpanded)
                },
                modifier =
                  Modifier.fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("register_vehicle_dropdown"),
              )
              ExposedDropdownMenu(
                expanded = vehicleExpanded,
                onDismissRequest = { vehicleExpanded = false },
              ) {
                vehicleTypes.forEach { option ->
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
          }

          OutlinedTextField(
            value = passwordInput,
            onValueChange = {
              passwordInput = it.take(128)
              errorMessage = null
            },
            label = { Text("كلمة المرور") },
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            trailingIcon = {
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  imageVector =
                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = "إظهار أو إخفاء كلمة المرور",
                )
              }
            },
            visualTransformation =
              if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
          )

          if (selectedMode == 1) {
            OutlinedTextField(
              value = confirmPasswordInput,
              onValueChange = {
                confirmPasswordInput = it.take(128)
                errorMessage = null
              },
              label = { Text("تأكيد كلمة المرور") },
              leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
              visualTransformation =
                if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("register_confirm_password_input"),
            )
            Text(
              text = "لا يتم التحقق من ملكية رقم الهاتف برسالة SMS في هذه النسخة. أدخل رقمك الذي تملكه وتستخدمه بنفسك؛ رمز الاستعادة مخصص لكلمة المرور ولا يثبت ملكية الرقم.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier.testTag("auth_forgot_password_button"),
              ) {
                Text("نسيت كلمة المرور؟")
              }
            }
          }

          errorMessage?.let { msg ->
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = msg,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          Button(
            onClick = {
              errorMessage = null
              isBusy = true
              scope.launch {
                if (selectedMode == 0) {
                  val res = phoneAuthRepository.loginWithPhone(phoneInput, passwordInput)
                  isBusy = false
                  res
                    .onSuccess { onAuthSuccess() }
                    .onFailure { err -> errorMessage = err.message ?: "تعذر تسجيل الدخول." }
                } else {
                  val res =
                    phoneAuthRepository.registerWithPhone(
                      fullName = fullNameInput,
                      rawPhone = phoneInput,
                      vehicleType = selectedVehicle,
                      password = passwordInput,
                      confirmPassword = confirmPasswordInput,
                    )
                  isBusy = false
                  res
                    .onSuccess { authRes ->
                      authRes.recoveryCode?.let { code -> onRecoveryCodeIssued(code) }
                      onAuthSuccess()
                    }
                    .onFailure { err -> errorMessage = err.message ?: "تعذر إنشاء الحساب." }
                }
              }
            },
            enabled = !isBusy && !isCheckingAutoSignIn,
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("auth_submit_button"),
          ) {
            if (isBusy || isCheckingAutoSignIn) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
              Spacer(Modifier.width(8.dp))
              Text(if (selectedMode == 0) "جاري الدخول..." else "جاري إنشاء الحساب...")
            } else {
              Text(
                text = if (selectedMode == 0) "تسجيل الدخول" else "إنشاء الحساب",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
              text = "أو",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
          }

          OutlinedButton(
            onClick = {
              errorMessage = null
              isBusy = true
              onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                  isBusy = false
                  onAuthSuccess()
                },
                onAuthError = { msg ->
                  isBusy = false
                  errorMessage = msg
                },
                scope = scope,
                onAuthCancelled = { isBusy = false },
                sessionStore = sessionStore,
              )
            },
            enabled = !isBusy && !isCheckingAutoSignIn,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("google_sign_in_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.VerifiedUser,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "الدخول بحساب Google (اختياري)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      Text(
        text = "تطبيق مجتمعي مجاني — جلستك تبقى محفوظة بأمان حتى تسجّل الخروج.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }

  if (showForgotDialog) {
    ForgotPasswordDialog(
      phoneAuthRepository = phoneAuthRepository,
      initialPhone = phoneInput,
      onResetSuccess = { newCode ->
        showForgotDialog = false
        newCode?.let { onRecoveryCodeIssued(it) }
        onAuthSuccess()
      },
      onDismiss = { showForgotDialog = false },
    )
  }
}
