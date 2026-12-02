package com.example.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConfig
import com.example.data.model.Station
import com.example.ui.components.queueLabelColors
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PublishReportScreen(
  stationsState: UiState<List<Station>>,
  appConfig: AppConfig,
  isSubmitting: Boolean,
  preselectedStationId: String? = null,
  onBack: () -> Unit,
  onPublish: (Station, String, Boolean) -> Unit,
) {
  val stations =
    ((stationsState as? UiState.Success)?.data.orEmpty()).filter { it.active }
  val queueOptions =
    appConfig.queueOptions.ifEmpty { AppConfig.DEFAULT_QUEUE_OPTIONS }

  var selectedStationId by remember(preselectedStationId, stations) {
    mutableStateOf(
      preselectedStationId?.takeIf { id -> stations.any { it.id == id } }
        ?: stations.firstOrNull()?.id.orEmpty()
    )
  }
  var fuelAvailable by remember { mutableStateOf(true) }
  var selectedQueueOption by remember(queueOptions) {
    mutableStateOf(queueOptions.first())
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("أبلغ عن حالة البنزين", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("publish_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
          }
        },
      )
    }
  ) { innerPadding ->
    when (stationsState) {
      is UiState.Loading -> {
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(stationsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
      }
      is UiState.Success -> {
        if (stations.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.LocalGasStation,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
              )
              Text(
                text = "لا توجد طرمبات مضافة حالياً",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "تُضاف الطرمبات من لوحة الإدارة أولاً قبل نشر التقارير.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        } else {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            // Question 1: في ياتو طرمبة؟
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = "السؤال الأول",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
              }
              Text(
                text = "في ياتو طرمبة؟",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )

              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stations.forEach { station ->
                  val isSelected = station.id == selectedStationId
                  Card(
                    onClick = { selectedStationId = station.id },
                    shape = RoundedCornerShape(16.dp),
                    colors =
                      CardDefaults.cardColors(
                        containerColor =
                          if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                          else MaterialTheme.colorScheme.surface
                      ),
                    border =
                      BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color =
                          if (isSelected) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                      ),
                    modifier =
                      Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("publish_station_${station.id}"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = station.name,
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.Bold,
                        )
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                          )
                          Text(
                            text = "${station.district} • ${station.cityNameAr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                      RadioButton(
                        selected = isSelected,
                        onClick = { selectedStationId = station.id },
                      )
                    }
                  }
                }
              }
            }

            // Availability Selection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = "حالة توفر البنزين الآن",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  onClick = { fuelAvailable = true },
                  shape = RoundedCornerShape(16.dp),
                  color =
                    if (fuelAvailable) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                  border =
                    BorderStroke(
                      width = if (fuelAvailable) 2.dp else 1.dp,
                      color =
                        if (fuelAvailable) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    ),
                  modifier = Modifier.weight(1f).heightIn(min = 54.dp).testTag("publish_fuel_available"),
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                    Text(
                      text = "البنزين متوفر",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color =
                        if (fuelAvailable) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }

                Surface(
                  onClick = { fuelAvailable = false },
                  shape = RoundedCornerShape(16.dp),
                  color =
                    if (!fuelAvailable) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.surface,
                  border =
                    BorderStroke(
                      width = if (!fuelAvailable) 2.dp else 1.dp,
                      color =
                        if (!fuelAvailable) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    ),
                  modifier = Modifier.weight(1f).heightIn(min = 54.dp).testTag("publish_fuel_out"),
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                    Text(
                      text = "نفد البنزين / مقطوع",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color =
                        if (!fuelAvailable) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }

            // Question 2: الصف كيف؟ (when fuel is available)
            if (fuelAvailable) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                  Text(
                    text = "السؤال الثاني",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                  )
                }
                Text(
                  text = "الصف كيف؟",
                  style = MaterialTheme.typography.headlineMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  queueOptions.forEach { option ->
                    val isSelected = selectedQueueOption == option
                    val (bg, fg) = queueLabelColors(option)
                    Surface(
                      onClick = { selectedQueueOption = option },
                      shape = RoundedCornerShape(16.dp),
                      color = if (isSelected) bg else MaterialTheme.colorScheme.surface,
                      border =
                        BorderStroke(
                          width = if (isSelected) 2.dp else 1.dp,
                          color = if (isSelected) fg else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        ),
                      modifier = Modifier.heightIn(min = 52.dp).testTag("publish_queue_$option"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        if (isSelected) {
                          Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(18.dp),
                          )
                        }
                        Text(
                          text = option,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                          color = if (isSelected) fg else MaterialTheme.colorScheme.onSurface,
                        )
                      }
                    }
                  }
                }
              }
            } else {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "سيتم تحديث حالة الطرمبة فوراً إلى «نفد البنزين / مقطوع» لتنبيه المواطنين وعدم إضاعة مشوارهم.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }

            Spacer(Modifier.height(6.dp))

            val chosenStation = stations.firstOrNull { it.id == selectedStationId }
            val effectiveLabel = if (fuelAvailable) selectedQueueOption else "نفد البنزين / مقطوع"
            Button(
              onClick = {
                if (chosenStation != null && effectiveLabel.isNotBlank()) {
                  onPublish(chosenStation, effectiveLabel, fuelAvailable)
                }
              },
              enabled = !isSubmitting && chosenStation != null && effectiveLabel.isNotBlank(),
              shape = RoundedCornerShape(18.dp),
              contentPadding = PaddingValues(vertical = 16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 58.dp)
                  .testTag("publish_report_submit_button"),
            ) {
              if (isSubmitting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(22.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.5.dp,
                )
                Spacer(Modifier.width(10.dp))
                Text("جاري نشر التقرير...", style = MaterialTheme.typography.titleMedium)
              } else {
                Icon(imageVector = Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(
                  text = if (fuelAvailable) "نشر التقرير الآن" else "نشر تنبيه نفاد البنزين",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }
}
