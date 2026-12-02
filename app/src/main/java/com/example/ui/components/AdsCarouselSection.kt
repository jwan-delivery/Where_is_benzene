package com.example.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.ads.openExternalUrlSafely
import com.example.data.model.AdItem
import com.example.data.model.AdMediaType

@Composable
fun AdsCarouselSection(
  ads: List<AdItem>,
  isSectionVisible: Boolean,
  lowDataMode: Boolean,
  onAdViewed: (String) -> Unit,
  onAdClicked: (String) -> Unit,
  onOpenAdvertiseWithUs: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Campaign,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
        )
        Text(
          text = "اكتشف مع البنزين وين؟",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }

      OutlinedButton(
        onClick = onOpenAdvertiseWithUs,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = Modifier.heightIn(min = 40.dp).testTag("home_advertise_with_us_button"),
      ) {
        Text("أعلن معانا", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
      }
    }

    if (ads.isEmpty()) {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("ads_empty_promo_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondary,
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "مساحة إعلانية مجتمعية لأهل بورتسودان",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "اعرض خدمات السيارات أو التأمين أو العروض والفعاليات لآلاف السائقين يومياً.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Button(
            onClick = onOpenAdvertiseWithUs,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 44.dp),
          ) {
            Text("أعلن معانا")
          }
        }
      }
    } else {
      val pagerState = rememberPagerState(pageCount = { ads.size })

      LaunchedEffect(pagerState.currentPage, isSectionVisible, ads) {
        if (isSectionVisible && pagerState.currentPage in ads.indices) {
          onAdViewed(ads[pagerState.currentPage].id)
        }
      }

      HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxWidth().testTag("home_ads_pager"),
      ) { page ->
        val ad = ads[page]
        val isCurrentActive = isSectionVisible && pagerState.currentPage == page
        AdCarouselCard(
          ad = ad,
          isActiveVideoPage = isCurrentActive,
          lowDataMode = lowDataMode,
          onAdClicked = { onAdClicked(ad.id) },
        )
      }

      if (ads.size > 1) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          repeat(ads.size) { index ->
            val selected = pagerState.currentPage == index
            Box(
              modifier =
                Modifier.padding(horizontal = 3.dp)
                  .size(if (selected) 8.dp else 6.dp)
                  .clip(CircleShape)
                  .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                  )
            )
          }
        }
      }
    }
  }
}

@Composable
fun AdCarouselCard(
  ad: AdItem,
  isActiveVideoPage: Boolean,
  lowDataMode: Boolean,
  onAdClicked: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.fillMaxWidth().testTag("ad_card_${ad.id}"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(180.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant),
      ) {
        if (ad.mediaTypeEnum == AdMediaType.VIDEO && !lowDataMode) {
          AdVideoPlayer(
            videoUrl = ad.mediaUrl,
            thumbnailUrl = ad.thumbnailUrl,
            shouldPlay = isActiveVideoPage,
            modifier = Modifier.fillMaxSize(),
          )
        } else if (ad.mediaTypeEnum == AdMediaType.VIDEO && lowDataMode) {
          // Respect low-data mode while allowing explicit tap-to-play or showing poster
          AdLowDataVideoPlayer(
            videoUrl = ad.mediaUrl,
            thumbnailUrl = ad.thumbnailUrl,
            shouldPlayIfStarted = isActiveVideoPage,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          AsyncImage(
            model = ad.mediaUrl,
            contentDescription = ad.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        // Top badges: Sponsored ("إعلان") + Category
        Row(
          modifier = Modifier.fillMaxWidth().padding(10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (ad.isSponsored) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color.Black.copy(alpha = 0.68f),
            ) {
              Text(
                text = "إعلان",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          } else {
            Spacer(Modifier.width(1.dp))
          }

          if (ad.category.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
            ) {
              Text(
                text = ad.category,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = ad.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (ad.description.isNotBlank()) {
          Text(
            text = ad.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (ad.contactUrl.isNotBlank()) {
          OutlinedButton(
            onClick = {
              onAdClicked()
              openExternalUrlSafely(context, ad.contactUrl)
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("ad_contact_btn_${ad.id}"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("تواصل مع المعلن")
          }
        }
      }
    }
  }
}

@Composable
private fun AdLowDataVideoPlayer(
  videoUrl: String,
  thumbnailUrl: String,
  shouldPlayIfStarted: Boolean,
  modifier: Modifier = Modifier,
) {
  var userRequestedPlay by remember(videoUrl) { mutableStateOf(false) }

  LaunchedEffect(shouldPlayIfStarted) {
    if (!shouldPlayIfStarted) {
      userRequestedPlay = false
    }
  }

  if (userRequestedPlay && shouldPlayIfStarted) {
    AdVideoPlayer(
      videoUrl = videoUrl,
      thumbnailUrl = thumbnailUrl,
      shouldPlay = true,
      modifier = modifier,
    )
  } else {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
      if (thumbnailUrl.isNotBlank()) {
        AsyncImage(
          model = thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Surface(
        onClick = { userRequestedPlay = true },
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.7f),
        modifier = Modifier.heightIn(min = 44.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.PlayCircle, contentDescription = "تشغيل الفيديو", tint = Color.White)
          Text("تشغيل الفيديو (وضع توفير البيانات)", style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
      }
    }
  }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AdVideoPlayer(
  videoUrl: String,
  thumbnailUrl: String,
  shouldPlay: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isMuted by remember(videoUrl) { mutableStateOf(true) }
  var isLifecycleResumed by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
        Lifecycle.Event.ON_PAUSE,
        Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Strictly only create/hold an ExoPlayer instance when this card is active, preventing concurrent playback.
  if (!shouldPlay) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
      if (thumbnailUrl.isNotBlank()) {
        AsyncImage(
          model = thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Icon(
        imageVector = Icons.Rounded.PlayCircle,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.85f),
        modifier = Modifier.size(44.dp),
      )
    }
    return
  }

  val exoPlayer =
    remember(videoUrl) {
      // Progressive, conservative buffering tuned for weak internet connections
      val loadControl =
        DefaultLoadControl.Builder()
          .setBufferDurationsMs(1500, 12000, 1000, 2000)
          .setPrioritizeTimeOverSizeThresholds(true)
          .build()

      ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .build()
        .apply {
          setMediaItem(MediaItem.fromUri(videoUrl))
          repeatMode = Player.REPEAT_MODE_ONE
          volume = 0f
          prepare()
        }
    }

  LaunchedEffect(shouldPlay, isLifecycleResumed) {
    val play = shouldPlay && isLifecycleResumed
    exoPlayer.playWhenReady = play
    if (!play) exoPlayer.pause()
  }

  LaunchedEffect(isMuted) {
    exoPlayer.volume = if (isMuted) 0f else 1f
  }

  DisposableEffect(exoPlayer) {
    onDispose {
      exoPlayer.pause()
      exoPlayer.release()
    }
  }

  Box(modifier = modifier) {
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          useController = false
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
          layoutParams =
            ViewGroup.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
          player = exoPlayer
        }
      },
      update = { view -> view.player = exoPlayer },
      modifier = Modifier.fillMaxSize(),
    )

    IconButton(
      onClick = { isMuted = !isMuted },
      modifier =
        Modifier.align(Alignment.BottomStart)
          .padding(8.dp)
          .size(38.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.6f)),
    ) {
      Icon(
        imageVector =
          if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
          else Icons.AutoMirrored.Rounded.VolumeUp,
        contentDescription = if (isMuted) "تشغيل الصوت" else "كتم الصوت",
        tint = Color.White,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}
