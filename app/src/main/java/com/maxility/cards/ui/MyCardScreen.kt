package com.maxility.cards.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Slider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import com.maxility.cards.R
import com.maxility.cards.data.MyCard
import com.maxility.cards.data.MyField
import com.maxility.cards.data.MyFieldType
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import com.maxility.cards.data.MyCardStore
import com.maxility.cards.util.Exporters
import com.maxility.cards.util.Photos
import com.maxility.cards.util.Qr
import kotlinx.coroutines.launch
import java.io.File

/** Contact lines that follow the user's order on the card. */
private val CONTACT_KEYS = listOf("mobile", "email", "website", "services")

/** Card colour themes. The first one is the Maxility brand colour (update with maxility.com's exact colour). */
val MyCardThemes = listOf(
    Brand.Primary, Color(0xFF00A88E), Color(0xFFE65100), Color(0xFF8E24AA), Color(0xFF1F2937), Color(0xFFC62828),
)

/** "My card": the user's own digital business card with a scannable QR code. Works offline. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyCardScreen(store: MyCardStore, onBack: () -> Unit) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(store.card.isEmpty) }
    var fullScreenQr by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var signature by remember { mutableStateOf(false) }
    var layouting by remember { mutableStateOf(false) }
    var fullScreenCard by remember { mutableStateOf(false) }
    val card = store.card

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.my_card)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    if (!editing) {
                        FilledTonalButton(onClick = { editing = true }, contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.height(36.dp)) {
                            Icon(Icons.Filled.Badge, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.my_card_edit_info), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(6.dp))
                        FilledTonalButton(onClick = { layouting = true }, contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.height(36.dp)) {
                            Icon(Icons.Filled.OpenWith, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.my_card_edit_layout_short), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                },
            )
        },
    ) { padding ->
        if (editing) {
            MyCardEditor(
                initial = card,
                modifier = Modifier.padding(padding),
                onSave = { store.save(it); editing = false },
                onCancel = if (card.isEmpty) null else ({ editing = false }),
            )
        } else {
            val qr = remember(card) { Qr.bitmap(card.toVCard()).asImageBitmap() }
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MyCardView(card)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { fullScreenCard = true },
                        modifier = Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Filled.Fullscreen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.show_card_full_screen), style = MaterialTheme.typography.labelLarge, maxLines = 2, textAlign = TextAlign.Center)
                    }
                    if (card.qrVisible) Button(
                        onClick = { fullScreenQr = true },
                        modifier = Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Filled.QrCode2, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.show_qr_full_screen), style = MaterialTheme.typography.labelLarge, maxLines = 2, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (card.qrVisible) {
                    Image(
                        qr, stringResource(R.string.my_card_qr),
                        modifier = Modifier.fillMaxWidth(card.qrSize.coerceIn(25, 100) / 100f).aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                            .background(Color.White).clickable { fullScreenQr = true }.padding(10.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.scan_to_save), color = MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { sharing = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp)) {
                    Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.share_my_card))
                }
                TextButton(onClick = { signature = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Email, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.email_signature))
                }
            }
            if (sharing) ShareMyCardScreen(card) { sharing = false }
            if (signature) EmailSignatureScreen(card) { signature = false }
            if (fullScreenQr) FullScreenQr(card) { fullScreenQr = false }
            if (fullScreenCard) FullScreenCard(card) { fullScreenCard = false }
            if (layouting) MyCardLayoutEditor(card, onSave = { places, photo ->
                store.save(card.copy(layout = places, photoSize = photo)); layouting = false
            }, onClose = { layouting = false })
        }
    }
}

/**
 * The card as shown in the app: a colour header that fits its text (name, title, company) with the photo
 * on the right, vertically centred on the text; then contact lines with round icons and social profiles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MyCardView(card: MyCard) {
    val main = card.mainColor()
    val accent = card.accentColor()
    val onMain = card.headerText()
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        if (card.layout.isNotEmpty()) FreeCard(card, card.layout) else Column {
        Box(Modifier.fillMaxWidth().background(main)) {
            BannerImage(card)
            // One soft shape in the second colour, kept behind the text.
            if (!card.hasBanner()) androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    (if (card.accent != 0L) accent else onMain).copy(alpha = if (card.accent != 0L) 0.35f else 0.08f),
                    radius = size.height * 0.9f, center = androidx.compose.ui.geometry.Offset(size.width * 1.02f, size.height * 1.1f),
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    card.orderedCore().filter { it == "name" || it == "title" || it == "company" }.forEach { key ->
                        when (key) {
                            "name" -> Text(card.name, color = onMain, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            "title" -> if (card.title.isNotBlank()) Text(card.title, color = onMain.copy(alpha = 0.92f))
                            else -> if (card.company.isNotBlank()) Text(card.company, color = onMain.copy(alpha = 0.92f), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (card.photoPath.isNotEmpty() && File(card.photoPath).exists()) {
                    Spacer(Modifier.width(16.dp))
                    MyPhoto(card, 76.dp * (card.photoSize.coerceIn(60, 100) / 100f), Modifier.border(3.dp, onMain.copy(alpha = 0.9f), CircleShape))
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Every item in the user's order: main fields and extra fields (phones, emails, social, …) together.
            card.fullOrder().forEach { key ->
                when (key) {
                    "mobile" -> InfoLine(rememberVector(Icons.Filled.PhoneAndroid), card.mobile, accent)
                    "email" -> InfoLine(rememberVector(Icons.Filled.Email), card.email, accent)
                    "website" -> InfoLine(rememberVector(Icons.Filled.Language), card.website, accent)
                    "services" -> InfoLine(rememberVector(Icons.Filled.Work), card.services, accent)
                    "name", "title", "company" -> Unit
                    else -> card.extraById(key)?.takeIf { it.value.isNotBlank() }?.let { f ->
                        val tint = if (card.brandIcons && f.type.isSocial) Color(f.type.brand.toInt()) else accent
                        InfoLine(fieldIcon(f.type), f.value, tint)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun InfoLine(icon: Painter, text: String, tint: Color) {
    if (text.isBlank()) return
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = contentOn(tint), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun rememberVector(v: ImageVector): Painter = androidx.compose.ui.graphics.vector.rememberVectorPainter(v)

/** Platform logo for social fields (Font Awesome Free, CC BY 4.0); a plain icon for the others. */
@Composable
internal fun fieldIcon(type: MyFieldType): Painter = when (type) {
    MyFieldType.LINKEDIN -> painterResource(R.drawable.ic_social_linkedin)
    MyFieldType.INSTAGRAM -> painterResource(R.drawable.ic_social_instagram)
    MyFieldType.X -> painterResource(R.drawable.ic_social_x)
    MyFieldType.FACEBOOK -> painterResource(R.drawable.ic_social_facebook)
    MyFieldType.YOUTUBE -> painterResource(R.drawable.ic_social_youtube)
    MyFieldType.TIKTOK -> painterResource(R.drawable.ic_social_tiktok)
    MyFieldType.WHATSAPP -> painterResource(R.drawable.ic_social_whatsapp)
    MyFieldType.TELEGRAM -> painterResource(R.drawable.ic_social_telegram)
    MyFieldType.SNAPCHAT -> painterResource(R.drawable.ic_social_snapchat)
    MyFieldType.PHONE -> rememberVector(Icons.Filled.Phone)
    MyFieldType.EMAIL -> rememberVector(Icons.Filled.Email)
    MyFieldType.ADDRESS -> rememberVector(Icons.Filled.LocationOn)
    MyFieldType.WEBSITE -> rememberVector(Icons.Filled.Language)
    MyFieldType.LINK -> rememberVector(Icons.Filled.Link)
}

@Composable
internal fun fieldLabel(type: MyFieldType): String = when (type) {
    MyFieldType.PHONE -> stringResource(R.string.myfield_phone)
    MyFieldType.EMAIL -> stringResource(R.string.col_email1)
    MyFieldType.ADDRESS -> stringResource(R.string.col_address)
    MyFieldType.WEBSITE -> stringResource(R.string.website)
    MyFieldType.LINK -> stringResource(R.string.myfield_other_link)
    MyFieldType.X -> "X (Twitter)"
    else -> type.vcardType
}

private fun keyboardFor(type: MyFieldType) = when (type) {
    MyFieldType.PHONE, MyFieldType.WHATSAPP -> KeyboardType.Phone
    MyFieldType.EMAIL -> KeyboardType.Email
    MyFieldType.ADDRESS -> KeyboardType.Text
    else -> KeyboardType.Uri
}

@Composable
internal fun MyPhoto(card: MyCard, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val color = card.mainColor()
    Box(modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        if (card.photoPath.isNotEmpty() && File(card.photoPath).exists()) {
            AsyncImage(File(card.photoPath), null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            Text(initials(card.name.ifBlank { card.company }), color = contentOn(color), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** Big QR on white, screen at full brightness, so it scans easily in a busy hall. */
@Composable
private fun FullScreenQr(card: MyCard, onClose: () -> Unit) {
    val qr = remember(card) { Qr.bitmap(card.toVCard(), 1000).asImageBitmap() }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            val attrs = window?.attributes
            val old = attrs?.screenBrightness
            attrs?.let { it.screenBrightness = 1f; window.attributes = it }
            onDispose { attrs?.let { it.screenBrightness = old ?: -1f; window.attributes = it } }
        }
        Column(
            Modifier.fillMaxSize().background(Color.White).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (card.hasBanner()) {
                Box(Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(12.dp)).background(card.mainColor())) { BannerImage(card) }
                Spacer(Modifier.height(20.dp))
            }
            Text(card.name, color = Color.Black, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (card.company.isNotBlank()) Text(card.company, color = Color.DarkGray, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            if (card.qrVisible) {
                Image(qr, stringResource(R.string.my_card_qr), Modifier.fillMaxWidth(card.qrSize.coerceIn(25, 100) / 100f).aspectRatio(1f))
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.scan_to_save), color = Color.DarkGray, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
        }
    }
}

@Composable
private fun MyCardEditor(initial: MyCard, modifier: Modifier, onSave: (MyCard) -> Unit, onCancel: (() -> Unit)?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var c by remember { mutableStateOf(initial) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = Photos.save(context, uri, "my_photo", maxSize = 720) ?: return@launch
            if (c.photoPath.isNotEmpty() && c.photoPath != initial.photoPath) File(c.photoPath).delete()
            c = c.copy(photoPath = path)
        }
    }
    fun pick() = pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    var sizing by remember { mutableStateOf<String?>(null) }

    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (initial.isEmpty) {
            Text(stringResource(R.string.my_card_intro), style = MaterialTheme.typography.bodyMedium)
        }
        // Photo
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable { pick() }) {
                MyPhoto(c, 84.dp)
                Icon(
                    Icons.Filled.PhotoCamera, null, tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(5.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                OutlinedButton(onClick = { pick() }) { Text(stringResource(R.string.upload_photo)) }
                if (c.photoPath.isNotEmpty()) {
                    TextButton(onClick = { c = c.copy(photoPath = "") }) { Text(stringResource(R.string.remove_photo)) }
                }
            }
        }
        // Brand colours: tap to open the picker (presets, from photo / logo, recent, custom, hex).
        var picking by remember { mutableStateOf<String?>(null) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ColourButton(stringResource(R.string.card_colour), c.mainColor(), Modifier.weight(1f)) { picking = "main" }
            ColourButton(stringResource(R.string.colour_second), if (c.accent != 0L) c.accentColor() else null, Modifier.weight(1f)) { picking = "accent" }
        }
        picking?.let { which ->
            val photo = remember(c.photoPath) { photoColors(c.photoPath) }
            ColourPickerDialog(
                title = stringResource(if (which == "main") R.string.card_colour else R.string.colour_second),
                initial = if (which == "main") c.mainColor() else c.accentColor(),
                fromPhoto = photo,
                recent = c.recentColors.map { Color(it.toInt()) },
                allowNone = which == "accent",
                onDismiss = { picking = null },
            ) { picked ->
                val argb = picked?.toArgb()?.toLong()?.and(0xFFFFFFFFL) ?: 0L
                val recent = if (argb != 0L) (listOf(argb) + c.recentColors.filter { it != argb }).take(8) else c.recentColors
                c = if (which == "main") c.copy(color = argb, recentColors = recent) else c.copy(accent = argb, recentColors = recent)
            }
        }
        BannerEditor(c) { c = it }
        // QR code and icon style (moved here from Settings, 4 Dec).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SizeTile(
                title = stringResource(R.string.myfield_photo_size), value = "${c.photoSize.coerceIn(60, 100)}%",
                enabled = c.photoPath.isNotEmpty(), modifier = Modifier.weight(1f),
            ) { sizing = "photo" }
            SizeTile(
                title = stringResource(R.string.show_qr), value = "${c.qrSize.coerceIn(25, 100)}%",
                enabled = c.qrVisible, modifier = Modifier.weight(1f),
                toggle = { Switch(checked = c.qrVisible, onCheckedChange = { c = c.copy(qrVisible = it) }) },
            ) { sizing = "qr" }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_my_card_icons), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(if (c.brandIcons) R.string.icons_brand else R.string.icons_card),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(checked = c.brandIcons, onCheckedChange = { c = c.copy(brandIcons = it) })
        }
        Text(stringResource(R.string.my_card_order_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Every item in the user's order: main fields and extra fields share one list, so the arrows move anything.
        var changing by remember { mutableStateOf<String?>(null) }
        var adding by remember { mutableStateOf(false) }
        val all = c.fullOrder()
        all.forEachIndexed { index, key ->
            val f = c.extraById(key)
            if (f == null) CoreRow(c, key, index, all.size) { c = it }
            else ExtraRow(c, f, index, all.size, onChange = { c = it }, onChangeType = { changing = f.id })
        }
        OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.add_field))
        }
        if (adding) FieldTypeDialog(onDismiss = { adding = false }) { t -> c = c.copy(extra = c.extra + MyField(t, "")); adding = false }
        changing?.let { id ->
            FieldTypeDialog(onDismiss = { changing = null }) { t ->
                c = c.copy(extra = c.extra.map { if (it.id == id) it.copy(type = t) else it }); changing = null
            }
        }
        Spacer(Modifier.height(4.dp))
        sizing?.let { kind ->
            SizeDialog(c, kind, onDismiss = { sizing = null }) { c = it; sizing = null }
        }
        // Save and Cancel at the bottom. Save keeps everything on this page (information, order, photo and QR sizes).
        Button(
            onClick = { onSave(c.copy(name = c.name.trim())) },
            enabled = c.name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.save)) }
        onCancel?.let { TextButton(onClick = it, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) } }
        Spacer(Modifier.height(24.dp))
    }
}

/** A tile on Edit info: a size with its own edit button (and an optional switch). */
@Composable
private fun SizeTile(title: String, value: String, enabled: Boolean, modifier: Modifier, toggle: (@Composable () -> Unit)? = null, onEdit: () -> Unit) {
    Card(modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                toggle?.invoke()
            }
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onEdit, enabled = enabled) {
                Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.my_card_edit_value))
            }
        }
    }
}

/**
 * The size editor for the photo or the QR code: a full-screen page showing the card at the same width as
 * My card, with the size bar below it. Done keeps the size, Cancel drops it.
 */
@Composable
private fun SizeDialog(start: MyCard, kind: String, onDismiss: () -> Unit, onDone: (MyCard) -> Unit) {
    var draft by remember { mutableStateOf(start) }
    val isQr = kind == "qr"
    val vcard = draft.toVCard()
    val qr = remember(vcard) { Qr.bitmap(vcard).asImageBitmap() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(if (isQr) R.string.my_card_qr_size_title else R.string.my_card_photo_size_title),
                style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MyCardView(draft)
                if (isQr && draft.qrVisible) Image(
                    qr, stringResource(R.string.my_card_qr),
                    Modifier.fillMaxWidth(draft.qrSize.coerceIn(25, 100) / 100f).aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp),
                )
            }
            val value = if (isQr) draft.qrSize.coerceIn(25, 100) else draft.photoSize.coerceIn(60, 100)
            Text("$value%", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (isQr) Slider(
                value = draft.qrSize.coerceIn(25, 100).toFloat(), onValueChange = { draft = draft.copy(qrSize = it.toInt()) },
                valueRange = 25f..100f, enabled = draft.qrVisible,
            ) else Slider(
                value = draft.photoSize.coerceIn(60, 100).toFloat(), onValueChange = { draft = draft.copy(photoSize = it.toInt()) },
                valueRange = 60f..100f,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
                Button(onClick = { onDone(draft) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

/** One main field on Edit info: a settings-style row with arrows to move it up or down. */
/** One extra field on Edit info: arrows to move it among all the items, its type, and ✕ to remove it. */
@Composable
private fun ExtraRow(c: MyCard, f: MyField, index: Int, count: Int, onChange: (MyCard) -> Unit, onChangeType: () -> Unit) {
    InfoRow(
        label = fieldLabel(f.type), value = f.value, keyboard = keyboardFor(f.type),
        singleLine = f.type != MyFieldType.ADDRESS,
        trailing = {
            IconButton(onClick = { onChange(c.moved(f.id, -1)) }, enabled = index > 0) {
                Icon(Icons.Filled.ArrowUpward, stringResource(R.string.my_card_move_up))
            }
            IconButton(onClick = { onChange(c.moved(f.id, 1)) }, enabled = index < count - 1) {
                Icon(Icons.Filled.ArrowDownward, stringResource(R.string.my_card_move_down))
            }
            IconButton(onClick = onChangeType) {
                Icon(fieldIcon(f.type), stringResource(R.string.myfield_change_type), Modifier.size(22.dp),
                    tint = if (c.brandIcons && f.type.isSocial) Color(f.type.brand.toInt()).let { if (f.type == MyFieldType.SNAPCHAT) Color(0xFF14161C) else it } else MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { onChange(c.copy(extra = c.extra.filter { it.id != f.id })) }) {
                Icon(Icons.Filled.Close, stringResource(R.string.myfield_remove))
            }
        },
        onChange = { v -> onChange(c.copy(extra = c.extra.map { if (it.id == f.id) it.copy(value = v) else it })) },
    )
}

@Composable
private fun CoreRow(c: MyCard, key: String, index: Int, count: Int, onChange: (MyCard) -> Unit) {
    val label = stringResource(
        when (key) {
            "name" -> R.string.col_name; "title" -> R.string.col_title; "company" -> R.string.col_company
            "mobile" -> R.string.myfield_phone; "email" -> R.string.col_email1; "website" -> R.string.website
            else -> R.string.col_services
        },
    )
    val keyboard = when (key) {
        "mobile" -> KeyboardType.Phone; "email" -> KeyboardType.Email; "website" -> KeyboardType.Uri; else -> KeyboardType.Text
    }
    InfoRow(
        label = label, value = c.coreValue(key), keyboard = keyboard, singleLine = key != "services",
        trailing = {
            IconButton(onClick = { onChange(c.moved(key, -1)) }, enabled = index > 0) {
                Icon(Icons.Filled.ArrowUpward, stringResource(R.string.my_card_move_up))
            }
            IconButton(onClick = { onChange(c.moved(key, 1)) }, enabled = index < count - 1) {
                Icon(Icons.Filled.ArrowDownward, stringResource(R.string.my_card_move_down))
            }
        },
        onChange = { v -> onChange(c.withCore(key, v)) },
    )
}

/** Picks the kind of field to add (or to change a field to). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldTypeDialog(onDismiss: () -> Unit, onPick: (MyFieldType) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.myfield_choose_type)) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MyFieldType.entries.forEach { t ->
                    androidx.compose.material3.AssistChip(
                        onClick = { onPick(t) }, label = { Text(fieldLabel(t)) },
                        leadingIcon = { Icon(fieldIcon(t), null, Modifier.size(18.dp)) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ColourButton(label: String, color: Color?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Box(
            Modifier.size(20.dp).clip(CircleShape).background(color ?: Color.Transparent)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(label, maxLines = 1)
    }
}

@Composable
private fun F(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    InfoRow(label, value, keyboard, singleLine = true, onChange = onChange)
}

/**
 * One line of the card's information, like a phone settings list: the name small above the value,
 * a pencil on the right that opens the edit box, and an optional extra button (trailing).
 */
@Composable
private fun InfoRow(
    label: String,
    value: String,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    var editingValue by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value.ifBlank { stringResource(R.string.my_card_not_set) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                    maxLines = if (singleLine) 1 else 3, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { editingValue = true }) { Icon(Icons.Filled.Edit, stringResource(R.string.my_card_edit_value)) }
            trailing?.invoke()
        }
        HorizontalDivider()
    }
    if (editingValue) {
        var draft by remember { mutableStateOf(value) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editingValue = false },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it }, singleLine = singleLine,
                    minLines = if (singleLine) 1 else 3, keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = { TextButton(onClick = { onChange(draft); editingValue = false }) { Text(stringResource(R.string.done)) } },
            dismissButton = { TextButton(onClick = { editingValue = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The card full screen at full brightness; the rotate icon turns it sideways. */
@Composable
private fun FullScreenCard(card: MyCard, onClose: () -> Unit) {
    var landscape by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            val attrs = window?.attributes
            val old = attrs?.screenBrightness
            attrs?.let { it.screenBrightness = 1f; window.attributes = it }
            onDispose { attrs?.let { it.screenBrightness = old ?: -1f; window.attributes = it } }
        }
        val density = LocalDensity.current
        var natural by remember { mutableStateOf(IntSize.Zero) }
        val qr = remember(card) { Qr.bitmap(card.toVCard(), 1000).asImageBitmap() }
        Box(Modifier.fillMaxSize().background(Color.White)) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                val cardWidth = if (landscape) maxHeight else maxWidth
                val boxW = with(density) { maxWidth.toPx() }
                val boxH = with(density) { maxHeight.toPx() }
                // Sideways, the card is scaled down if it would not fit the screen.
                val scale = if (!landscape || natural.width == 0 || natural.height == 0) 1f
                    else minOf(boxW / natural.height, boxH / natural.width)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(
                        Modifier.width(cardWidth).onSizeChanged { natural = it }
                            .graphicsLayer { rotationZ = if (landscape) 90f else 0f; scaleX = scale; scaleY = scale },
                    ) { MyCardView(card) }
                    if (!landscape && card.qrVisible) {
                        Spacer(Modifier.height(16.dp))
                        Image(qr, stringResource(R.string.my_card_qr), Modifier.fillMaxWidth(card.qrSize.coerceIn(25, 100) / 100f).aspectRatio(1f))
                    }
                }
            }
            IconButton(onClick = { landscape = !landscape }, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Filled.ScreenRotation, stringResource(R.string.my_card_rotate))
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)) { Text(stringResource(R.string.close)) }
        }
    }
}

// --- Sharing --------------------------------------------------------------------------

/** Shares the card's contact file (.vcf): opens straight into "Add contact" on the other phone. */
fun shareMyCardVcf(context: Context, card: MyCard) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, safeFileName(card.name) + ".vcf").apply { writeText(card.toVCard()) }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/x-vcard"
        putExtra(Intent.EXTRA_STREAM, Exporters.fileUri(context, file))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_my_card)))
}

private fun safeFileName(s: String) = s.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').ifEmpty { "my_card" }.take(40)
