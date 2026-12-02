package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AbuseCategory
import com.example.data.model.AccountStatus
import com.example.data.model.AdItem
import com.example.data.model.AppConfig
import com.example.data.model.City
import com.example.data.model.FuelReport
import com.example.data.model.UserProfile
import com.example.ui.components.AdsCarouselSection
import com.example.ui.components.FlagReportDialog
import com.example.ui.components.HomeReportCard
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.SuspendedAccountBanner
import com.example.ui.components.UserAvatar
import com.example.ui.viewmodel.UiState

@Composable
fun HomeScreen(
  userDisplayName: String,
  userPhotoUrl: String?,
  userProfile: UserProfile?,
  currentUserId: String,
  citiesState: UiState<List<City>>,
  reportsState: UiState<List<FuelReport>>,
  adsState: UiState<List<AdItem>>,
  appConfig: AppConfig,
  selectedCityId: String,
  searchQuery: String,
  isAdmin: Boolean,
  isSubmitting: Boolean,
  isOnline: Boolean,
  pendingOfflineCount: Int,
  unreadNotificationsCount: Int,
  onOpenDrawer: () -> Unit,
  onOpenWallet: () -> Unit,
  onOpenNotifications: () -> Unit,
  onRetryOfflineSync: () -> Unit,
  onSelectCity: (String) -> Unit,
  onSearchChange: (String) -> Unit,
  onOpenPublishReport: () -> Unit,
  onOpenAdvertiseWithUs: () -> Unit,
  onAdViewed: (String) -> Unit,
  onAdClicked: (String) -> Unit,
  onOpenStationChat: (stationId: String) -> Unit,
  onRequestPrivateChat: (FuelReport) -> Unit,
  onFlagReport: (FuelReport, AbuseCategory, String, () -> Unit) -> Unit,
  onConfirmReport: (FuelReport, Boolean) -> Unit = { _, _ -> },
  onOpenAdminPanel: () -> Unit,
) {
  var showCityMenu by remember { mutableStateOf(false) }
  var flaggingReport by remember { mutableStateOf<FuelReport?>(null) }

  val cities = (citiesState as? UiState.Success)?.data.orEmpty()
  val activeCities = cities.filter { it.active || isAdmin }
  val selectedCity = activeCities.firstOrNull { it.id == selectedCityId }
  val walletBalance = userProfile?.walletBalanceSdg ?: 0L
  val displayName = userProfile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName
  val lowDataMode = userProfile?.lowDataMode ?: true
  val isSuspended = userProfile?.accountStatusEnum == AccountStatus.SUSPENDED
  val adsList = (adsState as? UiState.Success)?.data.orEmpty()

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    // 1. Top Bar: Logo, Notifications, Wallet Pill, User Avatar, Drawer Button, City Selector
    Surface(
      color = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      shadowElevation = 4.dp,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
              )
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            IconButton(
              onClick = onOpenDrawer,
              modifier = Modifier.testTag("open_drawer_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "القائمة الجانبية",
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
            Image(
              painter = painterResource(id = R.drawable.img_benzene_icon),
              contentDescription = "شعار البنزين وين؟",
              modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)),
            )
            Text(
              text = "البنزين وين؟",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            IconButton(
              onClick = onOpenNotifications,
              modifier = Modifier.testTag("home_notifications_button"),
            ) {
              BadgedBox(
                badge = {
                  if (unreadNotificationsCount > 0) {
                    Badge { Text(unreadNotificationsCount.coerceAtMost(99).toString()) }
                  }
                }
              ) {
                Icon(
                  imageVector = Icons.Rounded.Notifications,
                  contentDescription = "الإشعارات",
                  tint = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
            Surface(
              onClick = onOpenWallet,
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.heightIn(min = 38.dp).testTag("header_wallet_pill"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AccountBalanceWallet,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "$walletBalance ج.س",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
            UserAvatar(
              photoUrl = userProfile?.photoUrl ?: userPhotoUrl,
              displayName = displayName,
              size = 32.dp,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "مرحباً، $displayName",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )

          Box {
            Surface(
              onClick = { if (activeCities.isNotEmpty()) showCityMenu = true },
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
              modifier = Modifier.heightIn(min = 38.dp).testTag("home_city_selector"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocationCity,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = selectedCity?.nameAr ?: "بورتسودان",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                if (activeCities.size > 1) {
                  Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "تغيير المدينة",
                    tint = MaterialTheme.colorScheme.onPrimary,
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
        }
      }
    }

    // 2. Scrollable Feed: Banners + Report CTA + Search + "اكتشف مع البنزين وين؟" + Reports
    val reports =
      remember(reportsState, searchQuery) {
        (reportsState as? UiState.Success)?.data.orEmpty().filter { report ->
          searchQuery.isBlank() ||
            report.stationName.contains(searchQuery.trim(), ignoreCase = true) ||
            report.authorName.contains(searchQuery.trim(), ignoreCase = true) ||
            report.queueStatusLabel.contains(searchQuery.trim(), ignoreCase = true)
        }
      }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isWide = maxWidth >= 600.dp
      if (isWide) {
        val gridState = rememberLazyGridState()
        val isAdsVisible by
          remember(gridState) {
            derivedStateOf {
              gridState.layoutInfo.visibleItemsInfo.any { it.key == "home_ads_section" }
            }
          }
        LazyVerticalGrid(
          state = gridState,
          columns = GridCells.Fixed(2),
          contentPadding = PaddingValues(vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(span = { GridItemSpan(maxLineSpan) }, key = "home_controls") {
            HomeTopControls(
              userProfile = userProfile,
              displayName = displayName,
              isOnline = isOnline,
              pendingOfflineCount = pendingOfflineCount,
              isSuspended = isSuspended,
              searchQuery = searchQuery,
              onRetryOfflineSync = onRetryOfflineSync,
              onOpenPublishReport = onOpenPublishReport,
              onSearchChange = onSearchChange,
            )
          }
          item(span = { GridItemSpan(maxLineSpan) }, key = "home_ads_section") {
            AdsCarouselSection(
              ads = adsList,
              isSectionVisible = isAdsVisible,
              lowDataMode = lowDataMode,
              onAdViewed = onAdViewed,
              onAdClicked = onAdClicked,
              onOpenAdvertiseWithUs = onOpenAdvertiseWithUs,
            )
          }
          item(span = { GridItemSpan(maxLineSpan) }, key = "reports_heading") {
            HomeReportsHeading(validityMinutes = appConfig.reportValidityMinutes)
          }
          when (reportsState) {
            is UiState.Loading ->
              item(span = { GridItemSpan(maxLineSpan) }) { HomeLoadingBox() }
            is UiState.Error ->
              item(span = { GridItemSpan(maxLineSpan) }) { HomeErrorBox(reportsState.message) }
            is UiState.Success -> {
              if (reports.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                  HomeEmptyReportsBox(isAdmin = isAdmin, onOpenAdminPanel = onOpenAdminPanel)
                }
              } else {
                items(reports, key = { it.id }) { report ->
                  Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    HomeReportCard(
                      report = report,
                      currentUserId = currentUserId,
                      validityMinutes = appConfig.reportValidityMinutes,
                      onPublicChat = { onOpenStationChat(report.stationId) },
                      onPrivateChat = { onRequestPrivateChat(report) },
                      onFlag = { flaggingReport = report },
                      onConfirmReport = { stillAvailable -> onConfirmReport(report, stillAvailable) },
                    )
                  }
                }
              }
            }
          }
        }
      } else {
        val listState = rememberLazyListState()
        val isAdsVisible by
          remember(listState) {
            derivedStateOf {
              listState.layoutInfo.visibleItemsInfo.any { it.key == "home_ads_section" }
            }
          }
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "home_controls") {
            HomeTopControls(
              userProfile = userProfile,
              displayName = displayName,
              isOnline = isOnline,
              pendingOfflineCount = pendingOfflineCount,
              isSuspended = isSuspended,
              searchQuery = searchQuery,
              onRetryOfflineSync = onRetryOfflineSync,
              onOpenPublishReport = onOpenPublishReport,
              onSearchChange = onSearchChange,
            )
          }
          item(key = "home_ads_section") {
            AdsCarouselSection(
              ads = adsList,
              isSectionVisible = isAdsVisible,
              lowDataMode = lowDataMode,
              onAdViewed = onAdViewed,
              onAdClicked = onAdClicked,
              onOpenAdvertiseWithUs = onOpenAdvertiseWithUs,
            )
          }
          item(key = "reports_heading") {
            HomeReportsHeading(validityMinutes = appConfig.reportValidityMinutes)
          }
          when (reportsState) {
            is UiState.Loading -> item { HomeLoadingBox() }
            is UiState.Error -> item { HomeErrorBox(reportsState.message) }
            is UiState.Success -> {
              if (reports.isEmpty()) {
                item { HomeEmptyReportsBox(isAdmin = isAdmin, onOpenAdminPanel = onOpenAdminPanel) }
              } else {
                items(reports, key = { it.id }) { report ->
                  Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    HomeReportCard(
                      report = report,
                      currentUserId = currentUserId,
                      validityMinutes = appConfig.reportValidityMinutes,
                      onPublicChat = { onOpenStationChat(report.stationId) },
                      onPrivateChat = { onRequestPrivateChat(report) },
                      onFlag = { flaggingReport = report },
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
      isSubmitting = isSubmitting,
      onDismiss = { flaggingReport = null },
      onSubmit = { category, reason ->
        onFlagReport(target, category, reason) { flaggingReport = null }
      },
    )
  }
}

@Composable
private fun HomeTopControls(
  userProfile: UserProfile?,
  displayName: String,
  isOnline: Boolean,
  pendingOfflineCount: Int,
  isSuspended: Boolean,
  searchQuery: String,
  onRetryOfflineSync: () -> Unit,
  onOpenPublishReport: () -> Unit,
  onSearchChange: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    OfflineStatusBanner(
      isOnline = isOnline,
      pendingReportsCount = pendingOfflineCount,
      onRetrySync = onRetryOfflineSync,
    )
    SuspendedAccountBanner(userProfile = userProfile, fallbackName = displayName)

    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onOpenPublishReport,
        enabled = !isSuspended,
        shape = RoundedCornerShape(18.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
          ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("home_report_benzene_button"),
      ) {
        Icon(imageVector = Icons.Rounded.AddCircle, contentDescription = null)
        Spacer(Modifier.width(10.dp))
        Text(
          text = "أبلغ عن توفر البنزين",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("ابحث باسم الطرمبة أو ناشر التقرير...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
      )
    }
  }
}

@Composable
private fun HomeReportsHeading(validityMinutes: Long) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "أحدث تقارير توفر البنزين",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = "صلاحية التحديث الحديث: $validityMinutes د",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun HomeLoadingBox() {
  Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
    CircularProgressIndicator()
  }
}

@Composable
private fun HomeErrorBox(message: String) {
  Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
    Text(text = message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
  }
}

@Composable
private fun HomeEmptyReportsBox(isAdmin: Boolean, onOpenAdminPanel: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(68.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.LocalGasStation,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(34.dp),
        )
      }
    }
    Text("لا توجد تقارير حالياً", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(
      text = "عندما يشارك المستخدمون توفر البنزين في طرمبات المدينة، ستظهر تقاريرهم هنا فوراً.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (isAdmin) {
      OutlinedButton(onClick = onOpenAdminPanel, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("إدارة المدن والطرمبات")
      }
    }
  }
}
