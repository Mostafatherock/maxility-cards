package com.maxility.cards.data

import android.content.Context
import android.telephony.TelephonyManager
import com.maxility.cards.scan.CardScript
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** App colours: follow the phone, or always light / dark. */
enum class ThemeMode { System, Light, Dark }

enum class SkipSide(val label: String) { Left("Left"), Right("Right") }

/** Small app-wide settings, remembered across launches. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Which side of the screen the big "No back" button appears on (for one-handed use). */
    var skipSide by mutableStateOf(
        SkipSide.entries.firstOrNull { it.name == prefs.getString("skipSide", null) } ?: SkipSide.Right
    )
        private set

    /** Project that new scans go into; null = no project. */
    var activeProjectId by mutableStateOf(prefs.getLong("activeProject", 0L).takeIf { it > 0 })
        private set

    /** Last project filter on the dashboard (see [ProjectFilter.code]). */
    var dashboardFilter by mutableStateOf(ProjectFilter.from(prefs.getLong("dashboardFilter", -1L)))
        private set

    /** Country (ISO code, e.g. "AE") used for local phone numbers without a + code. */
    var phoneRegion by mutableStateOf(prefs.getString("phoneRegion", null) ?: detectRegion(context))
        private set

    fun updatePhoneRegion(region: String) {
        phoneRegion = region; prefs.edit().putString("phoneRegion", region).apply()
    }

    /** Also save a copy of each card photo to the phone's Gallery ("Business Cards" album). */
    /** Follow-up and backup reminders (local notifications). */
    var remindersOn by mutableStateOf(prefs.getBoolean("remindersOn", true))
        private set
    fun updateRemindersOn(on: Boolean) { remindersOn = on; prefs.edit().putBoolean("remindersOn", on).apply() }

    /** News and offers sent by the owner (push). */
    var newsOn by mutableStateOf(prefs.getBoolean("newsOn", true))
        private set
    fun updateNewsOn(on: Boolean) { newsOn = on; prefs.edit().putBoolean("newsOn", on).apply() }

    /** When the last full backup was exported (for the backup reminder). */
    val lastBackupAt: Long get() = prefs.getLong("lastBackupAt", 0L)
    fun markBackedUp() { prefs.edit().putLong("lastBackupAt", System.currentTimeMillis()).apply() }

    var saveToGallery by mutableStateOf(prefs.getBoolean("saveToGallery", false))
        private set

    fun updateSaveToGallery(on: Boolean) {
        saveToGallery = on; prefs.edit().putBoolean("saveToGallery", on).apply()
    }

    /** What the user sells, so lead research can explain why a contact matters ("Packaging machines…"). */
    var userBusiness by mutableStateOf(prefs.getString("userBusiness", "") ?: "")
        private set

    fun updateUserBusiness(text: String) {
        userBusiness = text; prefs.edit().putString("userBusiness", text).apply()
    }

    private fun detectRegion(context: Context): String {
        val tm = context.getSystemService(TelephonyManager::class.java)
        return listOf(tm?.simCountryIso, tm?.networkCountryIso, Locale.getDefault().country)
            .firstOrNull { !it.isNullOrBlank() }?.uppercase() ?: "US"
    }

    /** Extra card languages (writing systems) to read. */
    var cardScripts by mutableStateOf(
        prefs.getStringSet("cardScripts", emptySet())!!.mapNotNull { n -> CardScript.entries.firstOrNull { it.name == n } }.toSet()
    )
        private set

    fun setCardScript(script: CardScript, on: Boolean) {
        cardScripts = if (on) cardScripts + script else cardScripts - script
        prefs.edit().putStringSet("cardScripts", cardScripts.map { it.name }.toSet()).apply()
    }

    /** Which screen the app opens on: the camera (fastest at events) or Home. */
    var startOnCamera by mutableStateOf(prefs.getBoolean("startOnCamera", true))
        private set

    fun updateStartOnCamera(on: Boolean) {
        startOnCamera = on; prefs.edit().putBoolean("startOnCamera", on).apply()
    }

    /** Filter & sort for the card list (sort is remembered; filters last for this session). */
    var listFilter by mutableStateOf(
        ListFilter(
            sort = ListSort.entries.firstOrNull { it.name == prefs.getString("sort", null) } ?: ListSort.Newest,
        )
    )
        private set

    fun updateListFilter(f: ListFilter) {
        listFilter = f; prefs.edit().putString("sort", f.sort.name).apply()
    }

    /** First-run guide already seen. */
    var onboarded by mutableStateOf(prefs.getBoolean("onboarded", false))
        private set

    /** Lists show the card photo (default) or the contact photo / initials. */
    var listCardPhoto by mutableStateOf(prefs.getBoolean("listCardPhoto", true))
        private set

    fun updateListCardPhoto(on: Boolean) {
        listCardPhoto = on; prefs.edit().putBoolean("listCardPhoto", on).apply()
    }

    /** Light / dark theme choice (Settings). */
    /**
     * The app's main colour (ARGB). [AppColors.DEFAULT] = Blue (the default since 4 Dec);
     * [AppColors.WALLPAPER] = the phone's wallpaper colours (Android 12+).
     */
    var appColor by mutableStateOf(prefs.getLong("appColor", com.maxility.cards.ui.AppColors.DEFAULT))
        private set
    fun updateAppColor(argb: Long) { appColor = argb; prefs.edit().putLong("appColor", argb).apply() }

    var themeMode by mutableStateOf(ThemeMode.entries.firstOrNull { it.name == prefs.getString("themeMode", null) } ?: ThemeMode.System)
        private set

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode; prefs.edit().putString("themeMode", mode.name).apply()
    }

    fun finishOnboarding() {
        onboarded = true; prefs.edit().putBoolean("onboarded", true).apply()
    }

    fun updateSkipSide(side: SkipSide) {
        skipSide = side; prefs.edit().putString("skipSide", side.name).apply()
    }

    fun updateActiveProject(id: Long?) {
        activeProjectId = id; prefs.edit().putLong("activeProject", id ?: 0L).apply()
    }

    fun updateDashboardFilter(filter: ProjectFilter) {
        dashboardFilter = filter; prefs.edit().putLong("dashboardFilter", filter.code).apply()
    }
}

enum class ListSort { Newest, Oldest, NameAZ, NameZA, Company, Title }

/** Card-list filters: favourites only, lead stages, tags. Empty = no filter. */
data class ListFilter(
    val favoritesOnly: Boolean = false,
    val stages: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val sort: ListSort = ListSort.Newest,
    /** Custom-field filters: field id → chosen values (Dropdown / Multi-select: any of them; Yes / No: "Yes"). */
    val custom: Map<Long, Set<String>> = emptyMap(),
) {
    val active: Boolean get() = favoritesOnly || stages.isNotEmpty() || tags.isNotEmpty() || custom.any { it.value.isNotEmpty() }

    fun apply(cards: List<CardEntity>): List<CardEntity> {
        val filtered = cards.filter { c ->
            (!favoritesOnly || c.favorite) &&
                (stages.isEmpty() || c.stage in stages) &&
                (tags.isEmpty() || c.tags.any { it in tags }) &&
                custom.all { (id, wanted) -> wanted.isEmpty() || multiValues(c.customValues[id].orEmpty()).any { it in wanted } }
        }
        val byName = compareBy<CardEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.name.ifBlank { it.company }.ifBlank { "~" } }
        return when (sort) {
            ListSort.Newest -> filtered.sortedByDescending { it.createdAt }
            ListSort.Oldest -> filtered.sortedBy { it.createdAt }
            ListSort.NameAZ -> filtered.sortedWith(byName)
            ListSort.NameZA -> filtered.sortedWith(byName.reversed())
            ListSort.Company -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.company.ifBlank { "~" } })
            ListSort.Title -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.ifBlank { "~" } })
        }
    }
}
