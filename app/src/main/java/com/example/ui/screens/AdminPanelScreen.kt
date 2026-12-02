package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.AdItem
import com.example.data.model.AdMediaType
import com.example.data.model.AdRequest
import com.example.data.model.AdRequestStatus
import com.example.data.model.AdminAuditLog
import com.example.data.model.AiModerationAssessment
import com.example.data.model.AppConfig
import com.example.data.model.City
import com.example.data.model.FuelReport
import com.example.data.model.ModerationStatus
import com.example.data.model.RecoveryRequest
import com.example.data.model.ReportFlag
import com.example.data.model.Station
import com.example.data.model.TopUpRequest
import com.example.data.model.TopUpStatus
import com.example.data.model.UserProfile
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
  isAdmin: Boolean,
  citiesState: UiState<List<City>>,
  stationsState: UiState<List<Station>>,
  reportsState: UiState<List<FuelReport>>,
  pendingFlagsState: UiState<List<ReportFlag>>,
  pendingTopUpsState: UiState<List<TopUpRequest>>,
  allUsersState: UiState<List<UserProfile>>,
  recoveryRequestsState: UiState<List<RecoveryRequest>>,
  issuedTempRecovery: Pair<UserProfile, String>?,
  auditLogsState: UiState<List<AdminAuditLog>>,
  adminAdsState: UiState<List<AdItem>>,
  adminAdRequestsState: UiState<List<AdRequest>>,
  appConfig: AppConfig,
  selectedCityId: String,
  isSubmitting: Boolean,
  isWalletBusy: Boolean,
  isGovernanceBusy: Boolean,
  isAdsBusy: Boolean,
  isUploadingAdMedia: Boolean,
  analyzingFlagId: String?,
  aiAssessments: Map<String, AiModerationAssessment>,
  onOpenDrawer: () -> Unit,
  onSelectCity: (String) -> Unit,
  onCreateCity: (String, String, String?, () -> Unit) -> Unit,
  onToggleCityActive: (String, Boolean) -> Unit,
  onCreateStation: (City, String, String, String, () -> Unit) -> Unit,
  onUpdateStation: (String, City, String, String, String, Boolean, () -> Unit) -> Unit,
  onDeleteStation: (String) -> Unit,
  onModerateReport: (String, ModerationStatus, Boolean) -> Unit,
  onResolveFlag: (String, String) -> Unit,
  onAnalyzeFlagWithGemini: (ReportFlag, FuelReport?) -> Unit,
  onUpdateAppConfig: (Long, List<String>, Long, Long, Long, List<String>, String, List<String>, Boolean, () -> Unit) -> Unit,
  onApproveTopUp: (TopUpRequest, Long, String, () -> Unit) -> Unit,
  onRejectTopUp: (String, String, () -> Unit) -> Unit,
  onCreditByBwCode: (String, Long, String, () -> Unit) -> Unit,
  onUpdateUserStatus: (UserProfile, AccountStatus, String, () -> Unit) -> Unit,
  onSetUserBan: (UserProfile, Boolean, String, () -> Unit) -> Unit,
  onIssueTempRecoveryCode: (UserProfile) -> Unit,
  onResolveRecoveryRequest: (String, TopUpStatus, String, () -> Unit) -> Unit,
  onClearIssuedTempRecovery: () -> Unit,
  onSetUserAdminRole: (UserProfile, Boolean) -> Unit,
  onUploadAdMedia: (Uri, AdMediaType, (String) -> Unit) -> Unit,
  onSaveAd: (String?, String, String, String, AdMediaType, String, String, String, Boolean, Long, Boolean, Timestamp?, Timestamp?, () -> Unit) -> Unit,
  onToggleAdActive: (AdItem, Boolean) -> Unit,
  onDeleteAd: (AdItem) -> Unit,
  onReviewAdRequest: (AdRequest, AdRequestStatus, String) -> Unit,
  onWriteAuditLog: (actionType: String, targetCollection: String, targetId: String, summaryAr: String) -> Unit,
) {
  if (!isAdmin) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("لوحة الإدارة", style = MaterialTheme.typography.titleLarge) },
          navigationIcon = {
            IconButton(onClick = onOpenDrawer) {
              Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
            }
          },
        )
      }
    ) { innerPadding ->
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
          Text("لوحة الإدارة محمية ومخصصة للمسؤولين المعتمدين فقط.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
      }
    }
    return
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  var filterStationId by remember { mutableStateOf<String?>(null) }
  var showStationEditor by remember { mutableStateOf(false) }
  var editingStation by remember { mutableStateOf<Station?>(null) }
  var deletingStation by remember { mutableStateOf<Station?>(null) }
  var showCityDialog by remember { mutableStateOf(false) }

  val cities = (citiesState as? UiState.Success)?.data.orEmpty()
  val stations = (stationsState as? UiState.Success)?.data.orEmpty()
  val reports = (reportsState as? UiState.Success)?.data.orEmpty()
  val flags = (pendingFlagsState as? UiState.Success)?.data.orEmpty()
  val pendingTopUpsCount = (pendingTopUpsState as? UiState.Success)?.data?.size ?: 0
  val activeCity = cities.firstOrNull { it.id == selectedCityId } ?: cities.firstOrNull()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("لوحة الإدارة المحمية", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("admin_drawer_button")) {
            Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
          }
        },
      )
    },
    floatingActionButton = {
      if (selectedTab == 1 && activeCity != null) {
        FloatingActionButton(
          onClick = { editingStation = null; showStationEditor = true },
          modifier = Modifier.testTag("admin_add_station_fab"),
        ) { Icon(Icons.Rounded.Add, contentDescription = "إضافة طرمبة") }
      } else if (selectedTab == 6) {
        FloatingActionButton(
          onClick = { showCityDialog = true },
          modifier = Modifier.testTag("admin_add_city_fab"),
        ) { Icon(Icons.Rounded.Add, contentDescription = "إضافة مدينة") }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الإحصائيات") }, icon = { Icon(Icons.Rounded.Analytics, contentDescription = null) })
        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الطرمبات (${stations.size})") }, icon = { Icon(Icons.Rounded.LocalGasStation, contentDescription = null) }, modifier = Modifier.testTag("admin_tab_stations"))
        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الإشراف والبلاغات") }, icon = { Icon(Icons.Rounded.Flag, contentDescription = null) }, modifier = Modifier.testTag("admin_tab_moderation"))
        Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("الإعلانات") }, icon = { Icon(Icons.Rounded.Campaign, contentDescription = null) }, modifier = Modifier.testTag("admin_tab_ads"))
        Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("المستخدمون") }, icon = { Icon(Icons.Rounded.Group, contentDescription = null) }, modifier = Modifier.testTag("admin_tab_users"))
        Tab(
          selected = selectedTab == 5,
          onClick = { selectedTab = 5 },
          text = { Text(if (pendingTopUpsCount > 0) "المحفظة ($pendingTopUpsCount)" else "المحفظة") },
          icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
          modifier = Modifier.testTag("admin_tab_wallet"),
        )
        Tab(selected = selectedTab == 6, onClick = { selectedTab = 6 }, text = { Text("المدن (${cities.size})") }, icon = { Icon(Icons.Rounded.LocationCity, contentDescription = null) }, modifier = Modifier.testTag("admin_tab_cities"))
        Tab(selected = selectedTab == 7, onClick = { selectedTab = 7 }, text = { Text("الإعدادات والأسعار") }, icon = { Icon(Icons.Rounded.Settings, contentDescription = null) }, modifier = Modifier.testTag("admin_tab_settings"))
      }

      when (selectedTab) {
        0 -> AdminOverviewStatsTab(
          usersState = allUsersState,
          stations = stations,
          reports = reports,
          flags = flags,
          adsState = adminAdsState,
          adRequestsState = adminAdRequestsState,
          pendingTopUpsCount = pendingTopUpsCount,
          auditLogsState = auditLogsState,
        )
        1 -> AdminStationsTab(
          cities = cities,
          stations = stations,
          activeCity = activeCity,
          selectedCityId = selectedCityId,
          isLoading = stationsState is UiState.Loading,
          onSelectCity = onSelectCity,
          onCreatePortSudan = {
            onCreateCity("بورتسودان", "Port Sudan", "portsudan") {
              onWriteAuditLog("CITY_CREATED", "cities", "portsudan", "إضافة مدينة بورتسودان")
            }
          },
          onAddStation = { editingStation = null; showStationEditor = true },
          onEditStation = { editingStation = it; showStationEditor = true },
          onToggleActive = { station ->
            val targetCity = cities.firstOrNull { it.id == station.cityId } ?: activeCity
            if (targetCity != null) {
              onUpdateStation(station.id, targetCity, station.name, station.district, station.address, !station.active) {
                onWriteAuditLog("STATION_TOGGLED", "stations", station.id, "تغيير حالة الطرمبة ${station.name}")
              }
            }
          },
          onViewStationReports = { station -> filterStationId = station.id; selectedTab = 2 },
          onDeleteStation = { deletingStation = it },
        )
        2 -> AdminModerationTab(
          reports = reports,
          flags = flags,
          stations = stations,
          filterStationId = filterStationId,
          analyzingFlagId = analyzingFlagId,
          aiAssessments = aiAssessments,
          onClearStationFilter = { filterStationId = null },
          onAnalyzeWithGemini = onAnalyzeFlagWithGemini,
          onModerateReport = { id, status, visible ->
            onModerateReport(id, status, visible)
            onWriteAuditLog("REPORT_MODERATED", "reports", id, "تحديث حالة التقرير إلى ${status.labelAr}")
          },
          onResolveFlag = { id, status ->
            onResolveFlag(id, status)
            onWriteAuditLog("FLAG_RESOLVED", "report_flags", id, "معالجة البلاغ بحالة $status")
          },
        )
        3 -> AdminAdsTab(
          adsState = adminAdsState,
          adRequestsState = adminAdRequestsState,
          appConfig = appConfig,
          isBusy = isAdsBusy,
          isUploadingMedia = isUploadingAdMedia,
          onUploadMedia = onUploadAdMedia,
          onSaveAd = onSaveAd,
          onToggleAdActive = onToggleAdActive,
          onDeleteAd = onDeleteAd,
          onReviewAdRequest = onReviewAdRequest,
        )
        4 -> AdminUsersTab(
          usersState = allUsersState,
          recoveryRequestsState = recoveryRequestsState,
          issuedTempRecovery = issuedTempRecovery,
          isBusy = isGovernanceBusy,
          onUpdateStatus = onUpdateUserStatus,
          onSetUserBan = onSetUserBan,
          onIssueTempRecoveryCode = onIssueTempRecoveryCode,
          onResolveRecoveryRequest = onResolveRecoveryRequest,
          onClearIssuedTempRecovery = onClearIssuedTempRecovery,
          onSetAdminRole = onSetUserAdminRole,
        )
        5 -> AdminWalletTab(
          pendingTopUpsState = pendingTopUpsState,
          isBusy = isWalletBusy,
          onApproveTopUp = { req, amt, note, done ->
            onApproveTopUp(req, amt, note) {
              onWriteAuditLog("TOPUP_APPROVED", "topup_requests", req.id, "اعتماد شحن $amt ج.س لـ ${req.bwUserCode}")
              done()
            }
          },
          onRejectTopUp = { id, note, done ->
            onRejectTopUp(id, note) {
              onWriteAuditLog("TOPUP_REJECTED", "topup_requests", id, "رفض طلب شحن: $note")
              done()
            }
          },
          onCreditByBwCode = { code, amt, note, done ->
            onCreditByBwCode(code, amt, note) {
              onWriteAuditLog("MANUAL_CREDIT", "users", code, "شحن يدوي $amt ج.س للمعرف $code")
              done()
            }
          },
        )
        6 -> AdminCitiesTab(
          cities = cities,
          onCreatePortSudan = {
            onCreateCity("بورتسودان", "Port Sudan", "portsudan") {
              onWriteAuditLog("CITY_CREATED", "cities", "portsudan", "إضافة مدينة بورتسودان")
            }
          },
          onToggleCityActive = { id, active ->
            onToggleCityActive(id, active)
            onWriteAuditLog("CITY_TOGGLED", "cities", id, "تغيير تفعيل المدينة $id إلى $active")
          },
        )
        7 -> AdminSettingsExtendedTab(
          appConfig = appConfig,
          isSubmitting = isSubmitting,
          onSaveConfig = { validity, queues, baseFee, pubShare, days, adCats, adPricing, vehicleTypes, waTopup, done ->
            onUpdateAppConfig(validity, queues, baseFee, pubShare, days, adCats, adPricing, vehicleTypes, waTopup) {
              onWriteAuditLog("CONFIG_UPDATED", "app_config", "settings", "تحديث إعدادات النظام والأسعار والتصنيفات والمركبات")
              done()
            }
          },
        )
      }
    }
  }

  if (showStationEditor && activeCity != null) {
    StationEditorDialog(
      station = editingStation,
      cities = cities,
      defaultCity = activeCity,
      isSubmitting = isSubmitting,
      onDismiss = { showStationEditor = false },
      onSave = { city, name, district, address, active ->
        val existing = editingStation
        if (existing == null) {
          onCreateStation(city, name, district, address) {
            onWriteAuditLog("STATION_CREATED", "stations", name, "إضافة طرمبة $name (${city.nameAr})")
            showStationEditor = false
          }
        } else {
          onUpdateStation(existing.id, city, name, district, address, active) {
            onWriteAuditLog("STATION_UPDATED", "stations", existing.id, "تعديل بيانات طرمبة $name")
            showStationEditor = false
          }
        }
      },
    )
  }

  deletingStation?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingStation = null },
      title = { Text("تأكيد حذف الطرمبة") },
      text = { Text("هل أنت متأكد من حذف «${target.name}»؟ يُنصح بتعطيلها بدلاً من الحذف إذا كان لها تقارير سابقة.") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteStation(target.id)
            onWriteAuditLog("STATION_DELETED", "stations", target.id, "حذف طرمبة ${target.name}")
            deletingStation = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text("حذف نهائي") }
      },
      dismissButton = { TextButton(onClick = { deletingStation = null }) { Text("إلغاء") } },
    )
  }

  if (showCityDialog) {
    AddCityDialog(
      isSubmitting = isSubmitting,
      onDismiss = { showCityDialog = false },
      onCreate = { ar, en ->
        onCreateCity(ar, en, null) {
          onWriteAuditLog("CITY_CREATED", "cities", ar, "إضافة مدينة $ar ($en)")
          showCityDialog = false
        }
      },
    )
  }
}
