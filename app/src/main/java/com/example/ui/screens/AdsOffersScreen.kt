package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.data.model.AdItem
import com.example.data.model.AppConfig
import com.example.ui.components.AdCarouselCard
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdsOffersScreen(
  adsState: UiState<List<AdItem>>,
  appConfig: AppConfig,
  lowDataMode: Boolean,
  onOpenDrawer: () -> Unit,
  onOpenAdvertiseWithUs: () -> Unit,
  onAdClicked: (String) -> Unit,
) {
  val categories = listOf("الكل") + appConfig.adCategories.ifEmpty { AppConfig.DEFAULT_AD_CATEGORIES }
  var selectedCategory by remember { mutableStateOf("الكل") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("العروض والفعاليات", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("offers_drawer_button")) {
            Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
          }
        },
        actions = {
          Button(
            onClick = onOpenAdvertiseWithUs,
            shape = RoundedCornerShape(50),
            modifier = Modifier.padding(end = 10.dp).heightIn(min = 40.dp).testTag("offers_advertise_button"),
          ) {
            Icon(Icons.Rounded.Campaign, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("أعلن معانا")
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
      FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        categories.forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat) },
          )
        }
      }

      when (adsState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(adsState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
          }
        }
        is UiState.Success -> {
          val filtered =
            remember(adsState.data, selectedCategory) {
              if (selectedCategory == "الكل") adsState.data
              else adsState.data.filter { it.category == selectedCategory }
            }
          if (filtered.isEmpty()) {
            Box(
              modifier = Modifier.fillMaxSize().padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = "لا توجد عروض أو إعلانات في هذا التصنيف حالياً",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                )
                Button(
                  onClick = onOpenAdvertiseWithUs,
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text("أعلن معانا الآن")
                }
              }
            }
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              items(filtered, key = { it.id }) { ad ->
                AdCarouselCard(
                  ad = ad,
                  isActiveVideoPage = false,
                  lowDataMode = lowDataMode,
                  onAdClicked = { onAdClicked(ad.id) },
                )
              }
            }
          }
        }
      }
    }
  }
}
