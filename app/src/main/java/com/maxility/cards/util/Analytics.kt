package com.maxility.cards.util

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.maxility.cards.billing.Cloud
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Usage analytics (roadmap usage-analytics-05): a screen_view for every screen, tied to the phone's anonymous
 * account (the same id as the server's scan log), and crash reports (Crashlytics). No card contents are sent.
 * Does nothing in builds without Firebase settings.
 */
object Analytics {
    private var fa: FirebaseAnalytics? = null

    fun init(context: Context) {
        val ok = runCatching { FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
        if (!ok) return
        fa = runCatching { FirebaseAnalytics.getInstance(context) }.getOrNull()
        // Anonymous sign-in on every start (keeps the same account), so scans and screens share one user id.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                val uid = Cloud.uid()
                fa?.setUserId(uid)
                FirebaseCrashlytics.getInstance().setUserId(uid)
            }
        }
    }

    /** [route] is the navigation route ("card/{id}" → "card"). */
    fun screen(route: String?) {
        val name = route?.substringBefore('/')?.substringBefore('?')?.takeIf { it.isNotBlank() } ?: return
        fa?.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, name)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
        })
    }

    fun event(name: String, params: Map<String, String> = emptyMap()) {
        fa?.logEvent(name, Bundle().apply { params.forEach { (k, v) -> putString(k, v) } })
    }
}
