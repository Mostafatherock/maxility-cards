package com.maxility.cards.ui

import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.BuildConfig
import com.maxility.cards.R

/**
 * Information pages in Settings. They work offline. The texts are in English (legal texts are reviewed in
 * one language); the company details come from build settings the owner fills in (app/build.gradle.kts).
 */
enum class InfoPage(val title: Int, val icon: ImageVector) {
    About(R.string.info_about, Icons.Filled.Info),
    Legal(R.string.info_legal, Icons.Filled.Business),
    Terms(R.string.info_terms, Icons.Filled.Gavel),
    Privacy(R.string.info_privacy, Icons.Filled.PrivacyTip),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(page: InfoPage, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(page.title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            for (block in infoText(page)) {
                when {
                    block.startsWith("## ") -> {
                        Spacer(Modifier.height(16.dp))
                        Text(block.removePrefix("## "), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                    }
                    // Tapping the version 5 times copies this phone's notification ID (for test messages from Firebase).
                    block.startsWith("Version ") -> {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        var taps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
                        Text(block, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.clickable {
                            if (++taps >= 5) {
                                taps = 0
                                com.maxility.cards.notify.Notifications.pushToken { token ->
                                    val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                                    if (token != null) cm?.setPrimaryClip(android.content.ClipData.newPlainText("FCM token", token))
                                    android.widget.Toast.makeText(context, if (token != null) "Notification ID copied" else "Push isn't set up in this build", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        })
                        Spacer(Modifier.height(8.dp))
                    }
                    else -> {
                        Text(block, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private val company get() = BuildConfig.COMPANY_NAME
private val address get() = BuildConfig.COMPANY_ADDRESS
private val email get() = BuildConfig.SUPPORT_EMAIL

private val ai get() = BuildConfig.AI_ENABLED
private val payments get() = BuildConfig.PAYMENTS_ENABLED

/** Paragraphs; a paragraph starting with "## " is a heading. Launch texts (no AI, promo codes) unless AI is built in. */
fun infoText(page: InfoPage): List<String> = when (page) {
    InfoPage.About -> listOf(
        "Maxility Cards is the fast, private way to capture and follow up on contacts at events: photograph a business card, " +
            "and the app reads it on your phone, saves it to a project and lets you add a voice note or typed note.",
        if (ai) "Your cards stay on your phone. Optional AI features (voice-note transcription and lead research) only run when you tap them."
        else "Your cards stay on your phone. AI features (voice-note transcription and lead research) are coming in a later update.",
        "## Made by",
        company,
        address,
        "## Contact",
        email,
        "Version ${BuildConfig.VERSION_NAME}",
        "## Credits",
        "Icon recognition trained with Font Awesome Free icons by Fonticons, Inc. (CC BY 4.0, fontawesome.com). " +
            "Brand logos are trademarks of their owners. Card reading by Google ML Kit (text, Chinese, document scanner). Font: IBM Plex Sans (SIL Open Font License).",
    )
    InfoPage.Legal -> listOf(
        "## Provider",
        company,
        address,
        "## Contact",
        "Email: $email",
        "## Responsible for content",
        company,
    )
    InfoPage.Terms -> if (!ai) launchTerms() else listOf(
        "Last updated: 7 December 2026",
        "These terms apply to the Maxility Cards app, provided by $company (\"we\"). By using the app you agree to them.",
        "## The app",
        "The app reads business cards on your phone and stores them there. Free use is limited to a number of new cards per month; " +
            "paid plans (Event Pass, Pro Yearly, Lifetime) remove the limit and unlock export and full sharing.",
        "## Purchases",
        "Purchases are made through Google Play and follow Google Play's terms, including its refund rules. " +
            "Event Pass lasts 30 days and does not renew. Pro Yearly renews every year until you cancel it in Google Play. " +
            "Lifetime is a one-time purchase covering all offline features.",
        "## AI Pack",
        "AI features (voice-note transcription and lead research) use an online service and need a free account (sign-in by email). " +
            "They are paid with AI Packs: each pack gives a number of researches and voice notes, valid for 12 months from purchase. " +
            "Unused researches and voice notes expire after that. A voice note is up to 1 minute; a longer one counts as one voice note per started minute. " +
            "Premium plans include a small starter allowance valid for 30 days. AI results can be wrong; check them before relying on them.",
        "## Your responsibilities",
        "Business cards contain other people's contact details. Use them in line with the laws that apply to you, " +
            "including data-protection rules. Only research people you have a business reason to contact.",
        "## Availability",
        "We work to keep the app and the AI service available but cannot guarantee it at all times. " +
            "We may change or discontinue features; paid AI Packs remain usable until they expire or the service ends, in which case " +
            "unused packs are refunded where the law requires it.",
        "## Liability",
        "The app is provided as is. To the extent the law allows, we are not liable for indirect damages or lost data; " +
            "keep backups of cards that matter to you. Nothing in these terms limits rights you have under consumer law.",
        "## Contact",
        email,
    )
    InfoPage.Privacy -> if (!ai) launchPrivacy() else listOf(
        "Last updated: 27 November 2026",
        "This policy explains how the Maxility Cards app, provided by $company, handles information. Contact: $email.",
        "## The short version",
        "Business cards you scan, their photos, your notes and voice notes are stored on your phone. " +
            "A card's photo is sent to be read by AI when you scan it; otherwise nothing leaves your phone unless you choose to export or share it, or you use an AI feature.",
        "## Information on your phone",
        "Card photos, contact details read from cards, fields, tags, notes and voice notes are stored in the app's private storage.",
        "## Reading cards",
        "When you scan a card and the phone is online, its photo is sent to our server (Google Firebase, EU, Belgium), which passes it to " +
        "Anthropic's Claude AI to read the name, title, company, numbers, emails, websites and address. We use Anthropic's paid service, " +
        "under which the photo is not used to train AI models. We don't keep the photo on our server; we only log that a scan was made " +
        "(time, anonymous ID, whether AI or the phone read it, and its cost). When you are offline, or AI isn't available, the card is read on the phone (Google ML Kit). " +
        "On phones that have it, Gemini Nano, the AI built into the phone, helps sort the text into fields; it runs on the phone and nothing is sent. " +
        "Google's document scanner also runs on the phone (in Google Play services). " +
        "If you add an AI key in Settings → Scanning, card photos are sent from your phone straight to that AI company " +
        "(for a Claude key: Anthropic) to be read, under that key's terms; not through our server.",
        "## Usage statistics and crash reports",
        "The app creates an anonymous ID with Google Firebase (not linked to your name or email) and uses Google Analytics for Firebase to count " +
        "which screens are opened, and Firebase Crashlytics to receive a technical report (app version, phone model, Android version, error) if the app crashes. " +
        "They contain no cards or contacts.",
        "## AI features (optional)",
        "If you use AI features you create an account with your email address (or Google sign-in). We store your email, your AI Pack " +
            "purchases and how many researches and voice notes you have left, on Google Firebase servers in the EU (Belgium).",
        "Transcribe sends that voice note and the card's name, company and services to our server, which passes them to Google's Gemini " +
            "AI to write the text and a summary. Research sends the contact's name, title, company and website to Gemini with Google Search. " +
            "We use Google's paid service, under which Google does not use this data to improve its products. " +
            "We do not keep the audio or the results on our server after returning them to you.",
        "Research looks up public information about a person only when you tap it. It does not read LinkedIn profiles.",
        "## Purchases",
        "Payments are handled by Google Play. We receive confirmation of what you bought, not your payment details.",
        "## Your rights",
        "You can delete your AI account at any time in the app (Settings), or by writing to $email. This deletes your email and balances " +
            "from our server. You can ask us what we store about you and have it corrected. Cards on your phone are deleted by deleting them " +
            "in the app or uninstalling it.",
        "## People on the cards",
        "Cards contain other people's contact details. Please use them in line with the data-protection rules that apply to you.",
        "## Children",
        "The app is intended for business use and is not directed at children under 16.",
        "## Contact",
        "$company, $address. $email",
    )
}

/** Terms for the launch without AI (payments may still be closed: plans are unlocked with promo codes). */
private fun launchTerms(): List<String> = listOf(
    "Last updated: 4 December 2026",
    "These terms apply to the Maxility Cards app, provided by $company (\"we\"). By using the app you agree to them.",
    "## The app",
    "The app reads business cards on your phone and stores them there. Free use is limited to a number of new cards per month; " +
        "paid plans (Event Pass, Pro Yearly, Lifetime) remove the limit and unlock export and full sharing.",
    "## Purchases",
    if (payments) "Purchases are made through Google Play and follow Google Play's terms, including its refund rules. " +
        "Event Pass lasts 30 days and does not renew. Pro Yearly renews every year until you cancel it in Google Play. " +
        "Lifetime is a one-time purchase covering all features."
    else "Paid plans can't be bought yet; they will be sold through Google Play. Until then, the paid features can be unlocked with a promo code.",
    "## Promo codes",
    "A promo code unlocks the Event Pass features for the number of days given with the code, without payment and without an account. " +
        "Each code works once per phone and may be limited in the number of uses and in time. Promo codes have no cash value and can't be exchanged or sold. " +
        "We may end a promo campaign at any time; periods already started continue until their end date.",
    "## Coming later",
    "AI features (voice-note transcription and lead research) are planned for a later update. Their terms will be added here before they start.",
    "## Your responsibilities",
    "Business cards contain other people's contact details. Use them in line with the laws that apply to you, including data-protection rules.",
    "## Availability",
    "We work to keep the app working well but cannot guarantee it at all times. We may change or discontinue features.",
    "## Liability",
    "The app is provided as is. To the extent the law allows, we are not liable for indirect damages or lost data; " +
        "keep backups of cards that matter to you. Nothing in these terms limits rights you have under consumer law.",
    "## Contact",
    email,
)

/** Privacy policy for the launch without AI: only promo codes and feedback go online. */
private fun launchPrivacy(): List<String> = listOf(
    "Last updated: 7 December 2026",
    "This policy explains how the Maxility Cards app, provided by $company, handles information. Contact: $email.",
    "## The short version",
    "Business cards you scan, their photos, your notes and voice notes are stored on your phone. " +
        "A card's photo is sent to be read by AI when you scan it (see \"Reading cards\"); otherwise nothing leaves your phone unless " +
        "you choose to export, share or back it up, enter a promo code or send feedback.",
    "## Information on your phone",
    "Card photos, contact details read from cards, fields, tags, notes and voice notes are stored in the app's private storage.",
    "## Reading cards",
    "When you scan a card and the phone is online, its photo is sent to our server (Google Firebase, EU, Belgium), which passes it to " +
        "Anthropic's Claude AI to read the name, title, company, numbers, emails, websites and address. We use Anthropic's paid service, " +
        "under which the photo is not used to train AI models. We don't keep the photo on our server; we only log that a scan was made " +
        "(time, anonymous ID, whether AI or the phone read it, and its cost). When you are offline, or AI isn't available, the card is read on the phone (Google ML Kit). " +
        "On phones that have it, Gemini Nano, the AI built into the phone, helps sort the text into fields; it runs on the phone and nothing is sent. " +
        "Google's document scanner also runs on the phone (in Google Play services). " +
        "If you add an AI key in Settings → Scanning, card photos are sent from your phone straight to that AI company " +
        "(for a Claude key: Anthropic) to be read, under that key's terms; not through our server.",
    "## Usage statistics and crash reports",
    "The app creates an anonymous ID with Google Firebase (not linked to your name or email) and uses Google Analytics for Firebase to count " +
        "which screens are opened, and Firebase Crashlytics to receive a technical report (app version, phone model, Android version, error) if the app crashes. " +
        "They contain no cards or contacts.",
    "## Promo codes and feedback",
    "No sign-in is needed. When you enter a promo code or send feedback, the app creates an anonymous ID with Google Firebase " +
        "(servers in the EU, Belgium). It is not linked to your name or email.",
    "For a promo code we store the code, the anonymous ID, an ID that Android gives this app on your phone (so each code works once per phone), " +
        "the app version, the phone model and the time.",
    "For feedback we store your message, your email address if you give one, the anonymous ID, the app version, Android version, phone model, " +
        "language and the time. We use it only to answer you and to improve the app, and delete it when it is no longer needed.",
    "## Backups and sharing",
    "If you turn on cloud backup, your cards are saved to your own Google Drive; the app can only see the files it created there. " +
        "Exporting or sharing sends data only where you choose.",
    "## Purchases",
    "When paid plans open, payments are handled by Google Play. We receive confirmation of what you bought, not your payment details.",
    "## AI features",
    "AI features are planned for a later update. This policy will be updated before they start.",
    "## Your rights",
    "You can ask us what we store about you, have it corrected or deleted, by writing to $email. " +
        "Cards on your phone are deleted by deleting them in the app or uninstalling it.",
    "## People on the cards",
    "Cards contain other people's contact details. Please use them in line with the data-protection rules that apply to you.",
    "## Children",
    "The app is intended for business use and is not directed at children under 16.",
    "## Contact",
    "$company, $address. $email",
)
