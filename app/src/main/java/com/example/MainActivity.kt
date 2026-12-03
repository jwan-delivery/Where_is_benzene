package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.admin.AdminGovernanceRepository
import com.example.data.admin.GeminiModerationService
import com.example.data.ads.AdsRepository
import com.example.data.auth.PhoneAuthRepository
import com.example.data.auth.SecureSessionStore
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOut
import com.example.data.firebase.configureAppCheck
import com.example.data.model.FuelReport
import com.example.data.notifications.NotificationRepository
import com.example.data.offline.NetworkConnectivityMonitor
import com.example.data.offline.OfflineReportQueue
import com.example.data.repository.BenzeneRepository
import com.example.data.repository.WalletRepository
import com.example.ui.components.AdvertiseWithUsDialog
import com.example.ui.components.AppRoutes
import com.example.ui.components.BenzeneBottomBar
import com.example.ui.components.BenzeneDrawerContent
import com.example.ui.components.BenzeneNavigationRail
import com.example.ui.components.ContactAdminDialog
import com.example.ui.components.TermsAndPrivacyDialog
import com.example.ui.components.UnlockPrivateChatDialog
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AdsOffersScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompleteGoogleProfileModal
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PrivateChatScreen
import com.example.ui.screens.PrivateChatsListScreen
import com.example.ui.screens.PublishReportScreen
import com.example.ui.screens.RecoveryCodeRevealDialog
import com.example.ui.screens.SettingsProfileScreen
import com.example.ui.screens.StationDetailScreen
import com.example.ui.screens.StationsDirectoryScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.BenzeneTheme
import com.example.ui.viewmodel.AdminGovernanceViewModel
import com.example.ui.viewmodel.AdsViewModel
import com.example.ui.viewmodel.BenzeneViewModel
import com.example.ui.viewmodel.PrivateChatViewModel
import com.example.ui.viewmodel.StationDetailViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WalletViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object Routes {
  const val HOME = AppRoutes.HOME
  const val STATIONS = AppRoutes.STATIONS
  const val PUBLISH_REPORT = AppRoutes.PUBLISH_REPORT
  const val STATION_DETAIL = AppRoutes.STATION_DETAIL
  const val PRIVATE_CHATS = AppRoutes.PRIVATE_CHATS
  const val PRIVATE_CHAT = AppRoutes.PRIVATE_CHAT
  const val WALLET = AppRoutes.WALLET
  const val OFFERS = AppRoutes.OFFERS
  const val NOTIFICATIONS = AppRoutes.NOTIFICATIONS
  const val ADMIN = AppRoutes.ADMIN
  const val SETTINGS = AppRoutes.SETTINGS

  fun publishReport(stationId: String = ""): String =
    if (stationId.isBlank()) "publish_report"
    else "publish_report?stationId=${Uri.encode(stationId)}"

  fun stationDetail(stationId: String): String = "station_detail/${Uri.encode(stationId)}"

  fun privateChat(otherUserId: String, otherUserName: String, stationName: String): String =
    "private_chat/${Uri.encode(otherUserId)}?name=${Uri.encode(otherUserName)}&station=${Uri.encode(stationName)}"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Firebase configuration is supplied per app build and is intentionally not committed.
    // Keep the app from crashing when app/google-services.json has not been added yet.
    val firebaseApp =
      runCatching { FirebaseApp.getInstance() }.getOrNull()
        ?: runCatching { FirebaseApp.initializeApp(this) }.getOrNull()

    if (firebaseApp != null) {
      configureAppCheck(this, intent)
    }

    setContent {
      BenzeneTheme {
        if (firebaseApp == null) {
          FirebaseConfigurationRequiredScreen()
        } else {
          AppNavigation()
        }
      }
    }
  }
}

@Composable
private fun FirebaseConfigurationRequiredScreen() {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = "البنزين وين؟",
      style = MaterialTheme.typography.headlineMedium,
      textAlign = TextAlign.Center,
    )
    Text(
      text = "إعداد الاتصال بـ Firebase غير مكتمل.",
      style = MaterialTheme.typography.titleMedium,
      modifier = Modifier.padding(top = 16.dp),
      textAlign = TextAlign.Center,
    )
    Text(
      text = "أضف ملف app/google-services.json الخاص بتطبيق Android من إعدادات مشروع Firebase، ثم أعد بناء التطبيق.",
      modifier = Modifier.padding(top = 10.dp),
      textAlign = TextAlign.Center,
    )
    Text(
      text = "اسم الحزمة المطلوب: com.aistudio.benzene.wibzpk",
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.padding(top = 12.dp),
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  var pendingRecoveryCodeToReveal by remember { mutableStateOf<String?>(null) }
  var invalidatedSessionDialogMessage by remember { mutableStateOf<String?>(null) }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = {},
      onRecoveryCodeIssued = { code -> pendingRecoveryCodeToReveal = code },
    )
  } else {
    key(user.uid) {
      AuthenticatedAppShell(
        currentUserId = user.uid,
        displayName = user.displayName ?: "مواطن",
        photoUrl = user.photoUrl?.toString(),
        email = user.email,
        isEmailVerified = user.isEmailVerified,
        onRecoveryCodeIssued = { code -> pendingRecoveryCodeToReveal = code },
        onSessionInvalidated = { reason -> invalidatedSessionDialogMessage = reason },
      )
    }
  }

  pendingRecoveryCodeToReveal?.let { code ->
    RecoveryCodeRevealDialog(
      recoveryCode = code,
      onConfirmedSaved = { pendingRecoveryCodeToReveal = null },
    )
  }

  invalidatedSessionDialogMessage?.let { reason ->
    AlertDialog(
      onDismissRequest = { invalidatedSessionDialogMessage = null },
      title = { Text("تم إنهاء الجلسة") },
      text = { Text(reason) },
      confirmButton = {
        Button(onClick = { invalidatedSessionDialogMessage = null }) {
          Text("حسناً")
        }
      },
    )
  }
}

@Composable
private fun AuthenticatedAppShell(
  currentUserId: String,
  displayName: String,
  photoUrl: String?,
  email: String?,
  isEmailVerified: Boolean,
  onRecoveryCodeIssued: (String) -> Unit,
  onSessionInvalidated: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val sessionStore = remember(context) { SecureSessionStore(context) }
  val phoneAuthRepository = remember(context) { PhoneAuthRepository(context) }

  val viewModel: BenzeneViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
            BenzeneViewModel(
              repository = BenzeneRepository(db),
              notificationRepository = NotificationRepository(db, app),
              connectivityMonitor = NetworkConnectivityMonitor(app),
              offlineReportQueue = OfflineReportQueue(app),
              currentUserId = currentUserId,
              userDisplayName = displayName,
              userPhotoUrl = photoUrl,
              userEmail = email,
              isEmailVerified = isEmailVerified,
              sessionStore = sessionStore,
            )
          }
        },
    )

  val walletViewModel: WalletViewModel =
    viewModel(
      key = "wallet:$currentUserId",
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
            WalletViewModel(
              walletRepository = WalletRepository(db),
              currentUserId = currentUserId,
              isAdminFlow = viewModel.isAdmin,
            )
          }
        },
    )

  val adsViewModel: AdsViewModel =
    viewModel(
      key = "ads:$currentUserId",
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
            AdsViewModel(
              adsRepository = AdsRepository(db),
              adminGovernanceRepository = AdminGovernanceRepository(db),
              currentUserId = currentUserId,
              isAdminFlow = viewModel.isAdmin,
            )
          }
        },
    )

  val adminGovViewModel: AdminGovernanceViewModel =
    viewModel(
      key = "gov:$currentUserId",
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
            AdminGovernanceViewModel(
              governanceRepository = AdminGovernanceRepository(db),
              geminiModerationService = GeminiModerationService(),
              isAdminFlow = viewModel.isAdmin,
            )
          }
        },
    )

  val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
  val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
  val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
  val userActivityState by viewModel.userActivityState.collectAsStateWithLifecycle()
  val citiesState by viewModel.citiesState.collectAsStateWithLifecycle()
  val stationsState by viewModel.stationsState.collectAsStateWithLifecycle()
  val homeReportsState by viewModel.homeReportsState.collectAsStateWithLifecycle()
  val privateChatsState by viewModel.privateChatsState.collectAsStateWithLifecycle()
  val pendingFlagsState by viewModel.pendingFlagsState.collectAsStateWithLifecycle()
  val followedStations by viewModel.followedStationsState.collectAsStateWithLifecycle()
  val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
  val selectedCityId by viewModel.selectedCityId.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
  val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
  val pendingOfflineReports by viewModel.pendingOfflineReports.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

  val ledgerState by walletViewModel.ledgerState.collectAsStateWithLifecycle()
  val userTopUpsState by walletViewModel.userTopUpsState.collectAsStateWithLifecycle()
  val adminPendingTopUpsState by walletViewModel.adminPendingTopUpsState.collectAsStateWithLifecycle()
  val walletBusy by walletViewModel.isBusy.collectAsStateWithLifecycle()
  val walletFeedback by walletViewModel.feedbackMessage.collectAsStateWithLifecycle()

  val activeAdsState by adsViewModel.activeAdsState.collectAsStateWithLifecycle()
  val adminAllAdsState by adsViewModel.adminAllAdsState.collectAsStateWithLifecycle()
  val adminAdRequestsState by adsViewModel.adminAdRequestsState.collectAsStateWithLifecycle()
  val adsBusy by adsViewModel.isBusy.collectAsStateWithLifecycle()
  val isUploadingAdMedia by adsViewModel.isUploadingMedia.collectAsStateWithLifecycle()
  val adsFeedback by adsViewModel.feedbackMessage.collectAsStateWithLifecycle()

  val allUsersState by adminGovViewModel.allUsersState.collectAsStateWithLifecycle()
  val recoveryRequestsState by adminGovViewModel.recoveryRequestsState.collectAsStateWithLifecycle()
  val issuedTempRecovery by adminGovViewModel.issuedTempRecovery.collectAsStateWithLifecycle()
  val auditLogsState by adminGovViewModel.auditLogsState.collectAsStateWithLifecycle()
  val governanceBusy by adminGovViewModel.isBusy.collectAsStateWithLifecycle()
  val analyzingFlagId by adminGovViewModel.analyzingFlagId.collectAsStateWithLifecycle()
  val aiAssessments by adminGovViewModel.aiAssessments.collectAsStateWithLifecycle()
  val govFeedback by adminGovViewModel.feedbackMessage.collectAsStateWithLifecycle()
  val sessionInvalidationReason by viewModel.sessionInvalidationReason.collectAsStateWithLifecycle()

  LaunchedEffect(sessionInvalidationReason) {
    val reason = sessionInvalidationReason
    if (!reason.isNullOrBlank()) {
      signOut(
        credentialManager = credentialManager,
        scope = scope,
        sessionStore = sessionStore,
        onSignOutComplete = { onSessionInvalidated(reason) },
      )
    }
  }

  val userProfile = (userProfileState as? UiState.Success)?.data
  val unreadNotificationsCount =
    ((notificationsState as? UiState.Success)?.data.orEmpty()).count { !it.read }
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val topLevelRoutes =
    setOf(
      Routes.HOME,
      Routes.STATIONS,
      Routes.PRIVATE_CHATS,
      Routes.WALLET,
      Routes.OFFERS,
      Routes.ADMIN,
      Routes.SETTINGS,
    )
  val showBottomOrRail = currentRoute in topLevelRoutes

  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
  val navigateTopLevel: (String) -> Unit = { route ->
    scope.launch { drawerState.close() }
    navController.navigate(route) {
      popUpTo(Routes.HOME) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(feedbackMessage) {
    val msg = feedbackMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedback()
    }
  }
  LaunchedEffect(walletFeedback) {
    val msg = walletFeedback
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      walletViewModel.clearFeedback()
    }
  }
  LaunchedEffect(adsFeedback) {
    val msg = adsFeedback
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      adsViewModel.clearFeedback()
    }
  }
  LaunchedEffect(govFeedback) {
    val msg = govFeedback
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      adminGovViewModel.clearFeedback()
    }
  }

  var showAdvertiseDialog by remember { mutableStateOf(false) }
  var showContactAdminDialog by remember { mutableStateOf(false) }
  var showTermsPrivacyDialog by remember { mutableStateOf(false) }
  var pendingPrivateChatReport by remember { mutableStateOf<FuelReport?>(null) }
  val existingPrivateChats = (privateChatsState as? UiState.Success)?.data.orEmpty()

  val handleRequestPrivateChat: (FuelReport) -> Unit = { report ->
    if (report.userId == currentUserId) {
      scope.launch { snackbarHostState.showSnackbar("لا يمكنك بدء محادثة خاصة مع نفسك.") }
    } else {
      val expectedChatId = viewModel.buildPrivateChatId(report.userId)
      val alreadyUnlocked =
        existingPrivateChats.any { it.id == expectedChatId && it.paymentStatus == "PAID" }
      if (alreadyUnlocked) {
        navController.navigate(
          Routes.privateChat(report.userId, report.authorName, report.stationName)
        )
      } else {
        pendingPrivateChatReport = report
      }
    }
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      BenzeneDrawerContent(
        currentRoute = currentRoute,
        userProfile = userProfile,
        fallbackName = displayName,
        fallbackPhotoUrl = photoUrl,
        isAdmin = isAdmin,
        unreadNotificationsCount = unreadNotificationsCount,
        onNavigateTopLevel = navigateTopLevel,
        onOpenWalletTopUp = { navigateTopLevel(Routes.WALLET) },
        onOpenOffers = { navigateTopLevel(Routes.OFFERS) },
        onOpenNotifications = {
          scope.launch { drawerState.close() }
          navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true }
        },
        onOpenAdvertiseWithUs = {
          scope.launch { drawerState.close() }
          showAdvertiseDialog = true
        },
        onOpenContactAdmin = {
          scope.launch { drawerState.close() }
          showContactAdminDialog = true
        },
        onOpenTermsPrivacy = {
          scope.launch { drawerState.close() }
          showTermsPrivacyDialog = true
        },
        onSignOut = {
          scope.launch { drawerState.close() }
          signOut(credentialManager = credentialManager, scope = scope, sessionStore = sessionStore)
        },
      )
    },
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      Scaffold(
        contentWindowInsets = WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (showBottomOrRail && !useRail) {
            BenzeneBottomBar(
              currentRoute = currentRoute,
              onNavigateTopLevel = navigateTopLevel,
              onOpenReport = { navController.navigate(Routes.publishReport()) { launchSingleTop = true } },
            )
          }
        },
      ) { innerPadding ->
        Row(
          modifier =
            Modifier.fillMaxSize()
              .padding(innerPadding)
              .consumeWindowInsets(innerPadding),
        ) {
          if (showBottomOrRail && useRail) {
            BenzeneNavigationRail(
              currentRoute = currentRoute,
              onNavigateTopLevel = navigateTopLevel,
              onOpenReport = { navController.navigate(Routes.publishReport()) { launchSingleTop = true } },
            )
          }

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            NavHost(navController = navController, startDestination = Routes.HOME) {
              composable(Routes.HOME) {
                HomeScreen(
                  userDisplayName = displayName,
                  userPhotoUrl = photoUrl,
                  userProfile = userProfile,
                  currentUserId = currentUserId,
                  citiesState = citiesState,
                  reportsState = homeReportsState,
                  adsState = activeAdsState,
                  appConfig = appConfig,
                  selectedCityId = selectedCityId,
                  searchQuery = searchQuery,
                  isAdmin = isAdmin,
                  isSubmitting = isSubmitting,
                  isOnline = isOnline,
                  pendingOfflineCount = pendingOfflineReports.size,
                  unreadNotificationsCount = unreadNotificationsCount,
                  onOpenDrawer = openDrawer,
                  onOpenWallet = { navigateTopLevel(Routes.WALLET) },
                  onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
                  onRetryOfflineSync = viewModel::retryOfflineQueue,
                  onSelectCity = viewModel::selectCity,
                  onSearchChange = viewModel::updateSearchQuery,
                  onOpenPublishReport = { navController.navigate(Routes.publishReport()) { launchSingleTop = true } },
                  onOpenAdvertiseWithUs = { showAdvertiseDialog = true },
                  onAdViewed = adsViewModel::trackAdView,
                  onAdClicked = adsViewModel::trackAdClick,
                  onOpenStationChat = { stationId -> navController.navigate(Routes.stationDetail(stationId)) },
                  onRequestPrivateChat = handleRequestPrivateChat,
                  onFlagReport = viewModel::flagReport,
                  onConfirmReport = viewModel::confirmReportStatus,
                  onOpenAdminPanel = { navigateTopLevel(Routes.ADMIN) },
                )
              }

              composable(Routes.STATIONS) {
                StationsDirectoryScreen(
                  citiesState = citiesState,
                  stationsState = stationsState,
                  appConfig = appConfig,
                  selectedCityId = selectedCityId,
                  searchQuery = searchQuery,
                  isAdmin = isAdmin,
                  onOpenDrawer = openDrawer,
                  onSelectCity = viewModel::selectCity,
                  onSearchChange = viewModel::updateSearchQuery,
                  onOpenStationDetail = { station -> navController.navigate(Routes.stationDetail(station.id)) },
                  onPublishForStation = { station -> navController.navigate(Routes.publishReport(station.id)) },
                  onOpenAdminPanel = { navigateTopLevel(Routes.ADMIN) },
                )
              }

              composable(
                route = Routes.PUBLISH_REPORT,
                arguments = listOf(navArgument("stationId") { type = NavType.StringType; defaultValue = ""; nullable = true }),
              ) { entry ->
                val preselectedId = entry.arguments?.getString("stationId")?.let(Uri::decode)
                PublishReportScreen(
                  stationsState = stationsState,
                  appConfig = appConfig,
                  isSubmitting = isSubmitting,
                  preselectedStationId = preselectedId,
                  onBack = { navController.popBackStack() },
                  onPublish = { station, queueOption, fuelAvailable ->
                    viewModel.publishReport(station, queueOption, fuelAvailable) { navController.popBackStack() }
                  },
                )
              }

              composable(
                route = Routes.STATION_DETAIL,
                arguments = listOf(navArgument("stationId") { type = NavType.StringType }),
              ) { entry ->
                val stationId = Uri.decode(entry.arguments?.getString("stationId").orEmpty())
                val detailViewModel: StationDetailViewModel =
                  viewModel(
                    key = "$currentUserId:$stationId",
                    factory =
                      viewModelFactory {
                        initializer {
                          val app = checkNotNull(this[APPLICATION_KEY])
                          val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                          StationDetailViewModel(
                            repository = BenzeneRepository(db),
                            currentUserId = currentUserId,
                            userDisplayName = userProfile?.displayName?.ifBlank { displayName } ?: displayName,
                            stationId = stationId,
                            isAdmin = isAdmin,
                          )
                        }
                      },
                  )

                val detailStation by detailViewModel.stationState.collectAsStateWithLifecycle()
                val detailReports by detailViewModel.reportsState.collectAsStateWithLifecycle()
                val detailMessages by detailViewModel.messagesState.collectAsStateWithLifecycle()
                val isSending by detailViewModel.isSending.collectAsStateWithLifecycle()
                val detailFeedback by detailViewModel.feedbackMessage.collectAsStateWithLifecycle()

                LaunchedEffect(detailFeedback) {
                  val msg = detailFeedback
                  if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    detailViewModel.clearFeedback()
                  }
                }

                StationDetailScreen(
                  stationState = detailStation,
                  reportsState = detailReports,
                  messagesState = detailMessages,
                  appConfig = appConfig,
                  userProfile = userProfile,
                  currentUserId = currentUserId,
                  isFollowing = followedStations.any { it.stationId == stationId },
                  isSendingMessage = isSending,
                  isSubmittingFlag = isSubmitting,
                  onBack = { navController.popBackStack() },
                  onToggleFollow = viewModel::toggleFollowStation,
                  onPublishReport = { station -> navController.navigate(Routes.publishReport(station.id)) },
                  onSendMessage = { text, onSent -> detailViewModel.sendMessage(text, userProfile, onSent) },
                  onFlagReport = viewModel::flagReport,
                  onRequestPrivateChat = handleRequestPrivateChat,
                  onConfirmReport = viewModel::confirmReportStatus,
                )
              }

              composable(Routes.WALLET) {
                WalletScreen(
                  userDisplayName = userProfile?.displayName?.ifBlank { displayName } ?: displayName,
                  userProfileState = userProfileState,
                  ledgerState = ledgerState,
                  topUpsState = userTopUpsState,
                  isBusy = walletBusy,
                  onOpenDrawer = openDrawer,
                  onCreatePendingTopUp = { amount, onCreated ->
                    walletViewModel.createPendingTopUpRequest(
                      profile = userProfile,
                      fallbackName = userProfile?.displayName?.ifBlank { displayName } ?: displayName,
                      requestedAmountSdg = amount,
                      onCreated = onCreated,
                    )
                  },
                  appConfig = appConfig,
                )
              }

              composable(Routes.OFFERS) {
                AdsOffersScreen(
                  adsState = activeAdsState,
                  appConfig = appConfig,
                  lowDataMode = userProfile?.lowDataMode ?: true,
                  onOpenDrawer = openDrawer,
                  onOpenAdvertiseWithUs = { showAdvertiseDialog = true },
                  onAdClicked = adsViewModel::trackAdClick,
                )
              }

              composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(
                  followedStations = followedStations,
                  notificationsState = notificationsState,
                  onBack = { navController.popBackStack() },
                  onOpenStation = { stationId -> navController.navigate(Routes.stationDetail(stationId)) },
                  onMarkRead = viewModel::markNotificationRead,
                )
              }

              composable(Routes.PRIVATE_CHATS) {
                PrivateChatsListScreen(
                  chatsState = privateChatsState,
                  currentUserId = currentUserId,
                  onOpenDrawer = openDrawer,
                  onOpenChat = { otherUserId, otherUserName, stationName ->
                    navController.navigate(Routes.privateChat(otherUserId, otherUserName, stationName))
                  },
                )
              }

              composable(
                route = Routes.PRIVATE_CHAT,
                arguments = listOf(
                  navArgument("otherUserId") { type = NavType.StringType },
                  navArgument("name") { type = NavType.StringType; defaultValue = "مواطن" },
                  navArgument("station") { type = NavType.StringType; defaultValue = "" },
                ),
              ) { entry ->
                val otherUserId = Uri.decode(entry.arguments?.getString("otherUserId").orEmpty())
                val otherUserName = Uri.decode(entry.arguments?.getString("name") ?: "مواطن")
                val stationName = Uri.decode(entry.arguments?.getString("station").orEmpty())
                val myName = userProfile?.displayName?.ifBlank { displayName } ?: displayName

                val chatViewModel: PrivateChatViewModel =
                  viewModel(
                    key = "$currentUserId:pm:$otherUserId",
                    factory =
                      viewModelFactory {
                        initializer {
                          val app = checkNotNull(this[APPLICATION_KEY])
                          val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                          PrivateChatViewModel(
                            repository = BenzeneRepository(db),
                            walletRepository = WalletRepository(db),
                            currentUserId = currentUserId,
                            myDisplayName = myName,
                            otherUserId = otherUserId,
                            otherUserName = otherUserName,
                            stationName = stationName,
                          )
                        }
                      },
                  )

                val chatState by chatViewModel.chatState.collectAsStateWithLifecycle()
                val ownSavedPhone by chatViewModel.ownSavedPhone.collectAsStateWithLifecycle()
                val otherSharedPhone by chatViewModel.otherSharedPhone.collectAsStateWithLifecycle()
                val messagesState by chatViewModel.messagesState.collectAsStateWithLifecycle()
                val isSending by chatViewModel.isSending.collectAsStateWithLifecycle()
                val isUpdatingPhoneConsent by chatViewModel.isUpdatingPhoneConsent.collectAsStateWithLifecycle()
                val chatFeedback by chatViewModel.feedbackMessage.collectAsStateWithLifecycle()

                LaunchedEffect(chatFeedback) {
                  val msg = chatFeedback
                  if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    chatViewModel.clearFeedback()
                  }
                }

                PrivateChatScreen(
                  otherUserId = otherUserId,
                  otherUserName = otherUserName,
                  stationName = stationName,
                  currentUserId = currentUserId,
                  chatState = chatState,
                  ownSavedPhone = ownSavedPhone,
                  otherSharedPhone = otherSharedPhone,
                  messagesState = messagesState,
                  isSending = isSending,
                  isUpdatingPhoneConsent = isUpdatingPhoneConsent,
                  onBack = { navController.popBackStack() },
                  onSendMessage = chatViewModel::sendMessage,
                  onRespondPhoneConsent = chatViewModel::respondPhoneConsent,
                )
              }

              composable(Routes.ADMIN) {
                AdminPanelScreen(
                  isAdmin = isAdmin,
                  citiesState = citiesState,
                  stationsState = stationsState,
                  reportsState = homeReportsState,
                  pendingFlagsState = pendingFlagsState,
                  pendingTopUpsState = adminPendingTopUpsState,
                  allUsersState = allUsersState,
                  recoveryRequestsState = recoveryRequestsState,
                  issuedTempRecovery = issuedTempRecovery,
                  auditLogsState = auditLogsState,
                  adminAdsState = adminAllAdsState,
                  adminAdRequestsState = adminAdRequestsState,
                  appConfig = appConfig,
                  selectedCityId = selectedCityId,
                  isSubmitting = isSubmitting,
                  isWalletBusy = walletBusy,
                  isGovernanceBusy = governanceBusy,
                  isAdsBusy = adsBusy,
                  isUploadingAdMedia = isUploadingAdMedia,
                  analyzingFlagId = analyzingFlagId,
                  aiAssessments = aiAssessments,
                  onOpenDrawer = openDrawer,
                  onSelectCity = viewModel::selectCity,
                  onCreateCity = viewModel::createCity,
                  onToggleCityActive = viewModel::toggleCityActive,
                  onCreateStation = viewModel::createStation,
                  onUpdateStation = viewModel::updateStation,
                  onDeleteStation = viewModel::deleteStation,
                  onModerateReport = viewModel::moderateReport,
                  onResolveFlag = viewModel::resolveFlag,
                  onAnalyzeFlagWithGemini = adminGovViewModel::analyzeFlagWithGemini,
                  onUpdateAppConfig = viewModel::updateAppConfig,
                  onApproveTopUp = walletViewModel::adminApproveTopUp,
                  onRejectTopUp = walletViewModel::adminRejectTopUp,
                  onCreditByBwCode = walletViewModel::adminCreditByBwCode,
                  onUpdateUserStatus = adminGovViewModel::updateUserAccountStatus,
                  onSetUserBan = adminGovViewModel::setUserBan,
                  onIssueTempRecoveryCode = adminGovViewModel::issueTempRecoveryCode,
                  onResolveRecoveryRequest = adminGovViewModel::resolveRecoveryRequest,
                  onClearIssuedTempRecovery = adminGovViewModel::clearIssuedTempRecovery,
                  onSetUserAdminRole = adminGovViewModel::setUserAdminRole,
                  onUploadAdMedia = { uri, type, onUploaded ->
                    adsViewModel.uploadAdMedia(context, uri, type, onUploaded)
                  },
                  onSaveAd = adsViewModel::saveAd,
                  onToggleAdActive = adsViewModel::toggleAdActive,
                  onDeleteAd = adsViewModel::deleteAd,
                  onReviewAdRequest = adsViewModel::reviewAdRequest,
                  onWriteAuditLog = { action, col, id, summary ->
                    adminGovViewModel.logAdminAction(action, col, id, summary)
                  },
                )
              }

              composable(Routes.SETTINGS) {
                SettingsProfileScreen(
                  userDisplayName = displayName,
                  userPhotoUrl = photoUrl,
                  userEmail = email,
                  isAdmin = isAdmin,
                  appConfig = appConfig,
                  isSubmitting = isSubmitting,
                  followedStationsCount = followedStations.size,
                  unreadNotificationsCount = unreadNotificationsCount,
                  userProfileState = userProfileState,
                  userActivityState = userActivityState,
                  onOpenDrawer = openDrawer,
                  onOpenWallet = { navigateTopLevel(Routes.WALLET) },
                  onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
                  onUpdatePreferences = viewModel::updatePreferences,
                  onUpdateProfile = viewModel::updateMyProfile,
                  onSignOut = {
                    signOut(
                      credentialManager = credentialManager,
                      scope = scope,
                      sessionStore = sessionStore,
                    )
                  },
                )
              }
            }
          }
        }
      }
    }
  }

  pendingPrivateChatReport?.let { targetReport ->
    UnlockPrivateChatDialog(
      recipientName = targetReport.authorName,
      stationName = targetReport.stationName,
      userProfile = userProfile,
      appConfig = appConfig,
      isBusy = walletBusy,
      onDismiss = { if (!walletBusy) pendingPrivateChatReport = null },
      onOpenWalletTopUp = {
        pendingPrivateChatReport = null
        navigateTopLevel(Routes.WALLET)
      },
      onConfirmPay = { idempotencyKey ->
        walletViewModel.unlockPrivateChat(
          recipientId = targetReport.userId,
          recipientName = targetReport.authorName,
          stationName = targetReport.stationName,
          reportId = targetReport.id,
          idempotencyKey = idempotencyKey,
        ) {
          pendingPrivateChatReport = null
          navController.navigate(
            Routes.privateChat(
              targetReport.userId,
              targetReport.authorName,
              targetReport.stationName,
            )
          )
        }
      },
    )
  }

  if (showAdvertiseDialog) {
    AdvertiseWithUsDialog(
      userProfile = userProfile,
      fallbackName = displayName,
      appConfig = appConfig,
      isBusy = adsBusy,
      onDismiss = { showAdvertiseDialog = false },
      onSubmitRequest = { adType, businessName, requestedDuration, notes, onDone ->
        adsViewModel.submitAdRequest(
          profile = userProfile,
          fallbackName = displayName,
          adType = adType,
          businessName = businessName,
          requestedDuration = requestedDuration,
          notes = notes,
          onSubmitted = onDone,
        )
      },
    )
  }

  if (showContactAdminDialog) {
    ContactAdminDialog(
      bwUserCode = userProfile?.bwUserCode?.ifBlank { "BW-000000" } ?: "BW-000000",
      userName = userProfile?.displayName?.ifBlank { displayName } ?: displayName,
      onDismiss = { showContactAdminDialog = false },
    )
  }

  if (showTermsPrivacyDialog) {
    TermsAndPrivacyDialog(onDismiss = { showTermsPrivacyDialog = false })
  }

  if (
    userProfileState is UiState.Success &&
      userProfile != null &&
      userProfile.needsPhoneRegistration() &&
      sessionInvalidationReason == null
  ) {
    CompleteGoogleProfileModal(
      initialName = userProfile.displayName.ifBlank { displayName },
      vehicleTypes = appConfig.vehicleTypes,
      phoneAuthRepository = phoneAuthRepository,
      onCompleted = { maybeRecoveryCode ->
        if (!maybeRecoveryCode.isNullOrBlank()) {
          onRecoveryCodeIssued(maybeRecoveryCode)
        }
      },
      onSignOut = {
        signOut(
          credentialManager = credentialManager,
          scope = scope,
          sessionStore = sessionStore,
        )
      },
    )
  }
}
