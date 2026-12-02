package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppConfig
import com.example.data.model.LedgerEntryType
import com.example.data.model.PricingConstants
import com.example.data.model.TopUpRequest
import com.example.data.model.TopUpStatus
import com.example.data.model.UserProfile
import com.example.data.model.WalletLedgerEntry
import com.example.ui.components.formatArabicDateTime
import com.example.ui.components.openWhatsAppTopUp
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusAvailableFg
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusEmptyFg
import com.example.ui.theme.StatusLowBg
import com.example.ui.theme.StatusLowFg
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
  userDisplayName: String,
  userProfileState: UiState<UserProfile?>,
  ledgerState: UiState<List<WalletLedgerEntry>>,
  topUpsState: UiState<List<TopUpRequest>>,
  isBusy: Boolean,
  onOpenDrawer: () -> Unit,
  onCreatePendingTopUp: (requestedAmountSdg: Long, onCreated: (String) -> Unit) -> Unit,
  appConfig: AppConfig = AppConfig(),
) {
  val context = LocalContext.current
  val profile = (userProfileState as? UiState.Success)?.data
  val balance = profile?.walletBalanceSdg ?: 0L
  val bwCode = profile?.bwUserCode?.ifBlank { "BW-..." } ?: "BW-..."
  val isExempt = profile?.isCommissionExemptNow() == true
  val topUpAllowed = BuildConfig.ENABLE_EXTERNAL_WHATSAPP_TOPUP && appConfig.whatsappTopupEnabled

  var selectedTab by remember { mutableIntStateOf(0) }
  var showTopUpDialog by remember { mutableStateOf(false) }

  val ledgerEntries = (ledgerState as? UiState.Success)?.data.orEmpty()
  val topUpRequests = (topUpsState as? UiState.Success)?.data.orEmpty()
  val pendingRequests = topUpRequests.filter { it.statusEnum == TopUpStatus.PENDING }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("المحفظة", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("wallet_drawer_button")) {
            Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
          }
        },
      )
    }
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      // Wallet Hero Card
      Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.horizontalGradient(
                  listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                )
              )
              .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
              )
              Text(
                text = "الرصيد المتاح",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
              )
            }
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
            ) {
              Text(
                text = bwCode,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          Text(
            text = "$balance ج.س",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("wallet_balance_text"),
          )

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = if (isExempt) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
              )
              val appComm = (appConfig.privateChatBaseFeeSdg - appConfig.publisherShareSdg).coerceAtLeast(0L)
              Text(
                text =
                  if (isExempt) {
                    "إعفاء العمولة مفعّل حتى ${formatArabicDateTime(profile?.commissionExemptUntil)} • تدفع ${appConfig.publisherShareSdg} ج.س فقط للتواصل الخاص"
                  } else {
                    "انشر تقريراً ناجحاً لتحصل على إعفاء من عمولة الـ $appComm ج.س لمدة ${appConfig.exemptionDays} أيام تلقائياً"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }

          if (topUpAllowed) {
            Button(
              onClick = { showTopUpDialog = true },
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
              modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("wallet_topup_button"),
            ) {
              Icon(Icons.Rounded.AddCard, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                text = "شحن المحفظة عبر واتساب",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
          } else {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
              modifier = Modifier.fillMaxWidth().testTag("wallet_play_billing_notice"),
            ) {
              Text(
                text =
                  "الشحن الخارجي معطّل في نسخة متجر Google Play امتثالاً لسياسة المدفوعات. يمكنك الاستفادة من رصيدك الحالي أو كسب رصيد من تقاريرك.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          Text(
            text = "لا توجد اشتراكات شهرية أو سنوية — الدفع عند بدء تواصل خاص فقط.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
          )
        }
      }

      // Filter Tabs: All, TopUps, Debits, Earnings, Commissions, Pending
      ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الكل") })
        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("سجل الشحن") })
        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الخصومات") })
        Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("المبالغ المستلمة") })
        Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("العمولات") })
        Tab(
          selected = selectedTab == 5,
          onClick = { selectedTab = 5 },
          text = { Text("المعلقة (${pendingRequests.size})") },
        )
      }

      if (selectedTab == 5) {
        when (topUpsState) {
          is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
          is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Text(topUpsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
          }
          is UiState.Success -> {
            if (topUpRequests.isEmpty()) {
              EmptyWalletList("لا توجد معاملات شحن معلقة أو سابقة حالياً.")
            } else {
              LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(topUpRequests, key = { it.id }) { req ->
                  TopUpRequestCard(req)
                }
              }
            }
          }
        }
      } else {
        when (ledgerState) {
          is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
          is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Text(ledgerState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
          }
          is UiState.Success -> {
            val filtered =
              remember(ledgerEntries, selectedTab) {
                when (selectedTab) {
                  1 -> ledgerEntries.filter { it.entryTypeEnum == LedgerEntryType.TOP_UP }
                  2 -> ledgerEntries.filter { it.entryTypeEnum == LedgerEntryType.CHAT_PAYMENT }
                  3 -> ledgerEntries.filter { it.entryTypeEnum == LedgerEntryType.PUBLISHER_EARNING }
                  4 -> ledgerEntries.filter { it.entryTypeEnum == LedgerEntryType.APP_COMMISSION }
                  else -> ledgerEntries
                }
              }
            if (filtered.isEmpty()) {
              EmptyWalletList("لا توجد حركات مالية مسجلة في هذا التصنيف بعد.")
            } else {
              LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(filtered, key = { it.id }) { entry ->
                  LedgerEntryCard(entry)
                }
              }
            }
          }
        }
      }
    }
  }

  if (showTopUpDialog && topUpAllowed) {
    WhatsAppTopUpDialog(
      bwUserCode = bwCode,
      isBusy = isBusy,
      onDismiss = { showTopUpDialog = false },
      onProceedWhatsApp = { amount ->
        onCreatePendingTopUp(amount) {
          showTopUpDialog = false
          val name = profile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName
          openWhatsAppTopUp(context, bwCode, name, amount)
        }
      },
    )
  }
}

@Composable
private fun EmptyWalletList(message: String) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun LedgerEntryCard(entry: WalletLedgerEntry) {
  val (bg, fg, icon) =
    when (entry.entryTypeEnum) {
      LedgerEntryType.TOP_UP,
      LedgerEntryType.PUBLISHER_EARNING ->
        Triple(StatusAvailableBg, StatusAvailableFg, Icons.Rounded.ArrowDownward)
      LedgerEntryType.CHAT_PAYMENT ->
        Triple(StatusEmptyBg, StatusEmptyFg, Icons.Rounded.ArrowUpward)
      LedgerEntryType.APP_COMMISSION ->
        Triple(StatusLowBg, StatusLowFg, Icons.Rounded.Percent)
    }
  val sign =
    when (entry.direction) {
      "CREDIT" -> "+"
      "DEBIT" -> "-"
      else -> ""
    }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("ledger_entry_${entry.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(shape = RoundedCornerShape(12.dp), color = bg, modifier = Modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) {
          Icon(imageVector = icon, contentDescription = null, tint = fg)
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = entry.entryTypeEnum.labelAr,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = entry.note,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = formatArabicDateTime(entry.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = "$sign${entry.amountSdg} ج.س",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
    }
  }
}

@Composable
private fun TopUpRequestCard(req: TopUpRequest) {
  val (bg, fg) =
    when (req.statusEnum) {
      TopUpStatus.PENDING -> StatusLowBg to StatusLowFg
      TopUpStatus.APPROVED -> StatusAvailableBg to StatusAvailableFg
      TopUpStatus.REJECTED -> StatusEmptyBg to StatusEmptyFg
    }
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("topup_req_${req.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(shape = RoundedCornerShape(12.dp), color = bg, modifier = Modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = fg)
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = "طلب شحن عبر واتساب (${req.requestedAmountSdg} ج.س)",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        if (!req.adminNote.isNullOrBlank()) {
          Text(
            text = req.adminNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = formatArabicDateTime(req.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
          text = req.statusEnum.labelAr,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = fg,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatsAppTopUpDialog(
  bwUserCode: String,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onProceedWhatsApp: (Long) -> Unit,
) {
  var amountText by remember { mutableStateOf("1500") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("شحن المحفظة عبر واتساب") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "رقم واتساب الإدارة: ${PricingConstants.ADMIN_WHATSAPP_DISPLAY}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "معرف حسابك الذي سيُرسل تلقائياً في الرسالة: $bwUserCode",
          style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(1500L, 3000L, 5000L, 10000L).forEach { amt ->
            FilterChip(
              selected = amountText.toLongOrNull() == amt,
              onClick = {
                amountText = amt.toString()
                error = null
              },
              label = { Text("$amt ج.س") },
            )
          }
        }
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            amountText = it.filter { ch -> ch.isDigit() }.take(7)
            error = null
          },
          label = { Text("المبلغ المطلوب (جنيه سوداني)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          isError = error != null,
          supportingText = error?.let { { Text(it) } },
          modifier = Modifier.fillMaxWidth().testTag("topup_amount_input"),
        )
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = StatusLowBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "تنبيه: فتح واتساب يسجّل طلباً معلّقاً فقط ولا يضيف الرصيد تلقائياً؛ يُضاف الرصيد من الإدارة بعد مراجعة إثبات الدفع.",
            style = MaterialTheme.typography.labelSmall,
            color = StatusLowFg,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amt = amountText.toLongOrNull()
          if (amt == null || amt !in 100L..1_000_000L) {
            error = "أدخل مبلغاً بين 100 و 1,000,000 ج.س"
            return@Button
          }
          onProceedWhatsApp(amt)
        },
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_whatsapp_topup_button"),
      ) {
        Text("فتح واتساب الآن")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("إلغاء")
      }
    },
  )
}
