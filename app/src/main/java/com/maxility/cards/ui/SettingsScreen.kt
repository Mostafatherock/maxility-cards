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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import android.content.Context
import android.widget.Toast
import androidx.compose.material3.Checkbox
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Textsms
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WorkspacePremium
import com.maxility.cards.BuildConfig
import com.maxility.cards.ai.AiService
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wifi
import androidx.activity.result.IntentSenderRequest
import android.text.format.DateUtils
import com.maxility.cards.sync.CloudSync
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sell
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.ColumnPrefs
import com.maxility.cards.util.Exporters
import com.maxility.cards.util.Importer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.maxility.cards.ai.AiSignInDialog
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.maxility.cards.billing.Monetization
import com.maxility.cards.billing.Plan
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Redeem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    myCard: MyCardStore,
    monetization: Monetization,
    onPlans: () -> Unit,
    onInfo: (InfoPage) -> Unit,
    onBack: () -> Unit,
    onPricing: () -> Unit = onPlans,
    ai: AiService? = null,
    onAiPack: () -> Unit = {},
    repo: CardRepository? = null,
    columns: ColumnPrefs? = null,
    cloudSync: CloudSync? = null,
    /** Opens one setting straight away (e.g. "scripts" for Card languages). */
    openDialog: String? = null,
) {
    var dialog by remember { mutableStateOf(openDialog) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importUri by remember { mutableStateOf<Uri?>(null) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val activity = context.findActivity() ?: return@rememberLauncherForActivityResult
        if (CloudSync.handleConsent(activity, result.data)?.accessToken != null) cloudSync?.enableAfterConsent()
    }
    val pickImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importUri = uri }
    if (dialog == "ownai") com.maxility.cards.ownkey.OwnAiKeyDialog(onDismiss = { dialog = null })
    if (dialog == "promo") PromoCodeDialog(monetization) { dialog = null }
    if (dialog == "feedback") FeedbackDialog { dialog = null }
    if (dialog == "labels_tags") LabelsEditorDialog(stages = false) { dialog = null }
    if (dialog == "labels_stages") LabelsEditorDialog(stages = true) { dialog = null }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            // General
            SettingsSectionTitle(stringResource(R.string.settings_section_display), stringResource(R.string.help_general))
            SectionBox {
                SettingsRow(Icons.Filled.Palette, stringResource(R.string.settings_theme), stringResource(themeLabel(settings.themeMode)), onClick = { dialog = "theme" })
                SettingsRow(Icons.Filled.ColorLens, stringResource(R.string.app_colour), appColourLabel(settings.appColor),
                    divider = true, onClick = { dialog = "appcolour" })
                SettingsRow(Icons.Filled.Translate, stringResource(R.string.settings_app_language),
                    currentAppLanguage()?.let { "${languageFlag(it)}  ${nativeLanguageName(it)}" } ?: stringResource(R.string.lang_phone_default),
                    divider = true, onClick = { dialog = "language" })
            }

            // Card list
            SettingsSectionTitle(stringResource(R.string.settings_section_list), stringResource(R.string.help_list)) { ListPictureAnimation() }
            SectionBox {
                SettingsRow(Icons.Filled.Image, stringResource(R.string.settings_list_picture),
                    stringResource(if (settings.listCardPhoto) R.string.list_picture_card else R.string.list_picture_contact),
                    onClick = { dialog = "picture" })
            }

            // Tags: the user's stages and tags (cold / warm / hot to start), each with its own colour
            SettingsSectionTitle(stringResource(R.string.settings_section_tags), stringResource(R.string.help_tags))
            SectionBox {
                SettingsRow(Icons.Filled.Layers, stringResource(R.string.settings_tags_stages), onClick = { dialog = "labels_stages" },
                    trailing = { CountBadge(MaxilityApp.instance.labels.stages.size) })
                SettingsRow(Icons.Filled.LocalOffer, stringResource(R.string.settings_tags_tags), divider = true, onClick = { dialog = "labels_tags" },
                    trailing = { CountBadge(MaxilityApp.instance.labels.tags.size) })
            }

            // Scanning
            SettingsSectionTitle(stringResource(R.string.settings_section_scanning), stringResource(R.string.help_scanning) + "\n\n" + stringResource(R.string.help_country)) { ScanAnimation() }
            SectionBox {
                SettingsRow(Icons.Filled.PhotoCamera, stringResource(R.string.settings_start_title),
                    stringResource(if (settings.startOnCamera) R.string.start_camera else R.string.start_home), onClick = { dialog = "start" })
                SettingsRow(Icons.Filled.PanTool, stringResource(R.string.settings_skip_title),
                    stringResource(if (settings.skipSide == SkipSide.Right) R.string.side_right else R.string.side_left),
                    divider = true, onClick = { dialog = "skip" })
                SettingsRow(Icons.Filled.Call, stringResource(R.string.settings_country_title),
                    countryLabel(settings.phoneRegion) + "\n" + stringResource(R.string.settings_country_hint),
                    divider = true, onClick = { dialog = "country" })
                SettingsRow(Icons.Filled.PhotoLibrary, stringResource(R.string.settings_save_gallery), stringResource(R.string.settings_save_gallery_help),
                    divider = true, onClick = { settings.updateSaveToGallery(!settings.saveToGallery) },
                    trailing = { Switch(checked = settings.saveToGallery, onCheckedChange = { settings.updateSaveToGallery(it) }) })
                if (com.maxility.cards.ownkey.OwnAi.available) {
                    val ownKey = remember(dialog) { com.maxility.cards.ownkey.OwnAi.load(context) }
                    SettingsRow(Icons.Filled.AutoAwesome, stringResource(R.string.own_ai_title),
                        ownKey?.let { if (com.maxility.cards.ownkey.OwnAi.claudeOnly) it.provider.label else "${it.provider.label} · ${it.model}" } ?: stringResource(R.string.own_ai_not_set),
                        divider = true, onClick = { dialog = "ownai" })
                    // Personal edition: read every scan with the AI (hides "Read with AI" in the scan window).
                    val cfg = remember(dialog) { com.maxility.cards.ownkey.OwnAi.load(context) }
                    if (cfg != null && !com.maxility.cards.ownkey.OwnAi.claudeOnly) {
                        var always by remember(dialog) { mutableStateOf(cfg.always) }
                        SettingsRow(Icons.Filled.AutoAwesome, stringResource(R.string.own_ai_always),
                            stringResource(R.string.own_ai_always_help), divider = true,
                            onClick = { always = !always; com.maxility.cards.ownkey.OwnAi.setAlways(context, always) },
                            trailing = { Switch(checked = always, onCheckedChange = { always = it; com.maxility.cards.ownkey.OwnAi.setAlways(context, it) }) })
                    }
                }
            }

            // Notifications
            SettingsSectionTitle(stringResource(R.string.notif_section), stringResource(R.string.help_notifications))
            SectionBox {
                SettingsRow(Icons.Filled.Alarm, stringResource(R.string.notif_reminders), stringResource(R.string.notif_reminders_help),
                    onClick = { settings.updateRemindersOn(!settings.remindersOn) },
                    trailing = { Switch(checked = settings.remindersOn, onCheckedChange = { settings.updateRemindersOn(it) }) })
                if (com.maxility.cards.notify.Notifications.pushAvailable) SettingsRow(Icons.Filled.Campaign, stringResource(R.string.notif_news), stringResource(R.string.notif_news_help),
                    divider = true, onClick = { settings.updateNewsOn(!settings.newsOn); com.maxility.cards.notify.Notifications.setNews(settings.newsOn) },
                    trailing = { Switch(checked = settings.newsOn, onCheckedChange = { settings.updateNewsOn(it); com.maxility.cards.notify.Notifications.setNews(it) }) })
            }

            // Plan
            SettingsSectionTitle(stringResource(R.string.settings_section_plan), stringResource(R.string.help_plan))
            SectionBox {
                SettingsRow(Icons.Filled.WorkspacePremium, stringResource(R.string.settings_current_plan),
                    when {
                        monetization.admin -> stringResource(R.string.plan_admin)
                        monetization.onPromo -> stringResource(planLabel(monetization.plan)) + " · " + stringResource(R.string.promo_until, promoDate(monetization.promo.until))
                        else -> stringResource(planLabel(monetization.plan))
                    },
                    onClick = onPlans, trailing = { TextButton(onClick = onPlans) { Text(stringResource(R.string.see_plans)) } })
                if (monetization.storeEdition && !monetization.admin && com.maxility.cards.MaxilityApp.instance.remote.promoCodesEnabled) SettingsRow(Icons.Filled.Redeem, stringResource(R.string.promo_enter), stringResource(R.string.promo_row_help),
                    divider = true, onClick = { dialog = "promo" })
                if (ai != null && ai.available) {
                    LaunchedEffect(ai.signedIn) { ai.refreshBalance() }
                    val b = ai.balance
                    SettingsRow(
                        Icons.Filled.AutoAwesome, stringResource(R.string.ai_balance_title),
                        when {
                            b?.admin == true -> stringResource(R.string.ai_balance_admin)
                            b != null -> stringResource(R.string.ai_balance, b.researches, b.voiceNotes)
                            else -> null
                        },
                        divider = true, onClick = onAiPack,
                        trailing = { TextButton(onClick = onAiPack) { Text(stringResource(R.string.ai_buy)) } },
                    )
                }
            }

            if (ai != null && ai.available) {
                SectionTitle(stringResource(R.string.ai_account))
                SectionBox {
                    val signedIn = ai.signedIn
                    SettingsRow(
                        Icons.Filled.AccountCircle, stringResource(R.string.ai_account),
                        if (signedIn) stringResource(R.string.ai_signed_in_as, ai.email.orEmpty()) else stringResource(R.string.ai_not_signed_in),
                        onClick = { if (!signedIn) dialog = "signin" },
                        trailing = if (signedIn) ({ TextButton(onClick = { ai.signOut() }) { Text(stringResource(R.string.ai_sign_out)) } }) else null,
                    )
                    SettingsRow(
                        Icons.Filled.Storefront, stringResource(R.string.ai_your_business),
                        settings.userBusiness.ifBlank { stringResource(R.string.ai_your_business_hint) },
                        divider = true, onClick = { dialog = "business" },
                    )
                    if (signedIn) SettingsRow(
                        Icons.Filled.DeleteForever, stringResource(R.string.ai_delete_account), null,
                        divider = true, onClick = { dialog = "deleteai" },
                    )
                }
            }

            // Cloud sync (Google Drive): one-way live backup, marked "Recommended".
            if (cloudSync != null && repo != null) {
                LaunchedEffect(cloudSync.enabled) { cloudSync.refreshWaiting(repo.getAll()) }
                SettingsSectionTitle(stringResource(R.string.sync_section), stringResource(R.string.help_sync))
                SectionBox {
                    fun turnOn() {
                        scope.launch {
                            runCatching { cloudSync.authorize() }
                                .onSuccess { pending -> pending?.let { consent.launch(IntentSenderRequest.Builder(it.intentSender).build()) } }
                                .onFailure { Toast.makeText(context, it.message ?: "Google Drive", Toast.LENGTH_LONG).show() }
                        }
                    }
                    DetailRow(
                        Icons.Filled.CloudUpload, stringResource(R.string.sync_title), stringResource(R.string.sync_help),
                        onClick = { if (cloudSync.enabled) cloudSync.disable() else turnOn() }, maxLines = 3, labelOnTop = false,
                        trailing = {
                            Column(horizontalAlignment = Alignment.End) {
                                if (!cloudSync.enabled) SmallChip(stringResource(R.string.sync_recommended), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                Switch(checked = cloudSync.enabled, onCheckedChange = { if (it) turnOn() else cloudSync.disable() })
                            }
                        },
                    )
                    if (cloudSync.enabled) {
                        SettingsRow(Icons.Filled.Wifi, stringResource(R.string.sync_network),
                            stringResource(if (cloudSync.wifiOnly) R.string.sync_network_wifi else R.string.sync_network_any),
                            divider = true, onClick = { dialog = "network" })
                        val status = if (cloudSync.lastSync > 0) stringResource(
                            R.string.sync_status,
                            DateUtils.getRelativeTimeSpanString(cloudSync.lastSync, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                            cloudSync.waiting,
                        ) else stringResource(R.string.sync_never, cloudSync.waiting)
                        SettingsRow(Icons.Filled.Sync, status, cloudSync.lastError?.let { stringResource(R.string.sync_error, it) },
                            divider = true, onClick = { cloudSync.syncNow() },
                            trailing = { TextButton(onClick = { cloudSync.syncNow() }) { Text(stringResource(R.string.sync_now)) } })
                    }
                }
            }

            // Backup: export everything as a ZIP (paid, like all exports) and import it back (free).
            if (repo != null && columns != null) {
                SettingsSectionTitle(stringResource(R.string.backup_section), stringResource(R.string.help_backup))
                SectionBox {
                    SettingsRow(Icons.Filled.Backup, stringResource(R.string.backup_export), stringResource(R.string.backup_export_help), onClick = {
                        if (!monetization.unlimited) { onPlans(); return@SettingsRow }
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                val cards = repo.getAll()
                                val fields = repo.allCustomFields()
                                val projects = repo.allProjects().associate { it.id to it.name }
                                Exporters.share(context, cards, columns.ordered(fields), true, projects, null, fields.associate { it.id to it.name })
                                settings.markBackedUp()
                            }
                        }
                    })
                    SettingsRow(Icons.Filled.Restore, stringResource(R.string.backup_import), stringResource(R.string.backup_import_help),
                        divider = true, onClick = { pickImport.launch(arrayOf("application/zip", "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")) })
                }
            }

            // Information
            SettingsSectionTitle(stringResource(R.string.settings_section_info), stringResource(R.string.help_info))
            SectionBox {
                SettingsRow(Icons.Filled.Sell, stringResource(R.string.pricing_title), onClick = onPricing,
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
                InfoPage.entries.forEachIndexed { _, page ->
                    SettingsRow(page.icon, stringResource(page.title), divider = true, onClick = { onInfo(page) },
                        trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
                }
                SettingsRow(Icons.Filled.Feedback, stringResource(R.string.feedback_title), stringResource(R.string.feedback_row_help),
                    divider = true, onClick = {
                        val u = com.maxility.cards.MaxilityApp.instance.remote.feedbackUrl
                        if (u.startsWith("https://")) runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))) } else dialog = "feedback"
                    })
            }
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp),
            )
        }
    }

    importUri?.let { uri ->
        ChoiceDialog(
            stringResource(R.string.import_duplicates_title), null,
            listOf(
                Importer.DupMode.Skip to stringResource(R.string.import_skip),
                Importer.DupMode.Merge to stringResource(R.string.import_merge),
                Importer.DupMode.KeepBoth to stringResource(R.string.import_keep),
            ),
            Importer.DupMode.Skip,
            onDismiss = { importUri = null },
        ) { mode ->
            val r = repo ?: return@ChoiceDialog
            scope.launch {
                val msg = runCatching { Importer.run(context, uri, r, mode) }
                    .map { context.getString(R.string.import_result, it.added, it.merged, it.skipped) }
                    .getOrElse { context.getString(R.string.import_failed) }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }
    when (dialog) {
        "signin" -> if (ai != null) AiSignInDialog(ai) { dialog = null }
        "business" -> {
            var text by remember { mutableStateOf(settings.userBusiness) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.ai_your_business)) },
                text = {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it.take(200) },
                        placeholder = { Text(stringResource(R.string.ai_your_business_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = { TextButton(onClick = { settings.updateUserBusiness(text.trim()); dialog = null }) { Text(stringResource(R.string.ok)) } },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        "deleteai" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.ai_delete_account)) },
            text = { Text(stringResource(R.string.ai_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    scope.launch {
                        runCatching { ai?.deleteAccount() }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                    }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
        "network" -> if (cloudSync != null) ChoiceDialog(
            stringResource(R.string.sync_network), null,
            listOf(false to stringResource(R.string.sync_network_any), true to stringResource(R.string.sync_network_wifi)),
            cloudSync.wifiOnly, onDismiss = { dialog = null },
        ) { cloudSync.updateWifiOnly(it) }
        "language" -> AppLanguageDialog(onDismiss = { dialog = null })
        "country" -> CountryPicker(current = settings.phoneRegion, onDismiss = { dialog = null },
            onPick = { settings.updatePhoneRegion(it); dialog = null })
        "appcolour" -> AppColourDialog(settings) { dialog = null }
        "theme" -> ChoiceDialog(
            stringResource(R.string.settings_theme), null,
            listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark).map { it to stringResource(themeLabel(it)) },
            settings.themeMode, onDismiss = { dialog = null }) { settings.updateThemeMode(it) }
        "picture" -> {
            // Choices with a live preview of a list row, switching as the user picks.
            var preview by remember { mutableStateOf(settings.listCardPhoto) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.settings_list_picture)) },
                text = {
                    Column {
                        ListRowPreview(cardPhoto = preview)
                        Spacer(Modifier.height(12.dp))
                        listOf(true to R.string.list_picture_card, false to R.string.list_picture_contact).forEach { (v, label) ->
                            Row(
                                Modifier.fillMaxWidth().clickable { preview = v }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = preview == v, onClick = { preview = v })
                                Text(stringResource(label))
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { settings.updateListCardPhoto(preview); dialog = null }) { Text(stringResource(R.string.ok)) } },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        "start" -> ChoiceDialog(
            stringResource(R.string.settings_start_title), null,
            listOf(true to stringResource(R.string.start_camera), false to stringResource(R.string.start_home)),
            settings.startOnCamera, onDismiss = { dialog = null }) { settings.updateStartOnCamera(it) }
        "skip" -> ChoiceDialog(
            stringResource(R.string.settings_skip_title), stringResource(R.string.settings_skip_help),
            SkipSide.entries.map { it to stringResource(if (it == SkipSide.Right) R.string.side_right else R.string.side_left) },
            settings.skipSide, onDismiss = { dialog = null }) { settings.updateSkipSide(it) }
    }
}

/** A list of choices with radio buttons; picking one saves it and closes the dialog. */
@Composable
fun <T> ChoiceDialog(title: String, help: String?, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (help != null) {
                    Text(help, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                }
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(value == selected, onClick = { onPick(value); onDismiss() }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.System -> R.string.theme_system
    ThemeMode.Light -> R.string.theme_light
    ThemeMode.Dark -> R.string.theme_dark
}

fun planLabel(plan: Plan) = when (plan) {
    Plan.Free -> R.string.plan_free
    Plan.EventPass -> R.string.plan_event_pass
    Plan.Yearly -> R.string.plan_yearly
    Plan.Lifetime -> R.string.plan_lifetime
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

/** The number of items in a settings row, shown on the right of the row. */
@Composable
private fun CountBadge(count: Int) {
    Text("$count", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
