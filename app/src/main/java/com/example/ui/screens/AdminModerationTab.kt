package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AiModerationAssessment
import com.example.data.model.FuelReport
import com.example.data.model.ModerationStatus
import com.example.data.model.ReportFlag
import com.example.data.model.Station
import com.example.ui.components.ModerationBadge
import com.example.ui.components.QueueLabelBadge
import com.example.ui.components.formatArabicDateTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminModerationTab(
  reports: List<FuelReport>,
  flags: List<ReportFlag>,
  stations: List<Station>,
  filterStationId: String?,
  analyzingFlagId: String?,
  aiAssessments: Map<String, AiModerationAssessment>,
  onClearStationFilter: () -> Unit,
  onAnalyzeWithGemini: (ReportFlag, FuelReport?) -> Unit,
  onModerateReport: (String, ModerationStatus, Boolean) -> Unit,
  onResolveFlag: (String, String) -> Unit,
) {
  val filteredReports =
    remember(reports, filterStationId) {
      if (filterStationId.isNullOrBlank()) reports
      else reports.filter { it.stationId == filterStationId }
    }
  val filteredStationName = stations.firstOrNull { it.id == filterStationId }?.name
  val pendingFlags = flags.filter { it.status == "PENDING" }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    if (!filterStationId.isNullOrBlank()) {
      item {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "تصفية تقارير: ${filteredStationName ?: filterStationId}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = onClearStationFilter) { Text("عرض الكل") }
          }
        }
      }
    }

    if (pendingFlags.isNotEmpty() && filterStationId.isNullOrBlank()) {
      item {
        Text(
          text = "بلاغات المستخدمين والإساءة (${pendingFlags.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
      items(pendingFlags, key = { "flag_${it.id}" }) { flag ->
        val linkedReport = reports.firstOrNull { it.id == flag.reportId }
        val assessment = aiAssessments[flag.id]
        val isAnalyzing = analyzingFlagId == flag.id

        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("admin_flag_card_${flag.id}"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("بلاغ من ${flag.reporterName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                Text(
                  text = flag.categoryEnum.labelAr,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
              }
            }
            Text("السبب: ${flag.reason}", style = MaterialTheme.typography.bodyMedium)
            if (linkedReport != null) {
              Text(
                text = "التقرير: ${linkedReport.stationName} • ${linkedReport.authorName} (${linkedReport.authorBwId})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              formatArabicDateTime(flag.createdAt),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Advisory Gemini AI Analysis Result (Never auto-bans)
            if (assessment != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = "تقييم Gemini الاستشاري: خطورة ${assessment.riskLevel} (${assessment.confidencePercent}%)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(assessment.reasoningAr, style = MaterialTheme.typography.bodySmall)
                  Text(
                    text = "توصية استشارية فقط — القرار النهائي بيد الإدارة ولا يتم حظر أي مستخدم تلقائياً.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              OutlinedButton(
                onClick = { onAnalyzeWithGemini(flag, linkedReport) },
                enabled = !isAnalyzing,
                modifier = Modifier.heightIn(min = 42.dp).testTag("gemini_analyze_flag_${flag.id}"),
              ) {
                if (isAnalyzing) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Spacer(Modifier.width(6.dp))
                  Text("جاري التحليل...")
                } else {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("فحص بـ Gemini")
                }
              }
              Button(
                onClick = {
                  onModerateReport(flag.reportId, ModerationStatus.REJECTED, false)
                  onResolveFlag(flag.id, "REVIEWED")
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 42.dp),
              ) {
                Text("رفض وإخفاء التقرير")
              }
              OutlinedButton(
                onClick = { onResolveFlag(flag.id, "DISMISSED") },
                modifier = Modifier.heightIn(min = 42.dp),
              ) {
                Text("تجاهل البلاغ")
              }
            }
          }
        }
      }
      item { HorizontalDivider() }
    }

    item {
      Text(
        text = "مراجعة التقارير (${filteredReports.size})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    if (filteredReports.isEmpty()) {
      item {
        Text(
          text = "لا توجد تقارير مطابقة حالياً.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(filteredReports, key = { "rep_${it.id}" }) { report ->
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(report.stationName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
              text = "${report.authorName} (${report.authorBwId}) • ${formatArabicDateTime(report.createdAt)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              QueueLabelBadge(label = report.queueStatusLabel)
              ModerationBadge(status = report.moderationStatusEnum)
              if (report.flagsCount > 0) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                  Text(
                    text = "بلاغات: ${report.flagsCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = { onModerateReport(report.id, ModerationStatus.VERIFIED, true) },
                modifier = Modifier.heightIn(min = 44.dp),
              ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تأكيد")
              }
              OutlinedButton(
                onClick = { onModerateReport(report.id, ModerationStatus.HIDDEN, false) },
                modifier = Modifier.heightIn(min = 44.dp),
              ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("إخفاء")
              }
              OutlinedButton(
                onClick = { onModerateReport(report.id, ModerationStatus.REJECTED, false) },
                modifier = Modifier.heightIn(min = 44.dp),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("رفض", color = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }
    }
  }
}
