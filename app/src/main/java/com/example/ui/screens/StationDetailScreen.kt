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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AbuseCategory
import com.example.data.model.AccountStatus
import com.example.data.model.AppConfig
import com.example.data.model.FreshnessState
import com.example.data.model.FuelReport
import com.example.data.model.Station
import com.example.data.model.StationMessage
import com.example.data.model.UserProfile
import com.example.data.model.computeReportFreshness
import com.example.data.model.computeStationFreshness
import com.example.ui.components.FlagReportDialog
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.ModerationBadge
import com.example.ui.components.QueueLabelBadge
import com.example.ui.components.RelativeTimeLabel
import com.example.ui.components.SuspendedAccountBanner
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatArabicDateTime
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StationDetailScreen(
  stationState: UiState<Station?>,
  reportsState: UiState<List<FuelReport>>,
  messagesState: UiState<List<StationMessage>>,
  appConfig: AppConfig,
  userProfile: UserProfile?,
  currentUserId: String,
  isFollowing: Boolean,
  isSendingMessage: Boolean,
  isSubmittingFlag: Boolean,
  onBack: () -> Unit,
  onToggleFollow: (Station, Boolean) -> Unit,
  onPublishReport: (Station) -> Unit,
  onSendMessage: (String, () -> Unit) -> Unit,
  onFlagReport: (FuelReport, AbuseCategory, String, () -> Unit) -> Unit,
  onRequestPrivateChat: (FuelReport) -> Unit,
  onConfirmReport: (FuelReport, Boolean) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var messageInput by remember { mutableStateOf("") }
  var flaggingReport by remember { mutableStateOf<FuelReport?>(null) }

  val station = (stationState as? UiState.Success)?.data
  val isSuspended = userProfile?.accountStatusEnum == AccountStatus.SUSPENDED

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      if (station != null) {
        onToggleFollow(station, true)
      }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = station?.name ?: "تفاصيل الطرمبة",
              style = MaterialTheme.typography.titleLarge,
            )
            if (station != null) {
              Text(
                text = "${station.district} • ${station.cityNameAr}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("station_detail_back")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
          }
        },
        actions = {
          if (station != null) {
            IconButton(
              onClick = {
                if (isFollowing) {
                  onToggleFollow(station, false)
                } else if (
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                      context,
                      Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  onToggleFollow(station, true)
                }
              },
              modifier = Modifier.testTag("station_follow_button"),
            ) {
              Icon(
                imageVector =
                  if (isFollowing) Icons.Rounded.NotificationsActive
                  else Icons.Rounded.NotificationsNone,
                contentDescription = if (isFollowing) "إلغاء متابعة إشعارات الطرمبة" else "متابعة إشعارات الطرمبة",
                tint =
                  if (isFollowing) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (station != null && station.active && !isSuspended) {
            IconButton(
              onClick = { onPublishReport(station) },
              modifier = Modifier.testTag("station_detail_publish_action"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AddCircle,
                contentDescription = "أبلغ عن توفر البنزين",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        },
      )
    },
    bottomBar = {
      if (selectedTab == 0 && station != null && station.active) {
        if (isSuspended) {
          SuspendedAccountBanner(userProfile = userProfile, fallbackName = "")
        } else {
          Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = messageInput,
                onValueChange = { messageInput = it.take(500) },
                placeholder = { Text("شارك الناس في المحادثة العامة للطرمبة...") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("station_chat_input"),
              )
              FilledIconButton(
                onClick = {
                  val text = messageInput.trim()
                  if (text.isNotEmpty()) {
                    onSendMessage(text) { messageInput = "" }
                  }
                },
                enabled = !isSendingMessage && messageInput.trim().isNotEmpty(),
                modifier = Modifier.size(50.dp).testTag("station_chat_send"),
              ) {
                if (isSendingMessage) {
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
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      if (station != null) {
        val freshness = computeStationFreshness(station.lastReportAt, appConfig.reportValidityMinutes)
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (station.address.isNotBlank()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocationOn,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = station.address,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FreshnessBadge(freshness = freshness)
              if (freshness != FreshnessState.NONE) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color =
                    if (station.lastFuelAvailable) com.example.ui.theme.StatusAvailableBg
                    else com.example.ui.theme.StatusEmptyBg,
                ) {
                  Text(
                    text = if (station.lastFuelAvailable) "متوفر" else "نفد البنزين / مقطوع",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color =
                      if (station.lastFuelAvailable) com.example.ui.theme.StatusAvailableFg
                      else com.example.ui.theme.StatusEmptyFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
                if (station.lastFuelAvailable && station.lastQueueStatusLabel.isNotBlank()) {
                  QueueLabelBadge(label = station.lastQueueStatusLabel)
                }
              }
            }
            if (station.lastReportAt != null) {
              RelativeTimeLabel(timestamp = station.lastReportAt, showFullDateTime = true)
            }
          }
        }
      }

      TabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text("المحادثة العامة") },
          icon = { Icon(Icons.Rounded.Forum, contentDescription = null) },
          modifier = Modifier.testTag("station_tab_chat"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("التقارير") },
          icon = { Icon(Icons.Rounded.LocalGasStation, contentDescription = null) },
          modifier = Modifier.testTag("station_tab_reports"),
        )
      }

      when (selectedTab) {
        0 -> {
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
                    text = "هذه المحادثة العامة الثابتة لهذه الطرمبة. شارك أول رسالة أو انشر تقريراً.",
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
                    StationMessageItem(
                      message = msg,
                      fallbackStationName = station?.name.orEmpty(),
                      isMine = msg.userId == currentUserId,
                    )
                  }
                }
              }
            }
          }
        }

        1 -> {
          when (reportsState) {
            is UiState.Loading -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
              }
            }
            is UiState.Error -> {
              Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(reportsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
              }
            }
            is UiState.Success -> {
              val reports = reportsState.data
              if (reports.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                  Text(
                    text = "لا توجد تقارير لهذه الطرمبة حتى الآن.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                }
              } else {
                LazyColumn(
                  contentPadding = PaddingValues(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.fillMaxSize(),
                ) {
                  items(reports, key = { it.id }) { report ->
                    StationReportItem(
                      report = report,
                      currentUserId = currentUserId,
                      validityMinutes = appConfig.reportValidityMinutes,
                      onFlag = { flaggingReport = report },
                      onPrivateChat = { onRequestPrivateChat(report) },
                      onConfirmReport = { stillAvailable -> onConfirmReport(report, stillAvailable) },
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

  flaggingReport?.let { target ->
    FlagReportDialog(
      report = target,
      isSubmitting = isSubmittingFlag,
      onDismiss = { flaggingReport = null },
      onSubmit = { category, reason ->
        onFlagReport(target, category, reason) { flaggingReport = null }
      },
    )
  }
}

@Composable
private fun StationMessageItem(
  message: StationMessage,
  fallbackStationName: String,
  isMine: Boolean,
) {
  val isEvent = message.messageType == "REPORT_EVENT"
  if (isEvent) {
    val resolvedStation = message.stationName.ifBlank { fallbackStationName }
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
      modifier = Modifier.fillMaxWidth().testTag("station_event_msg_${message.id}"),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = "تحديث تلقائي في المحادثة العامة",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        if (resolvedStation.isNotBlank()) {
          Text(
            text = "الطرمبة: $resolvedStation",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }
        if (!message.queueStatusLabel.isNullOrBlank()) {
          QueueLabelBadge(label = message.queueStatusLabel)
        }
        Text(
          text = "ناشر التقرير: ${message.senderName} (${message.senderBwId})",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        RelativeTimeLabel(timestamp = message.createdAt, showFullDateTime = true)
      }
    }
  } else {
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
        modifier = Modifier.widthIn(max = 320.dp).testTag("station_chat_msg_${message.id}"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "${message.senderName} • ${message.senderBwId}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
          Text(
            text = formatArabicDateTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StationReportItem(
  report: FuelReport,
  currentUserId: String,
  validityMinutes: Long,
  onFlag: () -> Unit,
  onPrivateChat: () -> Unit,
  onConfirmReport: (Boolean) -> Unit,
) {
  val freshness = computeReportFreshness(report.createdAt, validityMinutes)
  var votedThisSession by remember(report.id) { mutableStateOf(false) }

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth().testTag("station_report_item_${report.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color =
            if (report.fuelAvailable) com.example.ui.theme.StatusAvailableBg
            else com.example.ui.theme.StatusEmptyBg,
        ) {
          Text(
            text = if (report.fuelAvailable) "البنزين متوفر" else "نفد البنزين / مقطوع",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color =
              if (report.fuelAvailable) com.example.ui.theme.StatusAvailableFg
              else com.example.ui.theme.StatusEmptyFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
        if (report.fuelAvailable) {
          QueueLabelBadge(label = report.queueStatusLabel)
        }
        FreshnessBadge(freshness = freshness)
        ModerationBadge(status = report.moderationStatusEnum)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        UserAvatar(photoUrl = report.authorPhotoUrl, displayName = report.authorName, size = 34.dp)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${report.authorName} • ${report.authorBwId}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          RelativeTimeLabel(timestamp = report.createdAt, showFullDateTime = true)
        }
        if (report.userId != currentUserId) {
          IconButton(onClick = onPrivateChat, modifier = Modifier.testTag("station_report_pm_${report.id}")) {
            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "تواصل خاص", tint = MaterialTheme.colorScheme.primary)
          }
          IconButton(onClick = onFlag, modifier = Modifier.testTag("station_report_flag_${report.id}")) {
            Icon(Icons.Rounded.Flag, contentDescription = "إبلاغ عن التقرير", tint = MaterialTheme.colorScheme.error)
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          onClick = {
            if (!votedThisSession) {
              votedThisSession = true
              onConfirmReport(true)
            }
          },
          enabled = !votedThisSession,
          shape = RoundedCornerShape(50),
          color = com.example.ui.theme.StatusAvailableBg.copy(alpha = if (votedThisSession) 0.45f else 0.9f),
        ) {
          Text(
            text = "متوفر (${report.confirmationsCount})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = com.example.ui.theme.StatusAvailableFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
        Surface(
          onClick = {
            if (!votedThisSession) {
              votedThisSession = true
              onConfirmReport(false)
            }
          },
          enabled = !votedThisSession,
          shape = RoundedCornerShape(50),
          color = com.example.ui.theme.StatusEmptyBg.copy(alpha = if (votedThisSession) 0.45f else 0.9f),
        ) {
          Text(
            text = "انتهى البنزين (${report.outOfFuelCount})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = com.example.ui.theme.StatusEmptyFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }
    }
  }
}
