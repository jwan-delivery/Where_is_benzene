package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserProfile

object AppRoutes {
  const val HOME = "home"
  const val STATIONS = "stations"
  const val PUBLISH_REPORT = "publish_report?stationId={stationId}"
  const val STATION_DETAIL = "station_detail/{stationId}"
  const val PRIVATE_CHATS = "private_chats"
  const val PRIVATE_CHAT = "private_chat/{otherUserId}?name={name}&station={station}"
  const val WALLET = "wallet"
  const val OFFERS = "offers"
  const val NOTIFICATIONS = "notifications"
  const val ADMIN = "admin"
  const val SETTINGS = "settings"
}

@Composable
fun BenzeneDrawerContent(
  currentRoute: String?,
  userProfile: UserProfile?,
  fallbackName: String,
  fallbackPhotoUrl: String?,
  isAdmin: Boolean,
  unreadNotificationsCount: Int,
  onNavigateTopLevel: (String) -> Unit,
  onOpenWalletTopUp: () -> Unit,
  onOpenOffers: () -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenAdvertiseWithUs: () -> Unit,
  onOpenContactAdmin: () -> Unit,
  onOpenTermsPrivacy: () -> Unit,
  onSignOut: () -> Unit,
) {
  ModalDrawerSheet(modifier = Modifier.width(304.dp)) {
    Column(
      modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_benzene_icon),
          contentDescription = "شعار البنزين وين؟",
          modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
        )
        Column {
          Text("البنزين وين؟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            text = "دليل توفر البنزين المجتمعي",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          UserAvatar(
            photoUrl = userProfile?.photoUrl ?: fallbackPhotoUrl,
            displayName = userProfile?.displayName ?: fallbackName,
            size = 44.dp,
          )
          Column {
            Text(
              text = userProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "${userProfile?.bwUserCode ?: "BW-..."} • ${userProfile?.walletBalanceSdg ?: 0L} ج.س",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      HorizontalDivider()
      Spacer(Modifier.height(4.dp))

      NavigationDrawerItem(
        label = { Text("الرئيسية والتقارير") },
        selected = currentRoute == AppRoutes.HOME,
        onClick = { onNavigateTopLevel(AppRoutes.HOME) },
        icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
      )
      NavigationDrawerItem(
        label = { Text("الطرمبات والمحادثات العامة") },
        selected = currentRoute == AppRoutes.STATIONS,
        onClick = { onNavigateTopLevel(AppRoutes.STATIONS) },
        icon = { Icon(Icons.Rounded.LocalGasStation, contentDescription = null) },
      )
      NavigationDrawerItem(
        label = { Text("حسابي") },
        selected = currentRoute == AppRoutes.SETTINGS,
        onClick = { onNavigateTopLevel(AppRoutes.SETTINGS) },
        icon = { Icon(Icons.Rounded.Person, contentDescription = null) },
      )
      NavigationDrawerItem(
        label = { Text("محفظتي") },
        selected = currentRoute == AppRoutes.WALLET,
        onClick = { onNavigateTopLevel(AppRoutes.WALLET) },
        icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
      )
      NavigationDrawerItem(
        label = { Text("شحن المحفظة") },
        selected = false,
        onClick = onOpenWalletTopUp,
        icon = { Icon(Icons.Rounded.AddCard, contentDescription = null) },
      )
      NavigationDrawerItem(
        label = { Text("أعلن معانا") },
        selected = false,
        onClick = onOpenAdvertiseWithUs,
        icon = { Icon(Icons.Rounded.Campaign, contentDescription = null) },
        modifier = Modifier.testTag("drawer_advertise_with_us"),
      )
      NavigationDrawerItem(
        label = { Text("العروض والفعاليات") },
        selected = currentRoute == AppRoutes.OFFERS,
        onClick = onOpenOffers,
        icon = { Icon(Icons.Rounded.LocalOffer, contentDescription = null) },
        modifier = Modifier.testTag("drawer_offers"),
      )
      NavigationDrawerItem(
        label = { Text("الإشعارات") },
        selected = currentRoute == AppRoutes.NOTIFICATIONS,
        onClick = onOpenNotifications,
        icon = {
          BadgedBox(
            badge = {
              if (unreadNotificationsCount > 0) {
                Badge { Text(unreadNotificationsCount.coerceAtMost(99).toString()) }
              }
            }
          ) {
            Icon(Icons.Rounded.Notifications, contentDescription = null)
          }
        },
        modifier = Modifier.testTag("drawer_notifications"),
      )
      NavigationDrawerItem(
        label = { Text("تواصل مع الإدارة") },
        selected = false,
        onClick = onOpenContactAdmin,
        icon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null) },
        modifier = Modifier.testTag("drawer_contact_admin"),
      )
      NavigationDrawerItem(
        label = { Text("الإعدادات") },
        selected = currentRoute == AppRoutes.SETTINGS,
        onClick = { onNavigateTopLevel(AppRoutes.SETTINGS) },
        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
      )
      NavigationDrawerItem(
        label = { Text("الشروط والخصوصية") },
        selected = false,
        onClick = onOpenTermsPrivacy,
        icon = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
        modifier = Modifier.testTag("drawer_terms_privacy"),
      )
      if (isAdmin) {
        NavigationDrawerItem(
          label = { Text("لوحة الإدارة") },
          selected = currentRoute == AppRoutes.ADMIN,
          onClick = { onNavigateTopLevel(AppRoutes.ADMIN) },
          icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
          modifier = Modifier.testTag("drawer_admin_panel"),
        )
      }

      Spacer(Modifier.height(8.dp))
      HorizontalDivider()
      NavigationDrawerItem(
        label = { Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error) },
        selected = false,
        onClick = onSignOut,
        icon = {
          Icon(
            Icons.AutoMirrored.Rounded.Logout,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
          )
        },
        modifier = Modifier.testTag("drawer_sign_out"),
      )
    }
  }
}

@Composable
fun BenzeneBottomBar(
  currentRoute: String?,
  onNavigateTopLevel: (String) -> Unit,
  onOpenReport: () -> Unit,
) {
  NavigationBar {
    NavigationBarItem(
      selected = currentRoute == AppRoutes.HOME,
      onClick = { onNavigateTopLevel(AppRoutes.HOME) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
          contentDescription = null,
        )
      },
      label = { Text("الرئيسية") },
      modifier = Modifier.testTag("nav_home"),
    )
    NavigationBarItem(
      selected = currentRoute == AppRoutes.STATIONS,
      onClick = { onNavigateTopLevel(AppRoutes.STATIONS) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.STATIONS) Icons.Rounded.LocalGasStation
          else Icons.Outlined.LocalGasStation,
          contentDescription = null,
        )
      },
      label = { Text("الطرمبات") },
      modifier = Modifier.testTag("nav_stations"),
    )
    // Center prominent Report Button: «أبلغ»
    NavigationBarItem(
      selected = currentRoute?.startsWith("publish_report") == true,
      onClick = onOpenReport,
      icon = {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondary,
          shadowElevation = 3.dp,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AddCircle, contentDescription = "أبلغ عن توفر البنزين", modifier = Modifier.size(24.dp))
          }
        }
      },
      label = { Text("أبلغ", fontWeight = FontWeight.Bold) },
      modifier = Modifier.testTag("nav_report_center"),
    )
    NavigationBarItem(
      selected = currentRoute == AppRoutes.PRIVATE_CHATS,
      onClick = { onNavigateTopLevel(AppRoutes.PRIVATE_CHATS) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.PRIVATE_CHATS) Icons.Rounded.Chat else Icons.Outlined.Chat,
          contentDescription = null,
        )
      },
      label = { Text("المحادثات") },
      modifier = Modifier.testTag("nav_private_chats"),
    )
    NavigationBarItem(
      selected = currentRoute == AppRoutes.SETTINGS,
      onClick = { onNavigateTopLevel(AppRoutes.SETTINGS) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.SETTINGS) Icons.Rounded.Person else Icons.Outlined.Person,
          contentDescription = null,
        )
      },
      label = { Text("حسابي") },
      modifier = Modifier.testTag("nav_settings"),
    )
  }
}

@Composable
fun BenzeneNavigationRail(
  currentRoute: String?,
  onNavigateTopLevel: (String) -> Unit,
  onOpenReport: () -> Unit,
) {
  NavigationRail {
    NavigationRailItem(
      selected = currentRoute == AppRoutes.HOME,
      onClick = { onNavigateTopLevel(AppRoutes.HOME) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
          contentDescription = null,
        )
      },
      label = { Text("الرئيسية") },
    )
    NavigationRailItem(
      selected = currentRoute == AppRoutes.STATIONS,
      onClick = { onNavigateTopLevel(AppRoutes.STATIONS) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.STATIONS) Icons.Rounded.LocalGasStation
          else Icons.Outlined.LocalGasStation,
          contentDescription = null,
        )
      },
      label = { Text("الطرمبات") },
    )
    NavigationRailItem(
      selected = currentRoute?.startsWith("publish_report") == true,
      onClick = onOpenReport,
      icon = { Icon(Icons.Rounded.AddCircle, contentDescription = "أبلغ", tint = MaterialTheme.colorScheme.secondary) },
      label = { Text("أبلغ") },
    )
    NavigationRailItem(
      selected = currentRoute == AppRoutes.PRIVATE_CHATS,
      onClick = { onNavigateTopLevel(AppRoutes.PRIVATE_CHATS) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.PRIVATE_CHATS) Icons.Rounded.Chat else Icons.Outlined.Chat,
          contentDescription = null,
        )
      },
      label = { Text("المحادثات") },
    )
    NavigationRailItem(
      selected = currentRoute == AppRoutes.SETTINGS,
      onClick = { onNavigateTopLevel(AppRoutes.SETTINGS) },
      icon = {
        Icon(
          if (currentRoute == AppRoutes.SETTINGS) Icons.Rounded.Person else Icons.Outlined.Person,
          contentDescription = null,
        )
      },
      label = { Text("حسابي") },
    )
  }
}
