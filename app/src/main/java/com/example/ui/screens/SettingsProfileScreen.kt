package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.data.auth.PhoneAuthRepository
import com.example.data.auth.linkGoogleAccount
import com.example.data.model.AccountStatus
import com.example.data.model.AppConfig
import com.example.data.model.UserActivity
import com.example.data.model.UserProfile
import com.example.ui.components.SuspendedAccountBanner
import com.example.ui.components.TermsAndPrivacyDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatArabicDateTime
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsProfileScreen(
  userDisplayName: String,
  userPhotoUrl: String?,
  userEmail: String?,
  isAdmin: Boolean,
  appConfig: AppConfig,
  isSubmitting: Boolean,
  followedStationsCount: Int,
  unreadNotificationsCount: Int,
  userProfileState: UiState<UserProfile?>,
  userActivityState: UiState<List<UserActivity>>,
  onOpenDrawer: () -> Unit,
  onOpenWallet: () -> Unit,
  onOpenNotifications: () -> Unit,
  onUpdatePreferences: (alertsEnabled: Boolean, lowDataMode: Boolean) -> Unit,
  onUpdateProfile: (displayName: String, vehicleType: String, googleLinked: Boolean?, onDone: () -> Unit) -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val phoneAuthRepository = remember(context) { PhoneAuthRepository(context) }

  val profile = (userProfileState as? UiState.Success)?.data
  val displayName = profile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName
  val photo = profile?.photoUrl ?: userPhotoUrl
  val bwCode = profile?.bwUserCode?.ifBlank { "جاري التوليد..." } ?: "جاري التوليد..."
  val phoneNumber = profile?.phoneNumber?.ifBlank { "غير مسجل بعد" } ?: "غير مسجل بعد"
  val vehicleType = profile?.vehicleType?.ifBlank { "غير محدد" } ?: "غير محدد"
  val walletBalance = profile?.walletBalanceSdg ?: 0L
  val accountStatus = profile?.accountStatusEnum ?: AccountStatus.ACTIVE
  val alertsEnabled = profile?.alertsEnabled ?: true
  val lowDataMode = profile?.lowDataMode ?: true
  val isGoogleLinked = (profile?.googleLinked == true) || !userEmail.isNullOrBlank()

  var showEditDialog by remember { mutableStateOf(false) }
  var showChangePasswordDialog by remember { mutableStateOf(false) }
  var showRotateRecoveryDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }
  var showTermsPrivacyDialog by remember { mutableStateOf(false) }
  var revealedRecoveryCode by remember { mutableStateOf<String?>(null) }
  var linkStatusMessage by remember { mutableStateOf<String?>(null) }
  var isLinkingGoogle by remember { mutableStateOf(false) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      onUpdatePreferences(true, lowDataMode)
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("حسابي وسجل النشاط", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("profile_drawer_button")) {
            Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SuspendedAccountBanner(userProfile = profile, fallbackName = displayName)
      }

      // Main Identity & Profile Metadata Card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              UserAvatar(photoUrl = photo, displayName = displayName, size = 64.dp)
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (!userEmail.isNullOrBlank()) {
                  Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                      text = bwCode,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp).testTag("profile_bw_code"),
                    )
                  }
                  if (isAdmin) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("مسؤول", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }
            }

            HorizontalDivider()

            ProfileMetaRow(icon = Icons.Rounded.Badge, label = "معرف المستخدم الثابت", value = bwCode)
            ProfileMetaRow(icon = Icons.Rounded.Phone, label = "رقم الهاتف (مثبت)", value = phoneNumber)
            ProfileMetaRow(icon = Icons.Rounded.DirectionsCar, label = "نوع المركبة", value = vehicleType)
            ProfileMetaRow(icon = Icons.Rounded.AccountBalanceWallet, label = "رصيد المحفظة", value = "$walletBalance ج.س")
            ProfileMetaRow(
              icon = Icons.Rounded.VerifiedUser,
              label = "حالة الحساب",
              value = if (profile?.isBanned == true) "محظور" else accountStatus.labelAr,
            )
            ProfileMetaRow(icon = Icons.Rounded.CalendarMonth, label = "تاريخ إنشاء الحساب", value = formatArabicDateTime(profile?.createdAt))

            OutlinedButton(
              onClick = { showEditDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_edit_button"),
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("تعديل الاسم ونوع المركبة")
            }

            OutlinedButton(
              onClick = onOpenWallet,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_open_wallet_button"),
            ) {
              Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("عرض المحفظة وسجل الحركات")
            }

            OutlinedButton(
              onClick = onOpenNotifications,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_open_notifications_button"),
            ) {
              Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("الإشعارات ($unreadNotificationsCount) والطرمبات المتابعة ($followedStationsCount)")
            }
          }
        }
      }

      // Security, Password, Recovery Code, Google Linking
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("الأمان واستعادة الحساب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
              text = "رقم الهاتف مثبت لحماية حسابك ولا يتطلب تحقق SMS. استخدم رمز الاستعادة عند نسيان كلمة المرور.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
              onClick = { showChangePasswordDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_change_password_button"),
            ) {
              Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("تغيير كلمة المرور")
            }

            OutlinedButton(
              onClick = { showRotateRecoveryDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_rotate_recovery_button"),
            ) {
              Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("توليد رمز استعادة جديد")
            }

            if (isGoogleLinked) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusAvailableBg,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StatusAvailableFg, modifier = Modifier.size(18.dp))
                  Text(
                    text = "حساب Google مرتبط بهذا الحساب${if (!userEmail.isNullOrBlank()) " ($userEmail)" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = StatusAvailableFg,
                  )
                }
              }
            } else {
              OutlinedButton(
                onClick = {
                  linkStatusMessage = null
                  isLinkingGoogle = true
                  linkGoogleAccount(
                    context = context,
                    credentialManager = credentialManager,
                    onSuccess = {
                      isLinkingGoogle = false
                      linkStatusMessage = "تم ربط حساب Google بنجاح."
                      onUpdateProfile(displayName, profile?.vehicleType.orEmpty(), true) {}
                    },
                    onError = { msg ->
                      isLinkingGoogle = false
                      linkStatusMessage = msg
                    },
                    scope = scope,
                    onCancelled = { isLinkingGoogle = false },
                  )
                },
                enabled = !isLinkingGoogle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_link_google_button"),
              ) {
                if (isLinkingGoogle) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("ربط حساب Google (اختياري)")
              }
            }

            linkStatusMessage?.let { msg ->
              Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }

      // Alerts & Data Usage Card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("التنبيهات واستهلاك الإنترنت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                  Text("وضع تقليل استهلاك الإنترنت", style = MaterialTheme.typography.titleSmall)
                  Text("تحميل التقارير الأخيرة فقط وإيقاف التشغيل التلقائي للفيديو", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
              Switch(
                checked = lowDataMode,
                onCheckedChange = { onUpdatePreferences(alertsEnabled, it) },
                modifier = Modifier.testTag("low_data_switch"),
              )
            }

            HorizontalDivider()

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column {
                  Text("إشعارات توفر البنزين", style = MaterialTheme.typography.titleSmall)
                  Text("تنبيهات عند نشر تقارير جديدة في الطرمبات المتابعة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
              Switch(
                checked = alertsEnabled,
                onCheckedChange = { checked ->
                  if (
                    checked &&
                      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                      ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                      ) != PackageManager.PERMISSION_GRANTED
                  ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  } else {
                    onUpdatePreferences(checked, lowDataMode)
                  }
                },
                modifier = Modifier.testTag("alerts_switch"),
              )
            }
          }
        }
      }

      // Privacy & Account Deletion Card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("الخصوصية وإدارة الحساب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedButton(
              onClick = { showTermsPrivacyDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_terms_button"),
            ) {
              Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("سياسة الخصوصية وشروط الاستخدام")
            }
            OutlinedButton(
              onClick = { showDeleteAccountDialog = true },
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_delete_account_button"),
            ) {
              Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("حذف الحساب نهائياً")
            }
          }
        }
      }

      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("سجل النشاط", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
      }

      when (userActivityState) {
        is UiState.Loading -> {
          item {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
        }
        is UiState.Error -> {
          item { Text(userActivityState.message, color = MaterialTheme.colorScheme.error) }
        }
        is UiState.Success -> {
          val activities = userActivityState.data
          if (activities.isEmpty()) {
            item {
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "لا يوجد نشاط مسجل بعد. عند نشر تقرير أو إرسال بلاغ سيظهر هنا.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(activities, key = { it.id }) { act ->
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("activity_item_${act.id}"),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(act.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  if (act.detail.isNotBlank()) {
                    Text(act.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(
                    text = formatArabicDateTime(act.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      item {
        OutlinedButton(
          onClick = onSignOut,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sign_out_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
          Spacer(Modifier.width(8.dp))
          Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
        }
      }
    }
  }

  if (showEditDialog) {
    EditProfileDialog(
      currentName = displayName,
      currentVehicleType = profile?.vehicleType.orEmpty(),
      vehicleTypes = appConfig.vehicleTypes,
      isBusy = isSubmitting,
      onDismiss = { showEditDialog = false },
      onSave = { newName, newVehicle ->
        onUpdateProfile(newName, newVehicle, null) { showEditDialog = false }
      },
    )
  }

  if (showChangePasswordDialog) {
    ChangePasswordDialog(
      phoneAuthRepository = phoneAuthRepository,
      onSuccess = { generatedRecovery ->
        showChangePasswordDialog = false
        linkStatusMessage = "تم تحديث كلمة المرور بنجاح."
        if (!generatedRecovery.isNullOrBlank()) {
          revealedRecoveryCode = generatedRecovery
        }
      },
      onDismiss = { showChangePasswordDialog = false },
    )
  }

  if (showRotateRecoveryDialog) {
    RotateRecoveryCodeDialog(
      phoneAuthRepository = phoneAuthRepository,
      onNewCodeIssued = { code ->
        showRotateRecoveryDialog = false
        revealedRecoveryCode = code
      },
      onDismiss = { showRotateRecoveryDialog = false },
    )
  }

  if (showDeleteAccountDialog) {
    DeleteAccountDialog(
      bwCode = bwCode,
      phoneAuthRepository = phoneAuthRepository,
      onDeleted = {
        showDeleteAccountDialog = false
      },
      onDismiss = { showDeleteAccountDialog = false },
    )
  }

  if (showTermsPrivacyDialog) {
    TermsAndPrivacyDialog(onDismiss = { showTermsPrivacyDialog = false })
  }

  revealedRecoveryCode?.let { code ->
    RecoveryCodeRevealDialog(
      recoveryCode = code,
      title = "رمز الاستعادة الجديد",
      onConfirmedSaved = { revealedRecoveryCode = null },
    )
  }
}

@Composable
private fun ProfileMetaRow(icon: ImageVector, label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
      Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
  }
}
