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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.City
import com.example.data.model.Station

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminStationsTab(
  cities: List<City>,
  stations: List<Station>,
  activeCity: City?,
  selectedCityId: String,
  isLoading: Boolean,
  onSelectCity: (String) -> Unit,
  onCreatePortSudan: () -> Unit,
  onAddStation: () -> Unit,
  onEditStation: (Station) -> Unit,
  onToggleActive: (Station) -> Unit,
  onViewStationReports: (Station) -> Unit,
  onDeleteStation: (Station) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (cities.isEmpty()) {
      Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("تهيئة مدينة البداية", style = MaterialTheme.typography.titleMedium)
          Text("أضف مدينة بورتسودان للبدء في إضافة الطرمبات.", style = MaterialTheme.typography.bodyMedium)
          Button(onClick = onCreatePortSudan, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("إضافة مدينة بورتسودان")
          }
        }
      }
    } else {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cities.forEach { city ->
          FilterChip(
            selected = city.id == selectedCityId,
            onClick = { onSelectCity(city.id) },
            label = { Text(city.nameAr) },
            modifier = Modifier.heightIn(min = 44.dp),
          )
        }
      }

      if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
      } else if (stations.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              "لا توجد طرمبات في ${activeCity?.nameAr ?: "هذه المدينة"} بعد.",
              style = MaterialTheme.typography.titleMedium,
              textAlign = TextAlign.Center,
            )
            Button(onClick = onAddStation, modifier = Modifier.heightIn(min = 48.dp)) {
              Icon(Icons.Rounded.Add, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("إضافة أول طرمبة")
            }
          }
        }
      } else {
        LazyColumn(contentPadding = PaddingValues(bottom = 84.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(stations, key = { it.id }) { station ->
            Card(
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("admin_station_card_${station.id}"),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(station.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val details =
                      if (station.address.isNotBlank()) "${station.district} • ${station.address}"
                      else station.district
                    Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Switch(checked = station.active, onCheckedChange = { onToggleActive(station) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(onClick = { onViewStationReports(station) }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("التقارير (${station.reportsCount})")
                  }
                  OutlinedButton(onClick = { onEditStation(station) }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تعديل")
                  }
                  IconButton(onClick = { onDeleteStation(station) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "حذف الطرمبة", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun AdminCitiesTab(
  cities: List<City>,
  onCreatePortSudan: () -> Unit,
  onToggleCityActive: (String, Boolean) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    if (cities.none { it.nameAr.contains("بورتسودان") }) {
      item {
        Button(onClick = onCreatePortSudan, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
          Text("إضافة مدينة بورتسودان الافتراضية")
        }
      }
    }
    items(cities, key = { it.id }) { city ->
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(city.nameAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(city.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = city.active, onCheckedChange = { onToggleCityActive(city.id, it) })
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StationEditorDialog(
  station: Station?,
  cities: List<City>,
  defaultCity: City,
  isSubmitting: Boolean,
  onDismiss: () -> Unit,
  onSave: (City, String, String, String, Boolean) -> Unit,
) {
  var selectedCity by remember { mutableStateOf(cities.firstOrNull { it.id == station?.cityId } ?: defaultCity) }
  var name by remember { mutableStateOf(station?.name.orEmpty()) }
  var district by remember { mutableStateOf(station?.district.orEmpty()) }
  var address by remember { mutableStateOf(station?.address.orEmpty()) }
  var active by remember { mutableStateOf(station?.active ?: true) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(if (station == null) "إضافة طرمبة جديدة" else "تعديل بيانات الطرمبة") },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          cities.forEach { city ->
            FilterChip(selected = selectedCity.id == city.id, onClick = { selectedCity = city }, label = { Text(city.nameAr) })
          }
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it.take(80); error = null },
          label = { Text("اسم الطرمبة") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_station_name_input"),
        )
        OutlinedTextField(
          value = district,
          onValueChange = { district = it.take(80); error = null },
          label = { Text("المنطقة / الحي") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_station_district_input"),
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it.take(160); error = null },
          label = { Text("العنوان أو الموقع (اختياري)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_station_address_input"),
        )
        if (station != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("الطرمبة مفعّلة")
            Switch(checked = active, onCheckedChange = { active = it })
          }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.trim().length < 2 || district.trim().length < 2) {
            error = "يرجى إدخال اسم الطرمبة والمنطقة"
            return@Button
          }
          onSave(selectedCity, name, district, address, active)
        },
        enabled = !isSubmitting,
        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_save_station_button"),
      ) { Text("حفظ") }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("إلغاء") } },
  )
}

@Composable
fun AddCityDialog(isSubmitting: Boolean, onDismiss: () -> Unit, onCreate: (String, String) -> Unit) {
  var nameAr by remember { mutableStateOf("") }
  var nameEn by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("إضافة مدينة جديدة") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = nameAr,
          onValueChange = { nameAr = it.take(60); error = null },
          label = { Text("اسم المدينة بالعربية") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = nameEn,
          onValueChange = { nameEn = it.take(60); error = null },
          label = { Text("اسم المدينة بالإنجليزية") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (nameAr.trim().length < 2 || nameEn.trim().length < 2) {
            error = "يرجى إدخال اسم المدينة بالعربية والإنجليزية"
            return@Button
          }
          onCreate(nameAr, nameEn)
        },
        enabled = !isSubmitting,
      ) { Text("إضافة") }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("إلغاء") } },
  )
}
