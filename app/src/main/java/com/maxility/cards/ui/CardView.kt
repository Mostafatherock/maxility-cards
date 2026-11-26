package com.maxility.cards.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CustomField
import com.maxility.cards.data.LeadStage
import com.maxility.cards.util.ContactAction
import com.maxility.cards.util.ContactActions
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * The card as a clean contact page (like Android Contacts): header, one row of actions, and
 * grouped sections showing ONLY the fields that are filled. Editing happens on a separate form.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardViewContent(
    card: CardEntity,
    projectName: String?,
    customFields: List<CustomField>,
    phoneRegion: String,
    onOpenPhoto: (String) -> Unit,
    onAvatarClick: () -> Unit,
    onRecordMemo: () -> Unit,
    onPickProject: () -> Unit,
    audioPlayer: @Composable (String) -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // ---- Header ----
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(card, 96.dp, Modifier.clickable(onClick = onAvatarClick))
            Spacer(Modifier.height(12.dp))
            Text(
                card.name.ifEmpty { stringResource(R.string.unnamed_card) },
                style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
            )
            val sub = listOf(card.title, card.company).filter { it.isNotEmpty() }
            sub.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            if (card.imagePath.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                AssistChip(
                    onClick = { onOpenPhoto(card.imagePath) },
                    label = { Text(stringResource(R.string.business_card)) },
                    leadingIcon = { Icon(Icons.Filled.Badge, null, Modifier.size(18.dp)) },
                    trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp)) },
                )
            }
            // Stage and tags, small and quiet.
            val stage = LeadStage.of(card.stage)
            if (stage != null || card.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                    if (stage != null) StageBadge(stage)
                    card.tags.forEach { SmallChip(it) }
                }
            }
            val actions = quickActions(card, phoneRegion)
            if (actions.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    actions.forEach { a ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledIconButton(onClick = { a.run(context) }, modifier = Modifier.size(52.dp)) {
                                Icon(a.icon, stringResource(a.label))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(a.label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // ---- Contact details (only filled ones) ----
        val phones = card.phones.filter { it.number.isNotBlank() }
        val hasContact = phones.isNotEmpty() || card.emails.isNotEmpty() || card.websites.isNotEmpty() ||
            card.social.isNotEmpty() || card.address.isNotBlank()
        if (hasContact) Section {
            var first = true
            fun divider(): Boolean { val d = !first; first = false; return d }
            phones.forEach { p ->
                val acts = ContactActions.forPhone(p.number, phoneRegion)
                InfoRow(
                    icon = phoneIcon(p.label), label = p.label, value = p.number, divider = divider(),
                    onClick = { acts.firstOrNull()?.run(context) },
                    trailing = {
                        acts.getOrNull(1)?.let { wa ->
                            IconButton(onClick = { wa.run(context) }) {
                                Icon(Icons.AutoMirrored.Filled.Chat, stringResource(wa.label), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    },
                )
            }
            card.emails.forEach { e ->
                InfoRow(Icons.Filled.Email, stringResource(R.string.col_email1), e, divider(), onClick = { ContactActions.forEmail(e).first().run(context) })
            }
            card.websites.forEach { w ->
                InfoRow(Icons.Filled.Language, stringResource(R.string.website), w, divider(), onClick = { ContactActions.forWeb(w).first().run(context) })
            }
            card.social.forEach { s ->
                val acts = ContactActions.forSocial(s)
                InfoRow(
                    Icons.Filled.Link, stringResource(ContactActions.platformName(s)), s.substringAfter("://").removePrefix("www."),
                    divider(), onClick = { acts.firstOrNull()?.run(context) },
                )
            }
            if (card.address.isNotBlank()) {
                val open = { ContactActions.forAddress(card.address).first().run(context) }
                InfoRow(
                    Icons.Filled.Place, stringResource(R.string.col_address), card.address, divider(), onClick = open,
                    trailing = { MapThumbnail(Modifier.padding(start = 8.dp).clickable(onClick = open)) },
                    maxLines = 3,
                )
            }
        }

        // ---- Work details ----
        val customs = customFields.mapNotNull { f -> card.customValues[f.id]?.takeIf { it.isNotBlank() }?.let { f.name to it } }
        if (card.services.isNotBlank() || customs.isNotEmpty() || card.qrCodes.isNotEmpty()) Section {
            var first = true
            fun divider(): Boolean { val d = !first; first = false; return d }
            if (card.services.isNotBlank()) InfoRow(Icons.Filled.Work, stringResource(R.string.col_services), card.services, divider(), maxLines = 6)
            customs.forEach { (n, v) -> InfoRow(Icons.Filled.Business, n, v, divider(), maxLines = 6) }
            card.qrCodes.forEach { q ->
                val isLink = q.startsWith("http", true) || q.startsWith("www.", true)
                InfoRow(
                    Icons.Filled.QrCode, stringResource(R.string.col_qr_link), q, divider(),
                    onClick = if (isLink) ({ ContactActions.forWeb(q).first().run(context) }) else null,
                )
            }
        }

        // ---- Memo ----
        Section {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notes, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.col_memo), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRecordMemo) {
                        Text(stringResource(if (card.audioPath.isEmpty() && card.memoText.isEmpty()) R.string.add_a_memo else R.string.add_to_memo))
                    }
                }
                if (card.audioPath.isNotEmpty() && File(card.audioPath).exists()) audioPlayer(card.audioPath)
                if (card.memoText.isNotEmpty()) Text(card.memoText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 40.dp, top = 4.dp))
            }
        }

        // ---- Event / project and scan date ----
        Section {
            InfoRow(
                Icons.Filled.Folder, stringResource(R.string.col_project), projectName ?: stringResource(R.string.no_project),
                divider = false, onClick = onPickProject,
            )
            InfoRow(
                Icons.Filled.Schedule, stringResource(R.string.col_scanned),
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(card.createdAt)),
                divider = true,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) { Column { content() } }
}

/** One detail line: icon, small label, value; optional tap action and trailing widget. */
@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    divider: Boolean,
    onClick: (() -> Unit)? = null,
    maxLines: Int = 2,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        if (divider) HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
            }
            trailing?.invoke()
        }
    }
}

/** Mobile / Office / WhatsApp / Fax… → a fitting icon. */
private fun phoneIcon(label: String): ImageVector {
    val l = label.lowercase()
    return when {
        "whatsapp" in l -> Icons.AutoMirrored.Filled.Chat
        listOf("mob", "cell", "handy", "móvil", "portable", "celular", "telemóvel", "携帯", "手机", "手機", "휴대").any { it in l } -> Icons.Filled.PhoneAndroid
        else -> Icons.Filled.Call
    }
}

/** Round buttons under the name: call, WhatsApp, email, website, map (only those available). */
private fun quickActions(card: CardEntity, region: String): List<ContactAction> = buildList {
    card.phones.firstOrNull { it.number.isNotBlank() }?.let { addAll(ContactActions.forPhone(it.number, region).take(2)) }
    card.emails.firstOrNull()?.let { addAll(ContactActions.forEmail(it)) }
    card.websites.firstOrNull()?.let { w -> add(ContactAction(R.string.website, Icons.Filled.Language) { ContactActions.web(it, w) }) }
    if (card.address.isNotBlank()) addAll(ContactActions.forAddress(card.address))
}

/** A generic map-style tile (drawn in the app: offline, nothing sent anywhere). */
@Composable
private fun MapThumbnail(modifier: Modifier = Modifier) {
    val land = MaterialTheme.colorScheme.surfaceContainerHigh
    val road = MaterialTheme.colorScheme.surfaceContainerLowest
    val water = MaterialTheme.colorScheme.tertiaryContainer
    val pin = MaterialTheme.colorScheme.primary
    Box(modifier.size(56.dp).clip(RoundedCornerShape(8.dp))) {
        Canvas(Modifier.size(56.dp)) {
            val w = size.width; val h = size.height
            drawRect(land)
            drawPath(Path().apply { moveTo(0f, h * 0.72f); quadraticBezierTo(w * 0.4f, h * 0.6f, w, h * 0.9f); lineTo(w, h); lineTo(0f, h); close() }, water)
            val rw = w * 0.09f
            drawLine(road, Offset(0f, h * 0.35f), Offset(w, h * 0.25f), rw)
            drawLine(road, Offset(w * 0.3f, 0f), Offset(w * 0.45f, h), rw * 0.8f)
            drawLine(road, Offset(w * 0.7f, 0f), Offset(w * 0.8f, h * 0.7f), rw * 0.6f)
            // Pin
            val c = Offset(w * 0.56f, h * 0.42f)
            drawCircle(pin, radius = w * 0.13f, center = c)
            drawPath(Path().apply { moveTo(c.x - w * 0.1f, c.y + w * 0.06f); lineTo(c.x, c.y + w * 0.26f); lineTo(c.x + w * 0.1f, c.y + w * 0.06f); close() }, pin)
            drawCircle(road, radius = w * 0.05f, center = c)
            drawCircle(pin.copy(alpha = 0.25f), radius = w * 0.13f, center = c, style = Stroke(1f))
        }
    }
}
