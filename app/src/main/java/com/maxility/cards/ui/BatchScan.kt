package com.maxility.cards.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Duplicates
import com.maxility.cards.data.Phone
import com.maxility.cards.scan.ScanResult
import kotlinx.coroutines.Deferred

/** One card shot in batch mode: read and saved in the background while the next card is shot. */
class BatchItem(
    val id: Long, val preview: ImageBitmap, val frontPath: Deferred<String>, val result: Deferred<Result<ScanResult>>,
    /** Photo of the back, empty when the card has no back. */
    val backPath: Deferred<String>? = null,
)

/**
 * Batch cards are kept as a draft (their photo files) as soon as they're shot, so leaving the camera, pressing
 * Back or the app closing never loses them; an unfinished batch comes back to the review screen next time.
 */
object BatchDrafts {
    private fun prefs(c: android.content.Context) = c.getSharedPreferences("batch_drafts", android.content.Context.MODE_PRIVATE)
    fun load(c: android.content.Context): List<Pair<String, String>> = runCatching {
        val a = org.json.JSONArray(prefs(c).getString("list", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> o.optString("front") to o.optString("back") } }
            .filter { java.io.File(it.first).exists() }
    }.getOrDefault(emptyList())
    fun save(c: android.content.Context, list: List<Pair<String, String>>) = prefs(c).edit()
        .putString("list", org.json.JSONArray(list.map { org.json.JSONObject().put("front", it.first).put("back", it.second) }).toString()).apply()
    fun clear(c: android.content.Context) = prefs(c).edit().remove("list").apply()
}

/** A batch card as reviewed: the read details (editable) and whether to keep it. */
data class BatchDraft(
    val item: BatchItem,
    val name: String = "", val company: String = "", val email: String = "", val phone: String = "",
    val keep: Boolean = true, val ready: Boolean = false, val failed: Boolean = false,
    val result: ScanResult? = null, val duplicateOf: CardEntity? = null,
) {
    /** The card to save: the read result with the user's corrections. */
    fun toCard(imagePath: String): CardEntity? {
        val r = result ?: return null
        val p = r.card
        val rest = p.phones.drop(1)
        val phones = if (phone.isBlank()) rest else listOf(Phone(p.phones.firstOrNull()?.label ?: "Phone", phone.trim())) + rest
        return CardEntity(
            name = name.trim(), title = p.title, company = company.trim(), phones = phones,
            emails = (listOfNotNull(email.trim().takeIf { it.isNotEmpty() }) + p.emails.drop(1)).distinct(),
            websites = p.websites, address = p.address, services = p.services, qrCodes = r.qrCodes, rawText = r.rawText,
            imagePath = imagePath, social = p.social, locations = p.locations,
        )
    }
}

/**
 * Review screen after batch scanning: one row per card (photo, name, company, email, phone, all editable),
 * untick to skip, retake one, tags / stage for all, then "Save selected".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchReviewScreen(
    items: List<BatchItem>,
    existing: List<CardEntity>,
    tagOptions: List<String>,
    onRetake: (BatchItem) -> Unit,
    onSave: (List<Pair<BatchDraft, BatchItem>>, tags: List<String>, stage: String) -> Unit,
    onClose: () -> Unit,
) {
    val drafts = remember { mutableStateListOf<BatchDraft>().apply { items.forEach { add(BatchDraft(it)) } } }
    // Fill each row once its card has been read.
    items.forEach { item ->
        LaunchedEffect(item.id) {
            val r = item.result.await()
            val i = drafts.indexOfFirst { it.item.id == item.id }.takeIf { it >= 0 } ?: return@LaunchedEffect
            drafts[i] = r.fold(
                onSuccess = { res ->
                    val p = res.card
                    val probe = CardEntity(name = p.name, company = p.company, phones = p.phones, emails = p.emails)
                    drafts[i].copy(
                        name = p.name, company = p.company, email = p.emails.firstOrNull().orEmpty(),
                        phone = p.phones.firstOrNull()?.number.orEmpty(), ready = true, result = res,
                        duplicateOf = Duplicates.findMatch(probe, existing),
                    )
                },
                onFailure = { drafts[i].copy(ready = true, failed = true, keep = false) },
            )
        }
    }
    val tags = remember { mutableStateListOf<String>() }
    var stage by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Long?>(null) }
    val selected = drafts.count { it.keep && it.ready && !it.failed }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.batch_review_title, drafts.size)) },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.close)) } },
                )
            },
            bottomBar = {
                Button(
                    onClick = { onSave(drafts.filter { it.keep && it.ready && !it.failed }.map { it to it.item }, tags.toList(), stage) },
                    enabled = selected > 0 && drafts.all { it.ready },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
                ) { Text(stringResource(R.string.batch_save_selected, selected)) }
            },
        ) { padding ->
            LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    // Tags and stage applied to every saved card.
                    SectionBox { Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.batch_tags_all), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        TagPicker(options = tagOptions, selected = tags, stage = stage, onStage = { stage = it })
                    } }
                }
                items(drafts, key = { it.item.id }) { d ->
                    val i = drafts.indexOf(d)
                    SectionBox {
                        Column(Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = d.keep, onCheckedChange = { drafts[i] = d.copy(keep = it) }, enabled = d.ready && !d.failed)
                                Image(d.item.preview, null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(88.dp).height(55.dp).clip(RoundedCornerShape(6.dp)))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    when {
                                        !d.ready -> Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.batch_reading))
                                        }
                                        d.failed -> Text(stringResource(R.string.read_failed), color = MaterialTheme.colorScheme.error)
                                        else -> {
                                            Text(d.name.ifBlank { d.company.ifBlank { stringResource(R.string.unnamed_card) } }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (d.company.isNotBlank() && d.name.isNotBlank()) Text(d.company, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            listOf(d.email, d.phone).filter { it.isNotBlank() }.forEach {
                                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                IconButton(onClick = { onRetake(d.item) }) { Icon(Icons.Filled.Refresh, stringResource(R.string.batch_retake)) }
                            }
                            d.duplicateOf?.let { dup ->
                                Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Warning, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.batch_duplicate, dup.name.ifBlank { dup.company }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (d.ready && !d.failed) {
                                if (editing == d.item.id) {
                                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(d.name, { drafts[i] = drafts[i].copy(name = it) }, label = { Text(stringResource(R.string.col_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(d.company, { drafts[i] = drafts[i].copy(company = it) }, label = { Text(stringResource(R.string.col_company)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(d.email, { drafts[i] = drafts[i].copy(email = it) }, label = { Text(stringResource(R.string.col_email1)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(d.phone, { drafts[i] = drafts[i].copy(phone = it) }, label = { Text(stringResource(R.string.col_phone1)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        TextButton(onClick = { editing = null }) { Text(stringResource(R.string.ok)) }
                                    }
                                } else TextButton(onClick = { editing = d.item.id }) { Text(stringResource(R.string.batch_fix)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
