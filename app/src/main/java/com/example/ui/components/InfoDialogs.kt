package com.example.ui.components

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ads.openWhatsAppAdminSupport
import com.example.data.model.AccountStatus
import com.example.data.model.PricingConstants
import com.example.data.model.UserProfile
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg

@Composable
fun OfflineStatusBanner(
  isOnline: Boolean,
  pendingReportsCount: Int,
  onRetrySync: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (isOnline && pendingReportsCount == 0) return

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (!isOnline) StatusEmptyBg else StatusLowBg,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("offline_status_banner"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = if (!isOnline) Icons.Rounded.CloudOff else Icons.Rounded.Sync,
        contentDescription = null,
        tint = if (!isOnline) StatusEmptyFg else StatusLowFg,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text =
            if (!isOnline) "أنت غير متصل بالإنترنت حالياً"
            else "يوجد $pendingReportsCount تقرير بانتظار المزامنة",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = if (!isOnline) StatusEmptyFg else StatusLowFg,
        )
        Text(
          text =
            if (!isOnline) {
              "البيانات الظاهرة مخزنة مؤقتاً وقد تكون قديمة. أي تقرير جديد سيُحفظ ويُرسل عند عودة الشبكة."
            } else {
              "جارٍ إرسال التقارير المحفوظة تلقائياً."
            },
          style = MaterialTheme.typography.bodySmall,
          color = if (!isOnline) StatusEmptyFg else StatusLowFg,
        )
      }
      if (isOnline && pendingReportsCount > 0) {
        TextButton(onClick = onRetrySync, modifier = Modifier.testTag("retry_sync_button")) {
          Text("مزامنة", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
fun SuspendedAccountBanner(
  userProfile: UserProfile?,
  fallbackName: String,
  modifier: Modifier = Modifier,
) {
  val status = userProfile?.accountStatusEnum ?: return
  if (status == AccountStatus.ACTIVE) return

  val context = LocalContext.current
  val bwCode = userProfile.bwUserCode.ifBlank { "BW-000000" }
  val name = userProfile.displayName.ifBlank { fallbackName }
  val isSuspended = status == AccountStatus.SUSPENDED

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isSuspended) StatusEmptyBg else StatusLowBg,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("account_status_banner"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Block,
          contentDescription = null,
          tint = if (isSuspended) StatusEmptyFg else StatusLowFg,
        )
        Text(
          text = if (isSuspended) "الحساب موقوف حالياً" else "الحساب قيد المراجعة",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = if (isSuspended) StatusEmptyFg else StatusLowFg,
        )
      }
      Text(
        text =
          if (isSuspended) {
            "تم إيقاف النشر والمحادثات لهذا الحساب من قبل الإدارة، مع احتفاظك بكامل سجلاتك المالية ورصيد محفظتك (${userProfile.walletBalanceSdg} ج.س)."
          } else {
            "حسابك قيد المراجعة الإدارية حالياً. التزم بدقة تقارير توفر البنزين لتجنب الإيقاف."
          },
        style = MaterialTheme.typography.bodySmall,
        color = if (isSuspended) StatusEmptyFg else StatusLowFg,
      )
      OutlinedButton(
        onClick = { openWhatsAppAdminSupport(context, bwCode, name) },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 42.dp).testTag("suspended_contact_admin_btn"),
      ) {
        Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("تواصل مع الإدارة")
      }
    }
  }
}

@Composable
fun ContactAdminDialog(
  bwUserCode: String,
  userName: String,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("تواصل مع الإدارة", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("يمكنك التواصل مباشرة مع إدارة تطبيق البنزين وين؟ للاستفسارات والشكاوى ومراجعة الحسابات.")
        Text(
          text = "رقم الواتساب الرسمي: ${PricingConstants.ADMIN_WHATSAPP_DISPLAY}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "معرفك: $bwUserCode",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          openWhatsAppAdminSupport(context, bwUserCode, userName)
          onDismiss()
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("open_whatsapp_support_button"),
      ) {
        Text("فتح واتساب الإدارة")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
        Text("إغلاق")
      }
    },
  )
}

@Composable
fun TermsAndPrivacyDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("الشروط والخصوصية", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("١. طبيعة التطبيق", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          "تطبيق «البنزين وين؟» منصة مجتمعية لتبادل معلومات توفر البنزين وحالة الصف في بورتسودان، وليس منصة لبيع الوقود.",
          style = MaterialTheme.typography.bodySmall,
        )
        Text("٢. خصوصية البيانات ورقم الهاتف", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          "يُستخدم رقم الهاتف لتسجيل الدخول ومعرف الحساب الثابت (BW) ولا يتطلب التحقق برسائل SMS. رقم الهاتف المسجل مثبت لحماية الحساب، ولا يُكشف في المحادثات الخاصة إلا بموافقة الطرفين المتبادلة. كما يتم تشفير كلمات المرور ورموز الاستعادة بالكامل ولا تستطيع الإدارة رؤيتها.",
          style = MaterialTheme.typography.bodySmall,
        )
        Text("٣. المحفظة والتواصل الخاص", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          "لا توجد اشتراكات شهرية؛ الدفع يتم فقط عند بدء محادثة خاصة. وتُحفظ السجلات المالية اللازمة للمراجعة المحاسبية بصورة آمنة.",
          style = MaterialTheme.typography.bodySmall,
        )
        Text("٤. دقة التقارير والمراجعة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          "الالتزام بالمصداقية واجب مجتمعي. جميع البلاغات تخضع لمراجعة الإدارة البشرية ولا يتم حظر أي مستخدم آلياً دون قرار إداري.",
          style = MaterialTheme.typography.bodySmall,
        )
        Text("٥. حذف الحساب والبيانات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          "يمكنك طلب حذف حسابك نهائياً في أي وقت من صفحة «حسابي» داخل التطبيق. يُحذف ملفك الشخصي ورقم هاتفك وبيانات دخولك وإشعاراتك، مع الإبقاء على السجلات المالية المجهولة الهوية عند وجود معاملات سابقة فقط.",
          style = MaterialTheme.typography.bodySmall,
        )
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
        Text("موافق")
      }
    },
  )
}
