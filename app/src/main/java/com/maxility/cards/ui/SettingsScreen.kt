package com.maxility.cards.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.maxility.cards.R
import java.util.Locale
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.maxility.cards.data.AppSettings
import com.maxility.cards.data.SkipSide

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: AppSettings, onBack: () -> Unit) {
    var pickingCountry by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).padding(16.dp)) {
            Text("“No back” button position", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "After the front photo, a big ✕ button lets you skip the back of the card. " +
                    "Put it on the side your thumb reaches when holding the phone in one hand.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            SkipSide.entries.forEach { side ->
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(settings.skipSide == side, onClick = { settings.updateSkipSide(side) }, role = Role.RadioButton)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.skipSide == side, onClick = null)
                    Spacer(Modifier.width(10.dp))
                    Text(if (side == SkipSide.Right) "Right side (right hand)" else "Left side (left hand)")
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.settings_country_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.settings_country_help), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { pickingCountry = true }, modifier = Modifier.padding(top = 8.dp)) {
                Text(countryLabel(settings.phoneRegion))
            }
        }
    }

    if (pickingCountry) {
        CountryPicker(
            current = settings.phoneRegion,
            onDismiss = { pickingCountry = false },
            onPick = { settings.updatePhoneRegion(it); pickingCountry = false },
        )
    }
}

/** "🇦🇪 United Arab Emirates (+971)" */
private fun countryLabel(region: String): String {
    val code = PhoneNumberUtil.getInstance().getCountryCodeForRegion(region)
    val flag = if (region.length == 2) region.uppercase().map { Character.toChars(0x1F1E6 + (it - 'A')).concatToString() }.joinToString("") else ""
    return "$flag ${Locale("", region).displayCountry} (+$code)"
}

@Composable
private fun CountryPicker(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val all = remember {
        PhoneNumberUtil.getInstance().supportedRegions.sortedBy { Locale("", it).displayCountry }
    }
    val shown = all.filter { query.isBlank() || countryLabel(it).contains(query.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_country_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.settings_country_search)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(shown) { region ->
                        Text(
                            countryLabel(region),
                            fontWeight = if (region == current) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(region) }.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
