package com.maxility.cards.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Sms
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.maxility.cards.R
import com.maxility.cards.data.Column
import com.maxility.cards.data.SheetField

/** One tap action for a detail on a card (call, WhatsApp, email, open website, …). */
data class ContactAction(@StringRes val label: Int, val icon: ImageVector, val run: (Context) -> Unit)

/** Opens each kind of detail in the right app. */
object ContactActions {
    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun forPhone(number: String, region: String): List<ContactAction> = listOf(
        ContactAction(R.string.action_call, Icons.Filled.Call) { call(it, number) },
        ContactAction(R.string.action_whatsapp, Icons.AutoMirrored.Filled.Chat) { whatsApp(it, number, region) },
        ContactAction(R.string.action_sms, Icons.Filled.Sms) { sms(it, number) },
    )

    fun forEmail(address: String) = listOf(ContactAction(R.string.action_email, Icons.Filled.Email) { email(it, address) })
    fun forWeb(url: String) = listOf(ContactAction(R.string.action_open, Icons.AutoMirrored.Filled.OpenInNew) { web(it, url) })
    fun forAddress(address: String) = listOf(ContactAction(R.string.action_map, Icons.Filled.Map) { map(it, address) })

    fun forSocial(value: String): List<ContactAction> =
        if (value.startsWith("@")) {
            // Platform unknown: let the user pick where to look the handle up.
            val h = value.removePrefix("@")
            listOf(
                ContactAction(R.string.platform_instagram, Icons.AutoMirrored.Filled.OpenInNew) { web(it, "https://instagram.com/$h") },
                ContactAction(R.string.platform_x, Icons.AutoMirrored.Filled.OpenInNew) { web(it, "https://x.com/$h") },
                ContactAction(R.string.platform_tiktok, Icons.AutoMirrored.Filled.OpenInNew) { web(it, "https://tiktok.com/@$h") },
            )
        } else listOf(ContactAction(R.string.action_open, Icons.AutoMirrored.Filled.OpenInNew) { web(it, value) })

    /** Actions for one cell of the sheet; empty when the column has none. */
    fun forField(field: SheetField, value: String, region: String): List<ContactAction> {
        if (value.isBlank() || field !is Column) return emptyList()
        val items = Column.split(value)
        return when {
            field.isPhone -> forPhone(value, region)
            field == Column.EMAIL1 || field == Column.EMAIL2 -> items.flatMap { forEmail(it) }
            field == Column.WEBSITES || field == Column.QR_LINK ->
                items.filter { it.contains('.') }.flatMap { forWeb(it) }
            field == Column.SOCIAL -> items.flatMap { forSocial(it) }
            field == Column.ADDRESS -> forAddress(value)
            else -> emptyList()
        }
    }

    /** "Instagram", "LinkedIn", … for a social link, for display. */
    @StringRes
    fun platformName(url: String): Int {
        val u = url.lowercase()
        return when {
            "instagram" in u -> R.string.platform_instagram
            "linkedin" in u || "lnkd.in" in u -> R.string.platform_linkedin
            "facebook" in u -> R.string.platform_facebook
            "x.com" in u || "twitter" in u -> R.string.platform_x
            "tiktok" in u -> R.string.platform_tiktok
            "youtu" in u -> R.string.platform_youtube
            "t.me" in u -> R.string.platform_telegram
            "snapchat" in u -> R.string.platform_snapchat
            "wa.me" in u -> R.string.action_whatsapp
            else -> R.string.platform_profile
        }
    }

    fun call(ctx: Context, number: String) =
        start(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + dialable(number))))

    fun sms(ctx: Context, number: String, text: String? = null) =
        start(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + dialable(number))).apply { if (text != null) putExtra("sms_body", text) })

    fun email(ctx: Context, address: String, subject: String? = null, body: String? = null) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + address.trim())).apply {
            if (subject != null) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body != null) putExtra(Intent.EXTRA_TEXT, body)
        }
        start(ctx, Intent.createChooser(intent, ctx.getString(R.string.action_email)))
    }

    fun web(ctx: Context, url: String) = start(ctx, Intent(Intent.ACTION_VIEW, webUri(url)))

    fun map(ctx: Context, address: String) =
        start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(address))))

    /**
     * Opens a WhatsApp chat. With both WhatsApp and WhatsApp Business installed, Android asks which one;
     * with a dual/cloned WhatsApp, the phone itself asks which copy to use.
     */
    fun whatsApp(ctx: Context, number: String, region: String, text: String? = null) {
        val uri = Uri.parse("https://wa.me/" + toInternational(number, region).removePrefix("+") + (if (text != null) "?text=" + Uri.encode(text) else ""))
        val installed = WHATSAPP_PACKAGES.filter { isInstalled(ctx, it) }
        when (installed.size) {
            0 -> start(ctx, Intent(Intent.ACTION_VIEW, uri)) // opens WhatsApp web / store page
            1 -> start(ctx, Intent(Intent.ACTION_VIEW, uri).setPackage(installed[0]))
            else -> {
                val intents = installed.map { Intent(Intent.ACTION_VIEW, uri).setPackage(it) }
                val chooser = Intent.createChooser(intents[0], ctx.getString(R.string.choose_whatsapp))
                    .putExtra(Intent.EXTRA_INITIAL_INTENTS, intents.drop(1).toTypedArray())
                start(ctx, chooser)
            }
        }
    }

    /** "+971501234567" — local numbers get the default country code from Settings. */
    fun toInternational(number: String, region: String): String {
        val util = PhoneNumberUtil.getInstance()
        return runCatching {
            util.format(util.parse(number, region.uppercase()), PhoneNumberUtil.PhoneNumberFormat.E164)
        }.getOrElse { dialable(number) }
    }

    fun webUri(s: String): Uri = Uri.parse(if (s.startsWith("http", true)) s.trim() else "https://" + s.trim())

    private fun dialable(n: String) = n.filter { it.isDigit() || it == '+' }

    private fun isInstalled(ctx: Context, pkg: String) =
        runCatching { ctx.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)); true }
            .recoverCatching { @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(pkg, 0); true }
            .getOrDefault(false)

    private fun start(ctx: Context, intent: Intent) {
        try {
            ctx.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, R.string.no_app_for_action, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens the phone's calendar app (Google Calendar, Outlook, Samsung…) with a follow-up already
     * filled in: "Follow up: Name – Company", tomorrow 10:00–10:30, details in the notes.
     * The user picks the account (Google / Microsoft) and saves it there; works offline.
     */
    fun addFollowUp(ctx: Context, card: com.maxility.cards.data.CardEntity, projectName: String?) {
        val begin = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 10); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val who = listOf(card.name, card.company).filter { it.isNotBlank() }.joinToString(" – ")
        val notes = buildString {
            if (card.title.isNotBlank()) appendLine(card.title)
            card.phones.filter { it.number.isNotBlank() }.forEach { appendLine("${it.label}: ${it.number}") }
            card.emails.forEach { appendLine(it) }
            card.websites.forEach { appendLine(it) }
            if (!projectName.isNullOrBlank()) appendLine(ctx.getString(com.maxility.cards.R.string.project_label, projectName))
            if (card.memoText.isNotBlank()) { appendLine(); appendLine(card.memoText) }
        }.trim()
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = android.provider.CalendarContract.Events.CONTENT_URI
            putExtra(android.provider.CalendarContract.Events.TITLE, ctx.getString(com.maxility.cards.R.string.follow_up_title, who))
            putExtra(android.provider.CalendarContract.Events.DESCRIPTION, notes)
            putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, begin + 30 * 60 * 1000)
            if (card.address.isNotBlank()) putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, card.address)
        }
        start(ctx, intent)
    }
}
