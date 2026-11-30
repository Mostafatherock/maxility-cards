package com.maxility.cards.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.maxility.cards.R
import com.maxility.cards.data.MyCard
import com.maxility.cards.data.MyFieldType
import com.maxility.cards.util.Exporters
import com.maxility.cards.util.Qr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ShareKind { Horizontal, Vertical, Contact }

/**
 * "Share my card": choose a horizontal image, a vertical image or a contact file, see it, then share.
 * The images are taken from the very composables shown in the preview, so they look exactly the same.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareMyCardScreen(card: MyCard, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by rememberSaveable { mutableStateOf(ShareKind.Horizontal) }
    val layer = rememberGraphicsLayer()
    var busy by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.share_my_card)) },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                )
            },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ShareKind.entries.forEachIndexed { i, k ->
                        SegmentedButton(
                            selected = kind == k, onClick = { kind = k },
                            shape = SegmentedButtonDefaults.itemShape(i, ShareKind.entries.size),
                        ) {
                            Text(
                                stringResource(
                                    when (k) {
                                        ShareKind.Horizontal -> R.string.share_horizontal
                                        ShareKind.Vertical -> R.string.share_vertical
                                        ShareKind.Contact -> R.string.share_contact_file
                                    }
                                ),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                // The preview: drawn at a fixed design width (sharp when shared), shrunk to fit the screen.
                val captured = Modifier.drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
                when (kind) {
                    ShareKind.Horizontal -> Box(Modifier.scaledToFit(520.dp)) { HorizontalCard(card, captured) }
                    ShareKind.Vertical -> Box(Modifier.scaledToFit(380.dp)) { VerticalCard(card, captured) }
                    ShareKind.Contact -> ContactFilePreview(card)
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        if (kind == ShareKind.Contact) { shareMyCardVcf(context, card); return@Button }
                        busy = true
                        scope.launch {
                            runCatching {
                                val bmp = layer.toImageBitmap().asAndroidBitmap()
                                shareMyCardBitmap(context, card, bmp)
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp).navigationBarsPadding(),
                ) {
                    Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.share))
                }
            }
        }
    }
}

/** Lays the content out at [designWidth] and scales it down to the space available (drawing stays full size). */
private fun Modifier.scaledToFit(designWidth: Dp) = layout { measurable, constraints ->
    val w = designWidth.roundToPx()
    val p = measurable.measure(Constraints(minWidth = w, maxWidth = w))
    val s = if (constraints.hasBoundedWidth) minOf(1f, constraints.maxWidth / w.toFloat()) else 1f
    layout((w * s).toInt(), (p.height * s).toInt()) {
        p.placeWithLayer(0, 0) { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f) }
    }
}

/** Contact lines of My card, in display order: icon, text. */
@Composable
private fun contactLines(card: MyCard): List<Pair<Painter, String>> {
    val phone = rememberVectorPainter(Icons.Filled.PhoneAndroid)
    val office = rememberVectorPainter(Icons.Filled.Phone)
    val email = rememberVectorPainter(Icons.Filled.Email)
    val web = rememberVectorPainter(Icons.Filled.Language)
    val place = rememberVectorPainter(Icons.Filled.LocationOn)
    return buildList {
        if (card.mobile.isNotBlank()) add(phone to card.mobile)
        card.fields(MyFieldType.PHONE).forEach { add(office to it.value) }
        if (card.email.isNotBlank()) add(email to card.email)
        card.fields(MyFieldType.EMAIL).forEach { add(email to it.value) }
        if (card.website.isNotBlank()) add(web to card.website)
        card.fields(MyFieldType.WEBSITE).forEach { add(web to it.value) }
        card.fields(MyFieldType.ADDRESS).forEach { add(place to it.value.replace("\n", ", ")) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocialIcons(card: MyCard, accent: Color, size: Dp) {
    val socials = card.extra.filter { it.value.isNotBlank() && it.type.isSocial }
    if (socials.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        socials.forEach {
            val tint = if (card.brandIcons) Color(it.type.brand.toInt()) else accent
            Box(Modifier.size(size).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
                Icon(fieldIcon(it.type), it.type.vcardType, tint = contentOn(tint), modifier = Modifier.size(size * 0.55f))
            }
        }
    }
}

/** Landscape card: photo and name on the left with the contact lines and social icons, QR on the right. */
@Composable
private fun HorizontalCard(card: MyCard, modifier: Modifier) {
    val main = card.mainColor()
    val accent = card.accentColor()
    val qr = remember(card) { Qr.bitmap(card.toVCard(), 600).asImageBitmap() }
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(16.dp)).background(Color.White)
            .border(1.dp, Color(0x1A000000), RoundedCornerShape(16.dp)),
    ) {
        // Colour stripe on the left edge, in the card colour (the banner image, when there is one).
        Box(Modifier.width(if (card.hasBanner()) 28.dp else 10.dp).fillMaxHeight().background(main)) { BannerImage(card) }
        Column(Modifier.weight(1f).padding(start = 16.dp, top = 20.dp, bottom = 20.dp, end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SharePhoto(card, 64.dp * (card.photoSize.coerceIn(60, 160) / 100f))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(card.name, color = Color(0xFF14161C), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    if (card.title.isNotBlank()) Text(card.title, color = Color(0xFF3C4250), style = MaterialTheme.typography.bodyMedium)
                    if (card.company.isNotBlank()) Text(card.company, color = main, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(14.dp))
            contactLines(card).forEach { (icon, text) ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text, color = Color(0xFF14161C), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(10.dp))
            SocialIcons(card, accent, 28.dp)
        }
        if (card.qrVisible) Column(
            Modifier.width(150.dp).padding(top = 20.dp, end = 18.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(qr, stringResource(R.string.my_card_qr), Modifier.fillMaxWidth().aspectRatio(1f))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.save_contact), color = Color(0xFF5D6472), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

/** Portrait card: the card as shown on the phone, with the QR below it. */
@Composable
private fun VerticalCard(card: MyCard, modifier: Modifier) {
    val qr = remember(card) { Qr.bitmap(card.toVCard(), 700).asImageBitmap() }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MyCardView(card)
        if (card.qrVisible) {
            Spacer(Modifier.height(16.dp))
            Image(qr, stringResource(R.string.my_card_qr), Modifier.fillMaxWidth(0.62f).aspectRatio(1f))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.scan_to_save), color = Color(0xFF5D6472), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SharePhoto(card: MyCard, size: Dp) {
    val color = card.mainColor()
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        if (card.photoPath.isNotEmpty() && File(card.photoPath).exists()) {
            AsyncImage(File(card.photoPath), null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            Text(initials(card.name.ifBlank { card.company }), color = contentOn(color), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun ContactFilePreview(card: MyCard) {
    SectionBox {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ContactPage, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(card.name, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.share_contact_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Shares a picture of the card (PNG), with the main details as text for apps that show both. */
private suspend fun shareMyCardBitmap(context: Context, card: MyCard, bmp: Bitmap) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        File(dir, card.name.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').ifEmpty { "my_card" }.take(40) + ".png").also { f ->
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, Exporters.fileUri(context, file))
        putExtra(Intent.EXTRA_TEXT, (listOf(card.name, card.title, card.company, card.mobile, card.email, card.website) +
            card.fields(MyFieldType.ADDRESS).map { it.value.replace("\n", ", ") }).filter { it.isNotBlank() }.joinToString("\n"))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_my_card)))
}

/** Email signature as HTML (inline styles, clickable phone / email / website / social links). */
fun signatureHtml(card: MyCard): String {
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    val main = String.format("#%06X", card.mainColor().toArgb() and 0xFFFFFF)
    val lines = buildList {
        if (card.mobile.isNotBlank()) add("<a href=\"tel:${esc(card.mobile.filter { it.isDigit() || it == '+' })}\" style=\"color:#14161C;text-decoration:none\">${esc(card.mobile)}</a>")
        card.fields(MyFieldType.PHONE).forEach { add("<a href=\"tel:${esc(it.value.filter { c -> c.isDigit() || c == '+' })}\" style=\"color:#14161C;text-decoration:none\">${esc(it.value)}</a>") }
        if (card.email.isNotBlank()) add("<a href=\"mailto:${esc(card.email)}\" style=\"color:#14161C;text-decoration:none\">${esc(card.email)}</a>")
        if (card.website.isNotBlank()) add("<a href=\"${esc(if (card.website.startsWith("http")) card.website else "https://" + card.website)}\" style=\"color:$main;text-decoration:none\">${esc(card.website.removePrefix("https://").removePrefix("http://"))}</a>")
        card.fields(MyFieldType.ADDRESS).forEach { add(esc(it.value.replace("\n", ", "))) }
    }
    val socials = card.extra.filter { it.type.isSocial && it.value.isNotBlank() }
        .joinToString(" &middot; ") { "<a href=\"${esc(MyCard.socialUrl(it.value, it.type))}\" style=\"color:$main;text-decoration:none\">${esc(it.type.vcardType)}</a>" }
    return buildString {
        append("<table cellpadding=\"0\" cellspacing=\"0\" style=\"font-family:Arial,Helvetica,sans-serif;font-size:13px;color:#14161C;border-left:4px solid $main;padding-left:12px\"><tr><td>")
        append("<div style=\"font-size:16px;font-weight:bold\">${esc(card.name)}</div>")
        if (card.title.isNotBlank()) append("<div style=\"color:#3C4250\">${esc(card.title)}</div>")
        if (card.company.isNotBlank()) append("<div style=\"color:$main;font-weight:bold\">${esc(card.company)}</div>")
        if (lines.isNotEmpty()) append("<div style=\"margin-top:6px;line-height:1.5\">${lines.joinToString("<br>")}</div>")
        if (socials.isNotEmpty()) append("<div style=\"margin-top:6px\">$socials</div>")
        append("</td></tr></table>")
    }
}

/** Plain-text signature, for apps that don't accept formatting (e.g. the Gmail phone app). */
fun signatureText(card: MyCard): String = (listOf(card.name, card.title, card.company, card.mobile) +
    card.fields(MyFieldType.PHONE).map { it.value } + listOf(card.email, card.website) +
    card.fields(MyFieldType.ADDRESS).map { it.value.replace("\n", ", ") } +
    card.extra.filter { it.type.isSocial && it.value.isNotBlank() }.map { "${it.type.vcardType}: ${MyCard.socialUrl(it.value, it.type)}" })
    .filter { it.isNotBlank() }.joinToString("\n")


/**
 * Email signature from My card: the horizontal card as a picture, or a formatted signature with clickable
 * links, to paste into Gmail, Outlook or Apple Mail settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmailSignatureScreen(card: MyCard, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val clipboard = remember { context.getSystemService(android.content.ClipboardManager::class.java) }
    fun copied() = android.widget.Toast.makeText(context, R.string.copied, android.widget.Toast.LENGTH_SHORT).show()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.email_signature)) },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.scaledToFit(520.dp)) {
                    HorizontalCard(card, Modifier.drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) })
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = {
                    clipboard?.setPrimaryClip(android.content.ClipData.newHtmlText("signature", signatureText(card), signatureHtml(card))); copied()
                }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.signature_copy_html)) }
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.OutlinedButton(onClick = {
                    scope.launch {
                        runCatching {
                            val bmp = layer.toImageBitmap().asAndroidBitmap()
                            val file = withContext(Dispatchers.IO) {
                                File(File(context.cacheDir, "exports").apply { mkdirs() }, "signature.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                            }
                            clipboard?.setPrimaryClip(android.content.ClipData.newUri(context.contentResolver, "signature", Exporters.fileUri(context, file)))
                            copied()
                        }
                    }
                }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.signature_copy_image)) }
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.TextButton(onClick = {
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("signature", signatureText(card))); copied()
                }) { Text(stringResource(R.string.signature_copy_text)) }
                Spacer(Modifier.height(12.dp))
                SectionBox {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.signature_how_title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.signature_how), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
