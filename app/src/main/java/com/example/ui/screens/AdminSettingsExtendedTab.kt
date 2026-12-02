package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.model.AppConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSettingsExtendedTab(
  appConfig: AppConfig,
  isSubmitting: Boolean,
  onSaveConfig: (
    validityMinutes: Long,
    queueOptions: List<String>,
    privateChatBaseFeeSdg: Long,
    publisherShareSdg: Long,
    exemptionDays: Long,
    adCategories: List<String>,
    adPricingSummary: String,
    vehicleTypes: List<String>,
    whatsappTopupEnabled: Boolean,
    onSuccess: () -> Unit,
  ) -> Unit,
) {
  var validityText by remember(appConfig.reportValidityMinutes) {
    mutableStateOf(appConfig.reportValidityMinutes.toString())
  }
  var queueOptions by remember(appConfig.queueOptions) {
    mutableStateOf(appConfig.queueOptions.ifEmpty { AppConfig.DEFAULT_QUEUE_OPTIONS })
  }
  var newOptionText by remember { mutableStateOf("") }

  var baseFeeText by remember(appConfig.privateChatBaseFeeSdg) {
    mutableStateOf(appConfig.privateChatBaseFeeSdg.toString())
  }
  var publisherShareText by remember(appConfig.publisherShareSdg) {
    mutableStateOf(appConfig.publisherShareSdg.toString())
  }
  var exemptionDaysText by remember(appConfig.exemptionDays) {
    mutableStateOf(appConfig.exemptionDays.toString())
  }

  var adCategories by remember(appConfig.adCategories) {
    mutableStateOf(appConfig.adCategories.ifEmpty { AppConfig.DEFAULT_AD_CATEGORIES })
  }
  var newCategoryText by remember { mutableStateOf("") }
  var adPricingSummary by remember(appConfig.adPricingSummary) {
    mutableStateOf(appConfig.adPricingSummary)
  }

  var vehicleTypes by remember(appConfig.vehicleTypes) {
    mutableStateOf(appConfig.vehicleTypes.ifEmpty { AppConfig.DEFAULT_VEHICLE_TYPES })
  }
  var newVehicleTypeText by remember { mutableStateOf("") }
  var whatsappTopupEnabled by remember(appConfig.whatsappTopupEnabled) {
    mutableStateOf(appConfig.whatsappTopupEnabled)
  }

  var errorText by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 1. Report Validity
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("صلاحية التقارير (بالدقائق)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(15L, 30L, 60L, 120L, 180L).forEach { mins ->
            FilterChip(
              selected = validityText.toLongOrNull() == mins,
              onClick = { validityText = mins.toString() },
              label = { Text("$mins د") },
            )
          }
        }
        OutlinedTextField(
          value = validityText,
          onValueChange = { validityText = it.filter { ch -> ch.isDigit() }.take(4) },
          label = { Text("المدة بالدقائق (من 5 إلى 1440)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_validity_minutes_input"),
        )
      }
    }

    // 2. Private Chat Fees & Commission Exemption
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("أسعار التواصل الخاص وإعفاء العمولة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = baseFeeText,
            onValueChange = { baseFeeText = it.filter { ch -> ch.isDigit() }.take(6) },
            label = { Text("السعر الأساسي (ج.س)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = publisherShareText,
            onValueChange = { publisherShareText = it.filter { ch -> ch.isDigit() }.take(6) },
            label = { Text("نصيب الناشر (ج.س)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        val baseParsed = baseFeeText.toLongOrNull() ?: 0L
        val pubParsed = publisherShareText.toLongOrNull() ?: 0L
        Text(
          text = "عمولة التطبيق المحسوبة: ${(baseParsed - pubParsed).coerceAtLeast(0L)} ج.س",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
          value = exemptionDaysText,
          onValueChange = { exemptionDaysText = it.filter { ch -> ch.isDigit() }.take(2) },
          label = { Text("مدة إعفاء العمولة بعد نشر تقرير ناجح (أيام)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 3. Editable Queue Options
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("خيارات سؤال «الصف كيف؟»", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          TextButton(onClick = { queueOptions = AppConfig.DEFAULT_QUEUE_OPTIONS }) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("الافتراضي")
          }
        }
        EditableChipList(
          items = queueOptions,
          onRemove = { opt -> if (queueOptions.size > 1) queueOptions = queueOptions.filterNot { it == opt } },
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newOptionText,
            onValueChange = { newOptionText = it.take(40) },
            label = { Text("إضافة خيار صف جديد") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("admin_new_queue_option_input"),
          )
          Button(
            onClick = {
              val clean = newOptionText.trim()
              if (clean.isNotBlank() && !queueOptions.contains(clean) && queueOptions.size < 10) {
                queueOptions = queueOptions + clean
                newOptionText = ""
              }
            },
            modifier = Modifier.heightIn(min = 52.dp),
          ) { Text("إضافة") }
        }
      }
    }

    // 4. Editable Ad Categories & Admin-defined Ad Pricing
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("تصنيفات الإعلانات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          TextButton(onClick = { adCategories = AppConfig.DEFAULT_AD_CATEGORIES }) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("الافتراضي")
          }
        }
        EditableChipList(
          items = adCategories,
          onRemove = { cat -> if (adCategories.size > 1) adCategories = adCategories.filterNot { it == cat } },
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newCategoryText,
            onValueChange = { newCategoryText = it.take(40) },
            label = { Text("إضافة تصنيف إعلاني") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("admin_new_ad_category_input"),
          )
          Button(
            onClick = {
              val clean = newCategoryText.trim()
              if (clean.isNotBlank() && !adCategories.contains(clean) && adCategories.size < 12) {
                adCategories = adCategories + clean
                newCategoryText = ""
              }
            },
            modifier = Modifier.heightIn(min = 52.dp),
          ) { Text("إضافة") }
        }

        OutlinedTextField(
          value = adPricingSummary,
          onValueChange = { adPricingSummary = it.take(500) },
          label = { Text("باقات وأسعار الإعلانات المعتمدة (اختياري — تُعرض في أعلن معانا)") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("admin_ad_pricing_input"),
        )
      }
    }

    // 5. Editable Vehicle Types (used in registration & profile)
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("أنواع المركبات في التسجيل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          TextButton(onClick = { vehicleTypes = AppConfig.DEFAULT_VEHICLE_TYPES }) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("الافتراضي")
          }
        }
        EditableChipList(
          items = vehicleTypes,
          onRemove = { item -> if (vehicleTypes.size > 1) vehicleTypes = vehicleTypes.filterNot { it == item } },
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newVehicleTypeText,
            onValueChange = { newVehicleTypeText = it.take(40) },
            label = { Text("إضافة نوع مركبة") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("admin_new_vehicle_type_input"),
          )
          Button(
            onClick = {
              val clean = newVehicleTypeText.trim()
              if (clean.isNotBlank() && !vehicleTypes.contains(clean) && vehicleTypes.size < 16) {
                vehicleTypes = vehicleTypes + clean
                newVehicleTypeText = ""
              }
            },
            modifier = Modifier.heightIn(min = 52.dp),
          ) { Text("إضافة") }
        }
      }
    }

    // 6. WhatsApp Top-up Gate (Play Payments Policy Control)
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("إتاحة طلب شحن المحفظة عبر واتساب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(
            text = "تعمل في نسخ التجربة والاختبار فقط؛ في نسخة Google Play Release يتم تعطيل الدفع الخارجي تلقائياً لحين تفعيل Google Play Billing.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
          checked = whatsappTopupEnabled,
          onCheckedChange = { whatsappTopupEnabled = it },
          modifier = Modifier.testTag("admin_whatsapp_topup_switch"),
        )
      }
    }

    errorText?.let {
      Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }

    Button(
      onClick = {
        val mins = validityText.toLongOrNull()
        val base = baseFeeText.toLongOrNull()
        val pub = publisherShareText.toLongOrNull()
        val days = exemptionDaysText.toLongOrNull()
        when {
          mins == null || mins !in 5L..1440L -> errorText = "أدخل مدة صلاحية بين 5 و 1440 دقيقة"
          base == null || base !in 100L..100_000L -> errorText = "أدخل سعراً أساسياً صحيحاً للتواصل الخاص"
          pub == null || pub !in 0L..base -> errorText = "نصيب الناشر يجب ألا يتجاوز السعر الأساسي"
          days == null || days !in 0L..90L -> errorText = "أدخل مدة إعفاء بين 0 و 90 يوماً"
          else -> {
            errorText = null
            onSaveConfig(
              mins,
              queueOptions,
              base,
              pub,
              days,
              adCategories,
              adPricingSummary,
              vehicleTypes,
              whatsappTopupEnabled,
            ) {}
          }
        }
      },
      enabled = !isSubmitting,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("admin_save_config_button"),
    ) {
      if (isSubmitting) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
      }
      Text("حفظ الإعدادات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(16.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableChipList(items: List<String>, onRemove: (String) -> Unit) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items.forEach { option ->
      Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
          modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(option, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
          if (items.size > 1) {
            IconButton(onClick = { onRemove(option) }, modifier = Modifier.size(28.dp)) {
              Icon(Icons.Rounded.Close, contentDescription = "حذف $option", modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}
