package com.maxility.cards.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.ColumnPrefs
import com.maxility.cards.data.CustomColumn
import com.maxility.cards.data.CustomField
import kotlinx.coroutines.launch

/** Choose which columns show in the sheet / exports and their order; add your own fields. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColumnsScreen(prefs: ColumnPrefs, repo: CardRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val custom by remember { repo.observeCustomFields() }.collectAsState(initial = emptyList())
    val all = prefs.ordered(custom)
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<CustomField?>(null) }
    var deleting by remember { mutableStateOf<CustomField?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.columns_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
                actions = { TextButton(onClick = prefs::reset) { Text(stringResource(R.string.reset)) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.add_field)) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item {
                Text(
                    stringResource(R.string.columns_help),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            itemsIndexed(all, key = { _, c -> c.key }) { i, col ->
                val customDef = (col as? CustomColumn)?.def
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = col.key !in prefs.hiddenKeys, onCheckedChange = { prefs.setVisible(col, it) })
                    Column(Modifier.weight(1f)) {
                        Text(col.label(context))
                        if (customDef != null) {
                            Text(
                                stringResource(R.string.custom_field),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (customDef != null) {
                        IconButton(onClick = { renaming = customDef }) {
                            Icon(Icons.Filled.Edit, stringResource(R.string.edit_field), Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = { prefs.move(all, col, -1) }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.move_up, col.label(context)))
                    }
                    IconButton(onClick = { prefs.move(all, col, 1) }, enabled = i < all.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.move_down, col.label(context)))
                    }
                }
                HorizontalDivider()
            }
            item { Spacer(Modifier.size(96.dp)) }
        }
    }

    if (adding) {
        FieldNameDialog(
            title = stringResource(R.string.new_field),
            initial = "",
            confirm = stringResource(R.string.create),
            onDismiss = { adding = false },
            onConfirm = { name -> adding = false; scope.launch { repo.createCustomField(name) } },
        )
    }
    renaming?.let { f ->
        FieldNameDialog(
            title = stringResource(R.string.edit_field),
            initial = f.name,
            confirm = stringResource(R.string.save),
            onDismiss = { renaming = null },
            onConfirm = { name -> renaming = null; scope.launch { repo.renameCustomField(f, name) } },
            onDelete = { renaming = null; deleting = f },
        )
    }
    deleting?.let { f ->
        fun delete(keep: Boolean) {
            deleting = null
            scope.launch {
                repo.deleteCustomField(f, keepInOtherInfo = keep)
                prefs.forget(CustomColumn(f))
            }
        }
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_field_title, f.name)) },
            text = {
                Column {
                    Text(stringResource(R.string.delete_field_question))
                    TextButton(onClick = { delete(true) }) { Text(stringResource(R.string.delete_field_keep)) }
                    TextButton(onClick = { delete(false) }) {
                        Text(stringResource(R.string.delete_field_drop), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun FieldNameDialog(
    title: String,
    initial: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text(stringResource(R.string.field_name)) },
                    placeholder = { Text(stringResource(R.string.field_name_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.field_name_help),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (onDelete != null) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete_field), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
