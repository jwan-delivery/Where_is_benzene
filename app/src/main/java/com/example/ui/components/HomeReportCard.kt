package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FuelReport
import com.example.data.model.computeReportFreshness
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeReportCard(
  report: FuelReport,
  currentUserId: String,
  validityMinutes: Long,
  onPublicChat: () -> Unit,
  onPrivateChat: () -> Unit,
  onFlag: () -> Unit,
  onConfirmReport: (stillAvailable: Boolean) -> Unit = {},
) {
  val freshness = computeReportFreshness(report.createdAt, validityMinutes)
  var votedThisSession by remember(report.id) { mutableStateOf(false) }

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth().testTag("home_report_card_${report.id}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = report.stationName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(50),
              color = if (report.fuelAvailable) StatusAvailableBg else StatusEmptyBg,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocalGasStation,
                  contentDescription = null,
                  tint = if (report.fuelAvailable) StatusAvailableFg else StatusEmptyFg,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = if (report.fuelAvailable) "البنزين متوفر" else "نفد البنزين / مقطوع",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (report.fuelAvailable) StatusAvailableFg else StatusEmptyFg,
                )
              }
            }
            if (report.fuelAvailable) {
              QueueLabelBadge(label = report.queueStatusLabel)
            }
            FreshnessBadge(freshness = freshness)
            ModerationBadge(status = report.moderationStatusEnum)
          }
        }

        if (report.userId != currentUserId) {
          IconButton(
            onClick = onFlag,
            modifier = Modifier.testTag("flag_report_button_${report.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Flag,
              contentDescription = "الإبلاغ عن تقرير مضلل",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          UserAvatar(
            photoUrl = report.authorPhotoUrl,
            displayName = report.authorName,
            size = 36.dp,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "${report.authorName} • ${report.authorBwId}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "وقت النشر: ${formatArabicDateTime(report.createdAt)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RelativeTimeLabel(timestamp = report.updatedAt ?: report.createdAt)
          }
        }
      }

      // Community Verification Row ("تأكيد التوفر" / "انتهى البنزين")
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          onClick = {
            if (!votedThisSession) {
              votedThisSession = true
              onConfirmReport(true)
            }
          },
          enabled = !votedThisSession,
          shape = RoundedCornerShape(12.dp),
          color = StatusAvailableBg.copy(alpha = if (votedThisSession) 0.45f else 0.9f),
          modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("report_confirm_btn_${report.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.ThumbUp, contentDescription = null, tint = StatusAvailableFg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(
              text = "متوفر (${report.confirmationsCount})",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = StatusAvailableFg,
            )
          }
        }

        Surface(
          onClick = {
            if (!votedThisSession) {
              votedThisSession = true
              onConfirmReport(false)
            }
          },
          enabled = !votedThisSession,
          shape = RoundedCornerShape(12.dp),
          color = StatusEmptyBg.copy(alpha = if (votedThisSession) 0.45f else 0.9f),
          modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("report_out_btn_${report.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.ThumbDown, contentDescription = null, tint = StatusEmptyFg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(
              text = "انتهى البنزين (${report.outOfFuelCount})",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = StatusEmptyFg,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onPublicChat,
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 48.dp)
              .testTag("report_public_chat_${report.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Forum,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("المحادثة العامة")
        }

        if (report.userId != currentUserId) {
          Button(
            onClick = onPrivateChat,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("report_private_chat_${report.id}"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Chat,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("تواصل خاص")
          }
        }
      }
    }
  }
}
