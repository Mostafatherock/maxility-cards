package com.maxility.cards.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.maxility.cards.R

/*
 * Shared building blocks (design-system/README.md): every screen uses these so the same thing looks the
 * same everywhere: rounded section boxes on the page background, rows with an icon, a small label above
 * the value, dividers between rows, and one chip style.
 */

/** A rounded group of rows, set off from the page by tone (no shadow). */
@Composable
fun SectionBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) { Column { content() } }
}

/** Small title above a [SectionBox] ("Display", "Scanning"…). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Divider between rows of a section, indented past the icon column. */
@Composable
fun RowDivider(indent: Boolean = true) {
    HorizontalDivider(
        Modifier.padding(start = if (indent) 56.dp else 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * One row: icon, label (small, above) and value, optional tap action and trailing widget.
 * Used for contact details and for settings ("Theme" / "Phone default").
 */
@Composable
fun DetailRow(
    icon: ImageVector?,
    label: String,
    value: String?,
    divider: Boolean = false,
    onClick: (() -> Unit)? = null,
    maxLines: Int = 2,
    labelOnTop: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        if (divider) RowDivider(indent = icon != null)
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                if (labelOnTop) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!value.isNullOrEmpty()) Text(value, style = MaterialTheme.typography.bodyLarge, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
                } else {
                    // Settings style: the name in body text, the current value underneath in the muted colour.
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    if (!value.isNullOrEmpty()) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}

/** A settings row: name with the current value underneath. */
@Composable
fun SettingsRow(
    icon: ImageVector?,
    title: String,
    value: String? = null,
    divider: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) = DetailRow(icon, title, value, divider, onClick, maxLines = 2, labelOnTop = false, trailing = trailing)

/** The one chip style for tags, stages and small badges. */
@Composable
fun SmallChip(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer, textColor: Color = MaterialTheme.colorScheme.onSecondaryContainer, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(4.dp), color = color, modifier = modifier) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * Small (?) button next to a line on the plans / AI Pack screens. Opens a short sheet explaining what the line
 * means (works offline and keeps the user on the purchase screen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoButton(title: String, body: String, modifier: Modifier = Modifier, illustration: (@Composable () -> Unit)? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier.size(32.dp)) {
        Icon(
            Icons.AutoMirrored.Filled.HelpOutline, stringResource(R.string.info_more, title),
            Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (open) ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.heightIn(min = 8.dp))
            illustration?.let { it(); Spacer(Modifier.heightIn(min = 12.dp)) }
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
