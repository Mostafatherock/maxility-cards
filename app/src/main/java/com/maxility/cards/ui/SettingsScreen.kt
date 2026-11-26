package com.maxility.cards.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.maxility.cards.scan.CardScript
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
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
import com.maxility.cards.data.MyCardStore
import com.maxility.cards.data.SkipSide
import com.maxility.cards.data.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: AppSettings, myCard: MyCardStore, onBack: () -> Unit) {
    var pickingCountry by remember { mutableStateOf(false) }
    var pickingLanguage by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(stringResource(R.string.settings_app_language), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.settings_app_language_help), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { pickingLanguage = true }, modifier = Modifier.padding(top = 8.dp)) {
                Text(currentAppLanguage()?.let { "${languageFlag(it)}  ${nativeLanguageName(it)}" } ?: stringResource(R.string.lang_phone_default))
            }
            Spacer(Modifier.height(24.dp))

            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
            listOf(ThemeMode.System to R.string.theme_system, ThemeMode.Light to R.string.theme_light, ThemeMode.Dark to R.string.theme_dark)
                .forEach { (mode, label) ->
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(settings.themeMode == mode, onClick = { settings.updateThemeMode(mode) }, role = Role.RadioButton)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = settings.themeMode == mode, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(label))
                    }
                }
            Spacer(Modifier.height(24.dp))

            Text(stringResource(R.string.settings_list_picture), style = MaterialTheme.typography.titleMedium)
            listOf(true to R.string.list_picture_card, false to R.string.list_picture_contact).forEach { (on, label) ->
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(settings.listCardPhoto == on, onClick = { settings.updateListCardPhoto(on) }, role = Role.RadioButton)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.listCardPhoto == on, onClick = null)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(label))
                }
            }
            Spacer(Modifier.height(24.dp))

            // QR code on "My card": show / hide and size (used on the card screen and full screen).
            Text(stringResource(R.string.settings_my_card_qr), style = MaterialTheme.typography.titleMedium)
            QrSizeControl(myCard.card, onChange = myCard::save)
            Spacer(Modifier.height(24.dp))

            Text(stringResource(R.string.settings_start_title), style = MaterialTheme.typography.titleMedium)
            listOf(true to R.string.start_camera, false to R.string.start_home).forEach { (cam, label) ->
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(settings.startOnCamera == cam, onClick = { settings.updateStartOnCamera(cam) }, role = Role.RadioButton)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.startOnCamera == cam, onClick = null)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(label))
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.settings_skip_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.settings_skip_help),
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
                    Text(stringResource(if (side == SkipSide.Right) R.string.side_right else R.string.side_left))
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.settings_languages_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.settings_languages_help), style = MaterialTheme.typography.bodyMedium)
            val context = LocalContext.current
            CardScript.entries.forEach { script ->
                val on = script in settings.cardScripts
                Row(
                    Modifier.fillMaxWidth().clickable {
                        settings.setCardScript(script, !on)
                        if (!on) requestDownload(context, script)
                    }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = on, onCheckedChange = null)
                    Spacer(Modifier.width(10.dp))
                    Text(scriptName(script))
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

    if (pickingLanguage) AppLanguageDialog(onDismiss = { pickingLanguage = false })

    if (pickingCountry) {
        CountryPicker(
            current = settings.phoneRegion,
            onDismiss = { pickingCountry = false },
            onPick = { settings.updatePhoneRegion(it); pickingCountry = false },
        )
    }
}

/** Names shown in their own script, so they're recognisable whatever the app language. */
private fun scriptName(script: CardScript) = when (script) {
    CardScript.Chinese -> "中文 (Chinese)"
    CardScript.Japanese -> "日本語 (Japanese)"
    CardScript.Korean -> "한국어 (Korean)"
    CardScript.Devanagari -> "हिन्दी / देवनागरी (Hindi, Marathi, Nepali)"
}

/** Asks Google Play services to download that language's reader now, rather than at the first scan. */
private fun requestDownload(context: Context, script: CardScript) {
    runCatching {
        ModuleInstall.getClient(context)
            .installModules(ModuleInstallRequest.newBuilder().addApi(script.client()).build())
            .addOnSuccessListener { Toast.makeText(context, R.string.language_ready, Toast.LENGTH_SHORT).show() }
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
