package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Chat
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.AbuseCategory
import com.example.data.model.AppConfig
import com.example.data.model.FreshnessState
import com.example.data.model.FuelReport
import com.example.data.model.ModerationStatus
import com.example.data.model.PricingConstants
import com.example.data.model.UserProfile
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg
import com.example.ui.theme.StatusUnknownBg
import com.example.ui.theme.StatusUnknownFg
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

@Composable
fun UserAvatar(
  photoUrl: String?,
  displayName: String,
  size: Dp = 40.dp,
  modifier: Modifier = Modifier,
) {
  val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "م"
  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initial,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    if (!photoUrl.isNullOrBlank()) {
      AsyncImage(
        model = photoUrl,
        contentDescription = "صورة $displayName",
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
    }
  }
}

fun queueLabelColors(label: String): Pair<Color, Color> {
  return when {
    label.contains("ما في") || label.contains("لا يوجد") -> StatusAvailableBg to StatusAvailableFg
    label.contains("خفيف") || label.contains("قصير") -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
    label.contains("متوسط") -> StatusLowBg to StatusLowFg
    label.contains("زحمة") || label.contains("طويل") -> StatusEmptyBg to StatusEmptyFg
    else -> StatusUnknownBg to StatusUnknownFg
  }
}

@Composable
fun QueueLabelBadge(label: String, modifier: Modifier = Modifier) {
  val (bg, fg) = queueLabelColors(label)
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.DirectionsCar,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
    }
  }
}

@Composable
fun FreshnessBadge(freshness: FreshnessState, modifier: Modifier = Modifier) {
  val (bg, fg, icon) =
    when (freshness) {
      FreshnessState.RECENT -> Triple(StatusAvailableBg, StatusAvailableFg, Icons.Rounded.CheckCircle)
      FreshnessState.STALE -> Triple(StatusLowBg, StatusLowFg, Icons.Rounded.History)
      FreshnessState.NONE -> Triple(StatusUnknownBg, StatusUnknownFg, Icons.Rounded.Info)
    }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = freshness.labelAr,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
    }
  }
}

@Composable
fun ModerationBadge(status: ModerationStatus, modifier: Modifier = Modifier) {
  val (bg, fg, icon) =
    when (status) {
      ModerationStatus.VERIFIED -> Triple(StatusAvailableBg, StatusAvailableFg, Icons.Rounded.Verified)
      ModerationStatus.FLAGGED -> Triple(StatusEmptyBg, StatusEmptyFg, Icons.Rounded.Warning)
      ModerationStatus.UNVERIFIED -> Triple(StatusUnknownBg, StatusUnknownFg, Icons.Rounded.Info)
      ModerationStatus.HIDDEN,
      ModerationStatus.REJECTED -> Triple(StatusEmptyBg, StatusEmptyFg, Icons.Rounded.Warning)
    }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = status.labelAr,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = fg,
      )
    }
  }
}

fun formatArabicDateTime(timestamp: Timestamp?): String {
  if (timestamp == null) return "—"
  val formatter = SimpleDateFormat("yyyy/MM/dd • hh:mm a", Locale.forLanguageTag("ar"))
  return formatter.format(timestamp.toDate())
}

fun formatRelativeArabicTime(timestamp: Timestamp?): String {
  if (timestamp == null) return "لا توجد معلومات"
  val nowMs = System.currentTimeMillis()
  val diffSec = abs(nowMs - timestamp.toDate().time) / 1000L
  return when {
    diffSec < 60L -> "الآن"
    diffSec < 120L -> "منذ دقيقة"
    diffSec < 3600L -> "منذ ${diffSec / 60L} دقيقة"
    diffSec < 7200L -> "منذ ساعة"
    diffSec < 86400L -> "منذ ${diffSec / 3600L} ساعات"
    diffSec < 172800L -> "منذ يوم"
    else -> "منذ ${diffSec / 86400L} أيام"
  }
}

@Composable
fun RelativeTimeLabel(
  timestamp: Timestamp?,
  modifier: Modifier = Modifier,
  showFullDateTime: Boolean = false,
) {
  val text =
    if (timestamp == null) "لا توجد معلومات"
    else if (showFullDateTime) "${formatRelativeArabicTime(timestamp)} (${formatArabicDateTime(timestamp)})"
    else formatRelativeArabicTime(timestamp)
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.Schedule,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlagReportDialog(
  report: FuelReport,
  isSubmitting: Boolean,
  onDismiss: () -> Unit,
  onSubmit: (AbuseCategory, String) -> Unit,
) {
  val presetReasons =
    listOf(
      "البنزين غير متوفر حالياً",
      "الطرمبة مقفولة",
      "حالة الصف غير صحيحة",
      "محتوى مسيء أو مكرر",
    )
  var selectedCategory by remember { mutableStateOf(AbuseCategory.MISINFORMATION) }
  var reason by remember { mutableStateOf(presetReasons.first()) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Flag,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
        Text("إبلاغ عن مخالفة", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "طرمبة: ${report.stationName} (${report.authorName})",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
        )
        Text("نوع المخالفة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AbuseCategory.entries.forEach { category ->
            FilterChip(
              selected = selectedCategory == category,
              onClick = { selectedCategory = category },
              label = { Text(category.labelAr) },
              modifier = Modifier.heightIn(min = 40.dp).testTag("flag_cat_${category.name}"),
            )
          }
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          presetReasons.forEach { item ->
            FilterChip(
              selected = reason == item,
              onClick = {
                reason = item
                error = null
              },
              label = { Text(item) },
              modifier = Modifier.heightIn(min = 40.dp),
            )
          }
        }
        OutlinedTextField(
          value = reason,
          onValueChange = {
            reason = it.take(240)
            error = null
          },
          label = { Text("سبب البلاغ") },
          minLines = 2,
          maxLines = 3,
          isError = error != null,
          supportingText = error?.let { { Text(it) } },
          modifier = Modifier.fillMaxWidth().testTag("flag_reason_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (reason.trim().length < 2) {
            error = "يرجى كتابة سبب البلاغ"
            return@Button
          }
          onSubmit(selectedCategory, reason)
        },
        enabled = !isSubmitting,
        modifier = Modifier.heightIn(min = 48.dp).testTag("submit_flag_button"),
      ) {
        if (isSubmitting) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(8.dp))
        }
        Text("إرسال للمراجعة")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        enabled = !isSubmitting,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("إلغاء")
      }
    },
  )
}

@Composable
fun UnlockPrivateChatDialog(
  recipientName: String,
  stationName: String,
  userProfile: UserProfile?,
  appConfig: AppConfig = AppConfig(),
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onOpenWalletTopUp: () -> Unit,
  onConfirmPay: (idempotencyKey: String) -> Unit,
) {
  val baseFee = appConfig.privateChatBaseFeeSdg
  val publisherShare = appConfig.publisherShareSdg
  val appCommission = (baseFee - publisherShare).coerceAtLeast(0L)
  val isExempt = userProfile?.isCommissionExemptNow() == true
  val expectedFee = if (isExempt) publisherShare else baseFee
  val commission = if (isExempt) 0L else appCommission
  val balance = userProfile?.walletBalanceSdg ?: 0L
  val hasEnoughBalance = balance >= expectedFee
  val topUpAllowed = BuildConfig.ENABLE_EXTERNAL_WHATSAPP_TOPUP && appConfig.whatsappTopupEnabled
  val idempotencyKey = remember(recipientName, stationName) { UUID.randomUUID().toString() }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Chat,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text("بدء تواصل خاص", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "التواصل مع: $recipientName${if (stationName.isNotBlank()) " ($stationName)" else ""}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "للاستفسار عن تفاصيل توفر البنزين أو التأكد من المعلومة.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("نصيب ناشر التقرير", style = MaterialTheme.typography.bodyMedium)
              Text(
                "$publisherShare ج.س",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("عمولة التطبيق", style = MaterialTheme.typography.bodyMedium)
              Text(
                text = if (isExempt) "0 ج.س (إعفاء ${appConfig.exemptionDays} أيام)" else "$commission ج.س",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color =
                  if (isExempt) StatusAvailableFg else MaterialTheme.colorScheme.onSurface,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                "الإجمالي المطلوب",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                "$expectedFee ج.س",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (hasEnoughBalance) StatusAvailableBg else StatusEmptyBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AccountBalanceWallet,
              contentDescription = null,
              tint = if (hasEnoughBalance) StatusAvailableFg else StatusEmptyFg,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                if (hasEnoughBalance) "رصيدك المتاح: $balance ج.س"
                else "رصيدك الحالي ($balance ج.س) غير كافٍ — يرجى شحن المحفظة",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = if (hasEnoughBalance) StatusAvailableFg else StatusEmptyFg,
            )
          }
        }

        Text(
          text = "يتم التحقق من الإعفاء والرصيد وتنفيذ الخصم عبر الخادم بأمان.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      if (hasEnoughBalance) {
        Button(
          onClick = { onConfirmPay(idempotencyKey) },
          enabled = !isBusy,
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_unlock_chat_button"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
          }
          Text("دفع $expectedFee ج.س وبدء المحادثة")
        }
      } else if (topUpAllowed) {
        Button(
          onClick = {
            onDismiss()
            onOpenWalletTopUp()
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("unlock_topup_button"),
        ) {
          Text("شحن المحفظة عبر واتساب")
        }
      } else {
        Button(
          onClick = {
            onDismiss()
            onOpenWalletTopUp()
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("unlock_wallet_button"),
        ) {
          Text("عرض المحفظة")
        }
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("إلغاء")
      }
    },
  )
}

fun openWhatsAppTopUp(
  context: Context,
  bwUserCode: String,
  userName: String,
  requestedAmountSdg: Long,
): Boolean {
  val message =
    buildString {
      append("السلام عليكم إدارة تطبيق البنزين وين؟\n")
      append("أرغب في شحن المحفظة.\n")
      append("معرف المستخدم: $bwUserCode\n")
      append("الاسم: $userName\n")
      append("المبلغ المطلوب: $requestedAmountSdg ج.س\n")
      append("سأرفق إثبات الدفع الآن.")
    }
  val targetUrl =
    "https://wa.me/${PricingConstants.ADMIN_WHATSAPP_E164}?text=${Uri.encode(message)}"
  if (!targetUrl.startsWith("https://wa.me/${PricingConstants.ADMIN_WHATSAPP_E164}")) {
    return false
  }
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
  return try {
    context.startActivity(intent)
    true
  } catch (_: ActivityNotFoundException) {
    false
  }
}
