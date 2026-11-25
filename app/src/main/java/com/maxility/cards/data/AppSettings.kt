package com.maxility.cards.data

import android.content.Context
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
