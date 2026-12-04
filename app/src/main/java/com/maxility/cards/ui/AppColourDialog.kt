package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.AppSettings

/** Name of the current app colour for the Settings row. */
@Composable
fun appColourLabel(argb: Long): String = when (argb) {
    AppColors.WALLPAPER -> stringResource(R.string.app_colour_wallpaper)
    AppColors.DEFAULT -> stringResource(R.string.app_colour_blue)
    0xFF0B6E4FL -> stringResource(R.string.app_colour_green)
    0xFF00796BL -> stringResource(R.string.app_colour_teal)
    0xFF6A3FB5L -> stringResource(R.string.app_colour_purple)
    0xFFC62828L -> stringResource(R.string.app_colour_red)
    0xFFE65100L -> stringResource(R.string.app_colour_orange)
    0xFF4A4F57L -> stringResource(R.string.app_colour_grey)
    else -> stringResource(R.string.app_colour_custom)
}

/** Settings → App colour: presets, wallpaper colours (Android 12+) and a custom colour. Applies right away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppColourDialog(settings: AppSettings, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_colour)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.app_colour_help), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppColors.presets.forEach { argb ->
                        Swatch(Color(argb.toInt()), settings.appColor == argb) { settings.updateAppColor(argb) }
                    }
                    if (AppColors.wallpaperAvailable) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(if (settings.appColor == AppColors.WALLPAPER) 3.dp else 1.dp,
                                    if (settings.appColor == AppColors.WALLPAPER) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable { settings.updateAppColor(AppColors.WALLPAPER) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Wallpaper, stringResource(R.string.app_colour_wallpaper)) }
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(if (settings.appColor !in AppColors.presets && settings.appColor != AppColors.WALLPAPER) 3.dp else 1.dp,
                                MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable { custom = true },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Colorize, stringResource(R.string.app_colour_custom)) }
                }
                Text(appColourLabel(settings.appColor), style = MaterialTheme.typography.bodyMedium)
                // Live preview: the button below already uses the chosen colour.
                Button(onClick = {}) { Text(stringResource(R.string.app_colour_preview)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
    if (custom) {
        val start = if (settings.appColor == AppColors.WALLPAPER) Color(AppColors.DEFAULT.toInt()) else Color(settings.appColor.toInt())
        ColourPickerDialog(
            title = stringResource(R.string.app_colour_custom), initial = start, fromPhoto = emptyList(), recent = emptyList(),
            allowNone = false, onDismiss = { custom = false },
        ) { picked -> picked?.let { settings.updateAppColor(it.toArgb().toLong() and 0xFFFFFFFFL) } }
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(color)
            .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { if (selected) Icon(Icons.Filled.Check, null, tint = if (color.luminance() > 0.45f) Color.Black else Color.White) }
}

