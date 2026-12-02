package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdItem
import com.example.data.model.AdMediaType
import com.example.data.model.AdRequest
import com.example.data.model.AdRequestStatus
import com.example.data.model.AppConfig
import com.example.ui.components.formatArabicDateTime
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAdsTab(
  adsState: UiState<List<AdItem>>,
  adRequestsState: UiState<List<AdRequest>>,
  appConfig: AppConfig,
  isBusy: Boolean,
  isUploadingMedia: Boolean,
  onUploadMedia: (Uri, AdMediaType, (String) -> Unit) -> Unit,
  onSaveAd: (
    existingId: String?,
    title: String,
    description: String,
    category: String,
    mediaType: AdMediaType,
    mediaUrl: String,
    thumbnailUrl: String,
    contactUrl: String,
    isSponsored: Boolean,
    sortOrder: Long,
    active: Boolean,
    startAt: Timestamp?,
    endAt: Timestamp?,
    onSuccess: () -> Unit,
  ) -> Unit,
  onToggleAdActive: (AdItem, Boolean) -> Unit,
  onDeleteAd: (AdItem) -> Unit,
  onReviewAdRequest: (AdRequest, AdRequestStatus, String) -> Unit,
) {
  var showEditor by remember { mutableStateOf(false) }
  var editingAd by remember { mutableStateOf<AdItem?>(null) }

  val ads = (adsState as? UiState.Success)?.data.orEmpty()
  val adRequests = (adRequestsState as? UiState.Success)?.data.orEmpty()
  val pendingRequests = adRequests.filter { it.statusEnum == AdRequestStatus.PENDING }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize().testTag("admin_ads_tab"),
  ) {
    item {
      Button(
        onClick = { editingAd = null; showEditor = true },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("admin_new_ad_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("إضافة إعلان جديد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
    }

    if (pendingRequests.isNotEmpty()) {
      item {
        Text(
          text = "طلبات «أعلن معانا» المعلقة (${pendingRequests.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
      items(pendingRequests, key = { "req_${it.id}" }) { req ->
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${req.businessName} • ${req.adType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("مقدم الطلب: ${req.userName} (${req.bwUserCode}) • المدة: ${req.requestedDuration}", style = MaterialTheme.typography.bodySmall)
            if (req.notes.isNotBlank()) {
              Text("ملاحظات: ${req.notes}", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { onReviewAdRequest(req, AdRequestStatus.APPROVED, "تمت الموافقة والتنسيق عبر واتساب") },
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 42.dp),
              ) { Text("موافقة") }
              OutlinedButton(
                onClick = { onReviewAdRequest(req, AdRequestStatus.REJECTED, "مرفوض من الإدارة") },
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 42.dp),
              ) { Text("رفض", color = MaterialTheme.colorScheme.error) }
            }
          }
        }
      }
      item { HorizontalDivider() }
    }

    item {
      Text(
        text = "قائمة الإعلانات (${ads.size})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    if (adsState is UiState.Loading) {
      item {
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
    } else if (ads.isEmpty()) {
      item {
        Text(
          text = "لا توجد إعلانات منشورة حالياً. أضف أول إعلان من الزر أعلاه.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(ads, key = { "ad_${it.id}" }) { ad ->
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().testTag("admin_ad_card_${ad.id}"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(ad.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  "${ad.category} • ${ad.mediaTypeEnum.labelAr} • ترتيب #${ad.sortOrder}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(checked = ad.active, onCheckedChange = { onToggleAdActive(ad, it) })
            }
            Text(
              text = "المشاهدات: ${ad.viewsCount} • النقرات: ${ad.clicksCount} • الانتهاء: ${formatArabicDateTime(ad.endAt)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { editingAd = ad; showEditor = true },
                modifier = Modifier.heightIn(min = 42.dp),
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تعديل")
              }
              IconButton(onClick = { onDeleteAd(ad) }) {
                Icon(Icons.Rounded.Delete, contentDescription = "حذف الإعلان", tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }
    }
  }

  if (showEditor) {
    AdEditorDialog(
      ad = editingAd,
      categories = appConfig.adCategories.ifEmpty { AppConfig.DEFAULT_AD_CATEGORIES },
      isBusy = isBusy,
      isUploadingMedia = isUploadingMedia,
      onUploadMedia = onUploadMedia,
      onDismiss = { showEditor = false },
      onSave = { title, desc, cat, mediaType, mediaUrl, thumbUrl, contactUrl, sponsored, sortOrder, active, startAt, endAt ->
        onSaveAd(
          editingAd?.id,
          title,
          desc,
          cat,
          mediaType,
          mediaUrl,
          thumbUrl,
          contactUrl,
          sponsored,
          sortOrder,
          active,
          startAt,
          endAt,
        ) {
          showEditor = false
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdEditorDialog(
  ad: AdItem?,
  categories: List<String>,
  isBusy: Boolean,
  isUploadingMedia: Boolean,
  onUploadMedia: (Uri, AdMediaType, (String) -> Unit) -> Unit,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    desc: String,
    cat: String,
    mediaType: AdMediaType,
    mediaUrl: String,
    thumbUrl: String,
    contactUrl: String,
    sponsored: Boolean,
    sortOrder: Long,
    active: Boolean,
    startAt: Timestamp?,
    endAt: Timestamp?,
  ) -> Unit,
) {
  var title by remember { mutableStateOf(ad?.title.orEmpty()) }
  var description by remember { mutableStateOf(ad?.description.orEmpty()) }
  var category by remember { mutableStateOf(ad?.category?.ifBlank { categories.first() } ?: categories.first()) }
  var mediaType by remember { mutableStateOf(ad?.mediaTypeEnum ?: AdMediaType.IMAGE) }
  var mediaUrl by remember { mutableStateOf(ad?.mediaUrl.orEmpty()) }
  var thumbnailUrl by remember { mutableStateOf(ad?.thumbnailUrl.orEmpty()) }
  var contactUrl by remember { mutableStateOf(ad?.contactUrl.orEmpty()) }
  var isSponsored by remember { mutableStateOf(ad?.isSponsored ?: true) }
  var sortOrderText by remember { mutableStateOf((ad?.sortOrder ?: 0L).toString()) }
  var active by remember { mutableStateOf(ad?.active ?: true) }
  var durationDays by remember { mutableStateOf("30") }
  var error by remember { mutableStateOf<String?>(null) }

  // Zero-permission Photo Picker (Play Policy compliant)
  val pickMediaLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onUploadMedia(uri, mediaType) { uploadedUrl -> mediaUrl = uploadedUrl }
      }
    }

  AlertDialog(
    onDismissRequest = { if (!isBusy && !isUploadingMedia) onDismiss() },
    title = { Text(if (ad == null) "إضافة إعلان جديد" else "تعديل الإعلان") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(100); error = null },
          label = { Text("عنوان الإعلان") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_ad_title_input"),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it.take(360) },
          label = { Text("وصف مختصر") },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("التصنيف:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          categories.forEach { cat ->
            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
          }
        }
        Text("نوع الوسائط:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AdMediaType.entries.forEach { type ->
            FilterChip(
              selected = mediaType == type,
              onClick = { mediaType = type },
              label = { Text(type.labelAr) },
            )
          }
        }

        OutlinedButton(
          onClick = {
            val visualType =
              if (mediaType == AdMediaType.VIDEO) ActivityResultContracts.PickVisualMedia.VideoOnly
              else ActivityResultContracts.PickVisualMedia.ImageOnly
            pickMediaLauncher.launch(PickVisualMediaRequest(visualType))
          },
          enabled = !isUploadingMedia && !isBusy,
          modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
        ) {
          if (isUploadingMedia) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("جاري الرفع...")
          } else {
            Icon(Icons.Rounded.CloudUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("اختيار ورفع ${mediaType.labelAr} من الجهاز")
          }
        }

        OutlinedTextField(
          value = mediaUrl,
          onValueChange = { mediaUrl = it.take(1000); error = null },
          label = { Text("رابط الصورة أو الفيديو (HTTPS)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_ad_url_input"),
        )
        if (mediaType == AdMediaType.VIDEO) {
          OutlinedTextField(
            value = thumbnailUrl,
            onValueChange = { thumbnailUrl = it.take(1000) },
            label = { Text("رابط صورة الغلاف (اختياري)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        OutlinedTextField(
          value = contactUrl,
          onValueChange = { contactUrl = it.take(500) },
          label = { Text("رابط التواصل (واتساب / موقع / هاتف tel:)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = sortOrderText,
            onValueChange = { sortOrderText = it.filter { ch -> ch.isDigit() }.take(4) },
            label = { Text("الترتيب") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = durationDays,
            onValueChange = { durationDays = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text("المدة بالأيام") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("إظهار شارة «إعلان»")
          Switch(checked = isSponsored, onCheckedChange = { isSponsored = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("الإعلان نشط حالياً")
          Switch(checked = active, onCheckedChange = { active = it })
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.trim().length < 2) {
            error = "يرجى إدخال عنوان الإعلان"
            return@Button
          }
          if (!mediaUrl.trim().startsWith("https://") && !mediaUrl.trim().startsWith("http://")) {
            error = "أدخل رابط وسائط يبدأ بـ https:// أو ارفع ملفاً من الجهاز"
            return@Button
          }
          val days = durationDays.toLongOrNull()?.coerceIn(1L, 365L) ?: 30L
          val nowMs = System.currentTimeMillis()
          val startAt = ad?.startAt ?: Timestamp(nowMs / 1000L, 0)
          val endAt = Timestamp((nowMs + days * 86_400_000L) / 1000L, 0)
          val sort = sortOrderText.toLongOrNull() ?: 0L
          onSave(
            title,
            description,
            category,
            mediaType,
            mediaUrl,
            thumbnailUrl,
            contactUrl,
            isSponsored,
            sort,
            active,
            startAt,
            endAt,
          )
        },
        enabled = !isBusy && !isUploadingMedia,
        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_save_ad_button"),
      ) {
        Text("حفظ الإعلان")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy && !isUploadingMedia) { Text("إلغاء") }
    },
  )
}
