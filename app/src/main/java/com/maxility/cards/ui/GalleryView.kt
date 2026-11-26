package com.maxility.cards.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import kotlinx.coroutines.launch
import java.io.File

/**
 * Gallery view: card photos shown big, swipe left / right like a photo gallery, a thumbnail strip to
 * jump, tap a photo to open the card. Uses the current project, search, filter and sort.
 * [protect] (free plan): photos are shown at medium size and screenshots are blocked.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryView(cards: List<CardEntity>, protect: Boolean, onOpen: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (protect) {
        DisposableEffect(Unit) {
            val window = (context as? Activity)?.window
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }
    }
    val pager = rememberPagerState { cards.size }
    val strip = rememberLazyListState()
    val showBack = remember { mutableStateMapOf<Long, Boolean>() }
    LaunchedEffect(pager.currentPage) { strip.animateScrollToItem((pager.currentPage - 2).coerceAtLeast(0)) }

    Column(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.weight(1f),
            key = { cards[it].id },
        ) { page ->
            val card = cards[page]
            val back = showBack[card.id] == true && card.backImagePath.isNotEmpty()
            val path = if (back) card.backImagePath else card.imagePath
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1.6f).shadow(3.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { onOpen(card.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (path.isNotEmpty() && File(path).exists()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(File(path))
                                .apply { if (protect) size(720) }.build(),
                            contentDescription = stringResource(R.string.card_photo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(stringResource(R.string.no_card_photo), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    card.name.ifEmpty { card.company.ifEmpty { stringResource(R.string.unnamed_card) } },
                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                val sub = listOf(card.title, card.company).filter { it.isNotEmpty() && it != card.name }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(
                    sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                if (card.backImagePath.isNotEmpty()) {
                    TextButton(onClick = { showBack[card.id] = !back }) {
                        Icon(if (back) Icons.Filled.FlipToFront else Icons.Filled.FlipToBack, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (back) R.string.front else R.string.back_side))
                    }
                }
            }
        }
        Text(
            "${pager.currentPage + 1} / ${cards.size}",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        // Thumbnail strip to jump quickly.
        LazyRow(
            state = strip,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(cards, key = { _, c -> c.id }) { i, c ->
                val selected = i == pager.currentPage
                Box(
                    Modifier.width(64.dp).aspectRatio(1.6f).clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .then(if (selected) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), RoundedCornerShape(3.dp)) else Modifier)
                        .clickable { scope.launch { pager.animateScrollToPage(i) } },
                ) {
                    if (c.imagePath.isNotEmpty()) AsyncImage(
                        model = ImageRequest.Builder(context).data(File(c.imagePath)).size(160).build(),
                        contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
