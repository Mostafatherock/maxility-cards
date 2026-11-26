package com.maxility.cards.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.maxility.cards.R
import java.util.Locale

/**
 * Languages the app is translated into. Each tag needs a matching res/values-xx folder
 * and an entry in res/xml/locales_config.xml (Android 13+ per-app language screen).
 */
val APP_LANGUAGES = listOf(
    "en", "de", "es", "fr", "it", "pt-PT", "pt-BR", "nl", "da", "sv", "nb", "fi",
    "pl", "cs", "sk", "hu", "ro", "sl", "hr", "el", "ru", "uk", "tr",
    "ja", "ko", "zh-Hans", "zh-Hant", "ms",
)

/** Country whose flag stands for each language (the name is always shown next to it). */
private val FLAG_REGION = mapOf(
    "en" to "GB", "de" to "DE", "es" to "ES", "fr" to "FR", "it" to "IT", "pt-PT" to "PT", "pt-BR" to "BR",
    "nl" to "NL", "da" to "DK", "sv" to "SE", "nb" to "NO", "fi" to "FI", "pl" to "PL", "cs" to "CZ",
    "sk" to "SK", "hu" to "HU", "ro" to "RO", "sl" to "SI", "hr" to "HR", "el" to "GR", "ru" to "RU",
    "uk" to "UA", "tr" to "TR", "ja" to "JP", "ko" to "KR", "zh-Hans" to "CN", "zh-Hant" to "TW", "ms" to "MY",
)

/** "🇩🇪" for "de". */
fun languageFlag(tag: String): String =
    FLAG_REGION[tag]?.map { Character.toChars(0x1F1E6 + (it - 'A')).concatToString() }?.joinToString("") ?: "🌐"

/** The chosen app language tag, or null for "phone default". */
fun currentAppLanguage(): String? =
    AppCompatDelegate.getApplicationLocales().takeIf { !it.isEmpty }?.get(0)?.let { chosen ->
        // Match back to our list (Android may hand back e.g. "in" for Indonesian or add a region).
        APP_LANGUAGES.firstOrNull { Locale.forLanguageTag(it) == chosen }
            ?: APP_LANGUAGES.firstOrNull { Locale.forLanguageTag(it).language == chosen.language }
    }

/** Switches the app language; the screen is recreated in the new language. Null = phone default. */
fun setAppLanguage(tag: String?) {
    AppCompatDelegate.setApplicationLocales(
        if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
    )
}

/** "日本語" : the language's name in its own language, so people can find theirs. */
fun nativeLanguageName(tag: String): String {
    val l = Locale.forLanguageTag(tag)
    return l.getDisplayName(l).replaceFirstChar { it.titlecase(l) }
}

@Composable
fun AppLanguageDialog(onDismiss: () -> Unit) {
    val current = currentAppLanguage()
    val here = Locale.getDefault()
    val sorted = remember { APP_LANGUAGES.sortedBy { nativeLanguageName(it).lowercase() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_app_language)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item {
                    LanguageRow(stringResource(R.string.lang_phone_default), null, current == null) {
                        onDismiss(); setAppLanguage(null)
                    }
                }
                items(sorted) { tag ->
                    val native = nativeLanguageName(tag)
                    val local = Locale.forLanguageTag(tag).getDisplayName(here).replaceFirstChar { it.titlecase(here) }
                    LanguageRow("${languageFlag(tag)}  $native", local.takeIf { it != native }, tag == current) {
                        onDismiss(); setAppLanguage(tag)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun LanguageRow(name: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Text(name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}
