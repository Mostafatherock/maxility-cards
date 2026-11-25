package com.maxility.cards.data

import android.content.Context
import android.telephony.TelephonyManager
import com.maxility.cards.scan.CardScript
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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
