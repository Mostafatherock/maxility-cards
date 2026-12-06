package com.maxility.cards.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings

/**
 * Settings the owner changes in the Firebase console → Remote Config, without an app update
 * (roadmap remote-config-01). Fetched when the app starts, at most once an hour; until then, and in builds
 * without Firebase, the defaults below apply. The server reads the same values for the AI limits.
 */
class RemoteSettings(context: Context) {
    private val rc: FirebaseRemoteConfig? = runCatching {
        if (FirebaseApp.getApps(context).isEmpty() && FirebaseApp.initializeApp(context) == null) null
        else FirebaseRemoteConfig.getInstance()
    }.getOrNull()

    /** Bumped when new values arrive, so screens reading these recompose. */
    private var version by mutableStateOf(0)

    init {
        rc?.let { r ->
            runCatching {
                r.setConfigSettingsAsync(remoteConfigSettings { minimumFetchIntervalInSeconds = 3600 })
                r.setDefaultsAsync(DEFAULTS)
                r.fetchAndActivate().addOnCompleteListener { version++ }
            }
        }
    }

    private fun str(key: String): String { version; return rc?.getString(key) ?: (DEFAULTS[key] as? String ?: "") }
    private fun bool(key: String): Boolean { version; return rc?.getBoolean(key) ?: (DEFAULTS[key] as Boolean) }
    private fun long(key: String): Long { version; return rc?.getLong(key) ?: (DEFAULTS[key] as Number).toLong() }

    /** Kill switch for AI card reading: false = every scan is read on the phone. */
    val aiScanEnabled: Boolean get() = bool("ai_scan_enabled")
    val promoCodesEnabled: Boolean get() = bool("promo_codes_enabled")
    /** A message shown at the top of the home screen (empty = none). */
    val bannerMessage: String get() = str("banner_message").trim()
    /** When this is above the installed version, "New version available" is shown with [updateUrl]. */
    val latestVersionCode: Long get() = long("latest_version_code")
    val updateUrl: String get() = str("update_url").trim()
    val feedbackUrl: String get() = str("feedback_url").trim()

    companion object {
        val DEFAULTS: Map<String, Any> = mapOf(
            "ai_scan_enabled" to true,
            "free_ai_scans_first_30_days" to 60L,
            "free_ai_scans_per_month" to 10L,
            "event_pass_ai_fair_use" to 300L,
            "ai_budget_usd" to 7L,
            "ai_budget_start" to "2026-12-07",
            "ai_budget_end" to "2026-12-13",
            "promo_codes_enabled" to true,
            "banner_message" to "",
            "latest_version_code" to 0L,
            "update_url" to "",
            "feedback_url" to "",
        )
    }
}
