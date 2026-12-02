package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.data.model.City
import com.example.data.model.FreshnessState
import com.example.data.model.Station
import com.example.data.model.computeStationFreshness
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.QueueLabelBadge
import com.example.ui.components.RelativeTimeLabel
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StationsDirectoryScreen(
  citiesState: UiState<List<City>>,
  stationsState: UiState<List<Station>>,
  appConfig: AppConfig,
  selectedCityId: String,
  searchQuery: String,
  isAdmin: Boolean,
  onOpenDrawer: () -> Unit,
  onSelectCity: (String) -> Unit,
  onSearchChange: (String) -> Unit,
  onOpenStationDetail: (Station) -> Unit,
  onPublishForStation: (Station) -> Unit,
  onOpenAdminPanel: () -> Unit,
) {
  var showCityMenu by remember { mutableStateOf(false) }
  val cities = (citiesState as? UiState.Success)?.data.orEmpty()
  val activeCities = cities.filter { it.active || isAdmin }
  val selectedCity = activeCities.firstOrNull { it.id == selectedCityId }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    TopAppBar(
      title = { Text("الطرمبات", style = MaterialTheme.typography.titleLarge) },
      navigationIcon = {
        IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("stations_drawer_button")) {
          Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
        }
      },
      actions = {
        Box {
          Surface(
            onClick = { if (activeCities.isNotEmpty()) showCityMenu = true },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.padding(end = 12.dp).heightIn(min = 40.dp).testTag("stations_city_selector"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.LocationCity,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = selectedCity?.nameAr ?: "بورتسودان",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              if (activeCities.size > 1) {
                Icon(
                  imageVector = Icons.Rounded.ExpandMore,
                  contentDescription = "اختيار المدينة",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
          DropdownMenu(expanded = showCityMenu, onDismissRequest = { showCityMenu = false }) {
            activeCities.forEach { city ->
              DropdownMenuItem(
                text = { Text(city.nameAr) },
                onClick = {
                  onSelectCity(city.id)
                  showCityMenu = false
                },
              )
            }
          }
        }
      },
      colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      placeholder = { Text("ابحث باسم الطرمبة أو المنطقة...") },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("stations_search_input"),
    )

    when (stationsState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(stationsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
      }
      is UiState.Success -> {
        val stations =
          remember(stationsState.data, searchQuery) {
            val q = searchQuery.trim()
            stationsState.data.filter { station ->
              q.isBlank() ||
                station.name.contains(q, ignoreCase = true) ||
                station.district.contains(q, ignoreCase = true) ||
                station.address.contains(q, ignoreCase = true)
            }
          }

        if (stations.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.LocalGasStation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                  )
                }
              }
              Text(
                text = "لا توجد طرمبات مسجلة حالياً",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "تُضاف الطرمبات من لوحة الإدارة حتى يتمكن المواطنون من الإبلاغ ومتابعة الحالة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              if (isAdmin) {
                Button(
                  onClick = onOpenAdminPanel,
                  modifier = Modifier.heightIn(min = 48.dp).testTag("stations_empty_admin_button"),
                ) {
                  Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("إضافة طرمبات من لوحة الإدارة")
                }
              }
            }
          }
        } else {
          BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
              LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                items(stations, key = { it.id }) { station ->
                  StationDirectoryCard(
                    station = station,
                    validityMinutes = appConfig.reportValidityMinutes,
                    onOpenDetail = { onOpenStationDetail(station) },
                    onPublishReport = { onPublishForStation(station) },
                  )
                }
              }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                items(stations, key = { it.id }) { station ->
                  StationDirectoryCard(
                    station = station,
                    validityMinutes = appConfig.reportValidityMinutes,
                    onOpenDetail = { onOpenStationDetail(station) },
                    onPublishReport = { onPublishForStation(station) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StationDirectoryCard(
  station: Station,
  validityMinutes: Long,
  onOpenDetail: () -> Unit,
  onPublishReport: () -> Unit,
) {
  val freshness = computeStationFreshness(station.lastReportAt, validityMinutes)

  Card(
    onClick = onOpenDetail,
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth().testTag("station_card_${station.id}"),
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = station.name,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            if (!station.active) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.errorContainer,
              ) {
                Text(
                  text = "موقوفة",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.LocationOn,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
            val locText =
              if (station.address.isNotBlank()) "${station.district} • ${station.address}"
              else "${station.district} • ${station.cityNameAr}"
            Text(
              text = locText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FreshnessBadge(freshness = freshness)
        if (freshness != FreshnessState.NONE && station.lastQueueStatusLabel.isNotBlank()) {
          QueueLabelBadge(label = station.lastQueueStatusLabel)
        }
      }

      if (station.lastReportAt != null) {
        RelativeTimeLabel(timestamp = station.lastReportAt, showFullDateTime = true)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onOpenDetail,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("station_chat_button_${station.id}"),
        ) {
          Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("المحادثة العامة")
        }

        if (station.active) {
          Button(
            onClick = onPublishReport,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("station_report_button_${station.id}"),
          ) {
            Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("أبلغ الآن")
          }
        }
      }
    }
  }
}
