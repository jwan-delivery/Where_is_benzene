package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ads.openWhatsAppAdvertiseWithUs
import com.example.data.model.AppConfig
import com.example.data.model.PricingConstants
import com.example.data.model.UserProfile
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvertiseWithUsDialog(
  userProfile: UserProfile?,
  fallbackName: String,
  appConfig: AppConfig,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSubmitRequest: (
    adType: String,
    businessName: String,
    requestedDuration: String,
    notes: String,
    onDone: () -> Unit,
  ) -> Unit,
) {
  val context = LocalContext.current
  val categories =
    appConfig.adCategories.ifEmpty { AppConfig.DEFAULT_AD_CATEGORIES }
  val durations = listOf("أسبوع", "أسبوعين", "شهر", "3 أشهر")

  var selectedCategory by remember(categories) { mutableStateOf(categories.first()) }
  var businessName by remember { mutableStateOf("") }
  var selectedDuration by remember { mutableStateOf(durations.first()) }
  var customDuration by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  val bwCode = userProfile?.bwUserCode?.ifBlank { "BW-000000" } ?: "BW-000000"
  val userName = userProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text("أعلن معانا", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "رقم واتساب الإدارة للإعلانات: ${PricingConstants.ADMIN_WHATSAPP_DISPLAY}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "معرف حسابك: $bwCode",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (appConfig.adPricingSummary.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("الباقات المعتمدة من الإدارة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              Text(appConfig.adPricingSummary, style = MaterialTheme.typography.bodySmall)
            }
          }
        }

        Text("نوع الإعلان / التصنيف", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          categories.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat) },
              modifier = Modifier.heightIn(min = 40.dp),
            )
          }
        }

        OutlinedTextField(
          value = businessName,
          onValueChange = {
            businessName = it.take(80)
            error = null
          },
          label = { Text("اسم النشاط التجاري / الجهة") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("advertise_business_input"),
        )

        Text("المدة المطلوبة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          durations.forEach { dur ->
            FilterChip(
              selected = selectedDuration == dur,
              onClick = { selectedDuration = dur },
              label = { Text(dur) },
            )
          }
          FilterChip(
            selected = selectedDuration == "مخصص",
            onClick = { selectedDuration = "مخصص" },
            label = { Text("مخصص") },
          )
        }

        if (selectedDuration == "مخصص") {
          OutlinedTextField(
            value = customDuration,
            onValueChange = { customDuration = it.take(60); error = null },
            label = { Text("اكتب المدة المطلوبة") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(300) },
          label = { Text("ملاحظات إضافية (اختياري)") },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = StatusLowBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "لا يتم نشر الإعلان تلقائياً؛ تُسجّل بيانات طلبك ويُفتح واتساب الإدارة للاتفاق والمراجعة النهائية.",
            style = MaterialTheme.typography.labelSmall,
            color = StatusLowFg,
            modifier = Modifier.padding(10.dp),
          )
        }

        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val finalDuration =
            if (selectedDuration == "مخصص") customDuration.trim() else selectedDuration
          if (businessName.trim().length < 2) {
            error = "يرجى إدخال اسم النشاط التجاري"
            return@Button
          }
          if (finalDuration.isBlank()) {
            error = "يرجى تحديد المدة المطلوبة"
            return@Button
          }
          onSubmitRequest(selectedCategory, businessName.trim(), finalDuration, notes.trim()) {
            openWhatsAppAdvertiseWithUs(
              context = context,
              bwUserCode = bwCode,
              userName = userName,
              adType = selectedCategory,
              businessName = businessName.trim(),
              requestedDuration = finalDuration,
              notes = notes.trim(),
            )
            onDismiss()
          }
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("submit_advertise_whatsapp_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(8.dp))
        }
        Text("إرسال وفتح واتساب")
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
