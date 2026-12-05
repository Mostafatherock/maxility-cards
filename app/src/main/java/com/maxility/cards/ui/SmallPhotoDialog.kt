package com.maxility.cards.ui

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maxility.cards.R

/**
 * Free plan in the Google Play version: the card photo is shown small (and at low resolution), with
 * "Want to see the image larger? Upgrade". Tapping the photo opens the plans. Screenshots are blocked
 * while it is open. Paid plans, promo codes and the personal edition get the full photo viewer.
 */
@Composable
fun SmallPhotoDialog(paths: List<String>, onUpgrade: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    val images = remember(paths) { paths.mapNotNull { smallImage(it) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.business_card)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                images.forEach { img ->
                    Image(
                        img, null, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth(0.6f).clip(RoundedCornerShape(6.dp)).clickable(onClick = onUpgrade),
                    )
                }
                Text(
                    stringResource(R.string.photo_larger_upgrade),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onUpgrade),
                )
            }
        },
        confirmButton = { TextButton(onClick = onUpgrade) { Text(stringResource(R.string.see_plans)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

/** About 400 px wide: enough to recognise the card, not to read it as clearly as the full photo. */
private fun smallImage(path: String): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 400) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()
