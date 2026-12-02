package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.AdItem
import com.example.data.model.AdRequest
import com.example.data.model.AdRequestStatus
import com.example.data.model.AdminAuditLog
import com.example.data.model.FuelReport
import com.example.data.model.ReportFlag
import com.example.data.model.Station
import com.example.data.model.TopUpRequest
import com.example.data.model.UserProfile
import com.example.ui.components.formatArabicDateTime
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOverviewStatsTab(
  usersState: UiState<List<UserProfile>>,
  stations: List<Station>,
  reports: List<FuelReport>,
  flags: List<ReportFlag>,
  adsState: UiState<List<AdItem>>,
  adRequestsState: UiState<List<AdRequest>>,
  pendingTopUpsCount: Int,
  auditLogsState: UiState<List<AdminAuditLog>>,
) {
  val users = (usersState as? UiState.Success)?.data.orEmpty()
  val ads = (adsState as? UiState.Success)?.data.orEmpty()
  val adRequests = (adRequestsState as? UiState.Success)?.data.orEmpty()
  val pendingFlagsCount = flags.count { it.status == "PENDING" }
  val pendingAdRequestsCount = adRequests.count { it.statusEnum == AdRequestStatus.PENDING }
  val totalAdViews = ads.sumOf { it.viewsCount }
  val totalAdClicks = ads.sumOf { it.clicksCount }
  val suspendedUsersCount = users.count { it.accountStatusEnum == AccountStatus.SUSPENDED }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize().testTag("admin_overview_stats_tab"),
  ) {
    item {
      Text(
        text = "إحصائيات المنصة المباشرة",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    item {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        StatMetricTile("المستخدمون", "${users.size} (موقوف: $suspendedUsersCount)", Icons.Rounded.Group)
        StatMetricTile("الطرمبات", "${stations.count { it.active }} / ${stations.size}", Icons.Rounded.LocalGasStation)
        StatMetricTile("التقارير الحالية", "${reports.size}", Icons.Rounded.Report)
        StatMetricTile("بلاغات معلقة", "$pendingFlagsCount", Icons.Rounded.Flag)
        StatMetricTile("الإعلانات النشطة", "${ads.count { it.active }} / ${ads.size}", Icons.Rounded.Campaign)
        StatMetricTile("مشاهدات / نقرات", "$totalAdViews / $totalAdClicks", Icons.Rounded.Campaign)
        StatMetricTile("طلبات إعلان معلقة", "$pendingAdRequestsCount", Icons.Rounded.AdminPanelSettings)
        StatMetricTile("طلبات شحن معلقة", "$pendingTopUpsCount", Icons.Rounded.AdminPanelSettings)
      }
    }

    item { HorizontalDivider() }

    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("سجل تدقيق الإدارة (Audit Log)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
    }

    when (auditLogsState) {
      is UiState.Loading -> {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item { Text(auditLogsState.message, color = MaterialTheme.colorScheme.error) }
      }
      is UiState.Success -> {
        val logs = auditLogsState.data
        if (logs.isEmpty()) {
          item {
            Text(
              text = "لا توجد عمليات إدارية مسجلة في سجل التدقيق بعد.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          items(logs, key = { it.id }) { log ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth().testTag("audit_log_${log.id}"),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(log.summaryAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (log.affectedData.isNotBlank()) {
                  Text(log.affectedData, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                  text = "${log.adminName} • ${log.actionType} • ${formatArabicDateTime(log.createdAt)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatMetricTile(label: String, value: String, icon: ImageVector) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    tonalElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      }
    }
  }
}
