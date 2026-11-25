package com.maxility.cards.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.maxility.cards.data.ColumnPrefs

/** Choose which columns show in the sheet / exports, and their order. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColumnsScreen(prefs: ColumnPrefs, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Columns") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = prefs::reset) { Text("Reset") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item {
                Text(
                    "Tick the columns to show. Use the arrows to change their order. " +
                        "The same order is used in the sheet and in CSV exports.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            itemsIndexed(prefs.order, key = { _, c -> c.name }) { i, col ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = col !in prefs.hidden, onCheckedChange = { prefs.setVisible(col, it) })
                    Text(col.label, modifier = Modifier.weight(1f))
                    IconButton(onClick = { prefs.move(col, -1) }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, "Move ${col.label} up")
                    }
                    IconButton(onClick = { prefs.move(col, 1) }, enabled = i < prefs.order.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown, "Move ${col.label} down")
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
