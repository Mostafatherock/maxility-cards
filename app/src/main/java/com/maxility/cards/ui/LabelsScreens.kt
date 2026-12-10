package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.LabelColours
import com.maxility.cards.data.LabelStore
import com.maxility.cards.data.LabelStage
import com.maxility.cards.data.LabelTag
import com.maxility.cards.data.LeadStage
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

/** A small colour dot; no colour shows as a grey ring. */
@Composable
fun ColourDot(colour: Int, size: androidx.compose.ui.unit.Dp = 12.dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (colour == 0) MaterialTheme.colorScheme.outlineVariant else Color(colour)),
    )
}

/** The palette, one tap per colour. The first swatch is "no colour". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColourPalette(selected: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LabelColours.palette.forEach { c ->
            Box(
                Modifier.size(32.dp).clip(CircleShape)
                    .background(if (c == 0) MaterialTheme.colorScheme.surfaceVariant else Color(c))
                    .clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (c == selected) Icon(
                    Icons.Filled.Check, null,
                    tint = if (c == 0 || c == 0xFFFDD835.toInt()) Color.Black else Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** A tag or stage chip; a coloured one gets its colour as a tint. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabelChip(text: String, colour: Int, selected: Boolean, onClick: () -> Unit) {
    val dot: (@Composable () -> Unit)? = if (colour != 0) ({ ColourDot(colour, 10.dp) }) else null
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = dot,
    )
}

/**
 * Settings → Labels: the user's labels (tags) or stages. Add, rename, colour and remove each one.
 * Removing a label keeps the text on the cards that already have it.
 */
@Composable
fun LabelsEditorDialog(stages: Boolean, onDismiss: () -> Unit) {
    val labels = MaxilityApp.instance.labels
    var editing by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val title = stringResource(if (stages) R.string.settings_tags_stages else R.string.settings_tags_tags)
    val existsText = stringResource(R.string.labels_exists)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (stages) {
                    labels.stages.forEach { s ->
                        LabelRow(labels.stageName(s.id), s.colour, onClick = { editing = s.id })
                    }
                } else {
                    labels.tags.forEach { t -> LabelRow(t.name, t.colour, onClick = { editing = t.name }) }
                }
                if ((if (stages) labels.stages.isEmpty() else labels.tags.isEmpty())) {
                    Text(stringResource(R.string.labels_none_yet), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it.replace("\n", "") },
                        placeholder = { Text(stringResource(R.string.labels_add_hint)) }, singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        val ok = if (stages) labels.addStage(newName) != null else labels.addTag(newName)
                        if (ok) newName = "" else message = existsText
                    }) { Icon(Icons.Filled.Add, stringResource(R.string.labels_add)) }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )

    editing?.let { key ->
        if (stages) StageEditDialog(labels, key) { editing = null }
        else TagEditDialog(labels, key) { editing = null }
    }
}

@Composable
private fun LabelRow(text: String, colour: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColourDot(colour)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TagEditDialog(labels: LabelStore, name: String, onClose: () -> Unit) {
    val tag = labels.tags.firstOrNull { it.name == name } ?: return onClose()
    var newName by remember(name) { mutableStateOf(tag.name) }
    var colour by remember(name) { mutableStateOf(tag.colour) }
    var confirmRemove by remember(name) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.labels_edit)) },
        text = {
            Column {
                OutlinedTextField(value = newName, onValueChange = { newName = it.replace("\n", "") }, singleLine = true,
                    label = { Text(stringResource(R.string.labels_name)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.labels_colour), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                ColourPalette(colour) { colour = it }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { confirmRemove = true }) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.delete))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                labels.renameTag(tag.name, newName)
                labels.setTagColour(labels.tags.firstOrNull { it.name.equals(newName.trim(), true) }?.name ?: tag.name, colour)
                onClose()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        text = { Text(stringResource(R.string.labels_remove_tag_help, tag.name)) },
        confirmButton = { TextButton(onClick = { labels.removeTag(tag.name); onClose() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun StageEditDialog(labels: LabelStore, id: String, onClose: () -> Unit) {
    val stage = labels.stages.firstOrNull { it.id == id } ?: return onClose()
    val builtIn = LeadStage.of(id) != null
    var newName by remember(id) { mutableStateOf(labels.stageName(id)) }
    var colour by remember(id) { mutableStateOf(stage.colour) }
    var confirmRemove by remember(id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.labels_edit)) },
        text = {
            Column {
                OutlinedTextField(value = newName, onValueChange = { newName = it.replace("\n", "") }, singleLine = true,
                    label = { Text(stringResource(R.string.labels_name)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.labels_colour), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                ColourPalette(colour) { colour = it }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { confirmRemove = true }) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.delete))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (newName.trim() != labels.stageName(id)) labels.renameStage(id, newName)
                labels.setStageColour(id, colour)
                onClose()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        text = { Text(stringResource(R.string.labels_remove_stage_help, labels.stageName(id))) },
        confirmButton = { TextButton(onClick = { labels.removeStage(id); onClose() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** "+ New label" / "+ New stage": asks for a name and returns it. */
@Composable
fun NewLabelDialog(title: String, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it.replace("\n", "") }, singleLine = true,
                placeholder = { Text(stringResource(R.string.labels_add_hint)) }, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onAdd(name) }) { Text(stringResource(R.string.labels_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The stage dropdown: "No stage", every stage, then "+ New stage". */
@Composable
fun StageDropdown(stage: String, onStage: (String) -> Unit) {
    val labels = MaxilityApp.instance.labels
    var open by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val current = labels.stages.firstOrNull { it.id == stage }
    Box {
        OutlinedButton(onClick = { open = true }) {
            if (current != null) ColourDot(current.colour, 10.dp)
            if (current != null) Spacer(Modifier.width(6.dp))
            Text(if (stage.isNotEmpty()) labels.stageName(stage) else stringResource(R.string.col_stage), maxLines = 1)
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.stage_none)) }, onClick = { onStage(""); open = false })
            labels.stages.forEach { s ->
                DropdownMenuItem(
                    text = { Row(verticalAlignment = Alignment.CenterVertically) { ColourDot(s.colour, 10.dp); Spacer(Modifier.width(8.dp)); Text(labels.stageName(s.id)) } },
                    trailingIcon = { if (s.id == stage) Icon(Icons.Filled.Check, null) },
                    onClick = { onStage(s.id); open = false },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.labels_new_stage), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) },
                onClick = { open = false; creating = true },
            )
        }
    }
    if (creating) NewLabelDialog(stringResource(R.string.labels_new_stage), onDismiss = { creating = false }) { name ->
        labels.addStage(name)?.let { onStage(it) }
        creating = false
    }
}

/**
 * The labels (tags) dropdown: a tick per label, then "+ New label". The text on the button lists the
 * chosen labels. [selected] is changed in place, like the other pickers on the pop-up.
 */
@Composable
fun LabelsDropdown(selected: MutableList<String>, options: List<String>) {
    val labels = MaxilityApp.instance.labels
    var open by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    // Labels from Settings first, then the ones already used on cards, then any chosen here.
    val all = (labels.tags.map { it.name } + options + selected).distinctBy { it.lowercase() }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(
                if (selected.isEmpty()) stringResource(R.string.labels_dropdown) else selected.joinToString(", "),
                maxLines = 1,
            )
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            all.forEach { t ->
                val on = t in selected
                DropdownMenuItem(
                    text = { Row(verticalAlignment = Alignment.CenterVertically) { ColourDot(labels.tagColour(t), 10.dp); Spacer(Modifier.width(8.dp)); Text(t) } },
                    leadingIcon = { Icon(if (on) Icons.Filled.Check else Icons.Filled.Add, null, Modifier.size(18.dp),
                        tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = { if (on) selected.remove(t) else selected.add(t) },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.labels_new_label), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) },
                onClick = { open = false; creating = true },
            )
        }
    }
    if (creating) NewLabelDialog(stringResource(R.string.labels_new_label), onDismiss = { creating = false }) { name ->
        val t = name.trim().trim(',', ';')
        if (t.isNotEmpty()) {
            labels.addTag(t)
            val existing = all.firstOrNull { it.equals(t, true) } ?: t
            if (existing !in selected) selected.add(existing)
        }
        creating = false
    }
}

/**
 * On the card page (view mode): the stage and labels, with "+ Add" like Activity history.
 * [onChange] saves the new stage and labels straight away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabelsSection(card: CardEntity, onChange: (String, List<String>) -> Unit) {
    val labels = MaxilityApp.instance.labels
    var editing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(stringResource(R.string.labels_section), Modifier.weight(1f))
        TextButton(onClick = { editing = true }) {
            Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.labels_add))
        }
    }
    SectionBox {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (card.stage.isEmpty() && card.tags.isEmpty()) {
                Text(stringResource(R.string.labels_empty), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (card.stage.isNotEmpty()) LabelChip(labels.stageName(card.stage), labels.stageColour(card.stage), true) {}
                card.tags.forEach { t -> LabelChip(t, labels.tagColour(t), true) {} }
            }
        }
    }
    if (editing) LabelsPickerDialog(card.stage, card.tags, onDismiss = { editing = false }) { stage, tags ->
        editing = false
        onChange(stage, tags)
    }
}

@Composable
private fun LabelsPickerDialog(stage: String, tags: List<String>, onDismiss: () -> Unit, onSave: (String, List<String>) -> Unit) {
    var s by remember { mutableStateOf(stage) }
    val chosen = remember { mutableStateListOf<String>().apply { addAll(tags) } }
    val options = MaxilityApp.instance.labels.tags.map { it.name }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.labels_section)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.labels_tags_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    LabelsDropdown(selected = chosen, options = options)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.labels_stages_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    StageDropdown(stage = s, onStage = { s = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(s, chosen.toList()) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
