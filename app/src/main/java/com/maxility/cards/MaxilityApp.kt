package com.maxility.cards

import android.app.Application
import com.maxility.cards.ai.AiService
import com.maxility.cards.sync.CloudSync
import com.maxility.cards.billing.Monetization
import com.maxility.cards.util.CrashReporter
import com.maxility.cards.data.AppDatabase
import com.maxility.cards.data.AppSettings
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.ColumnPrefs
import com.maxility.cards.data.MyCardStore

class MaxilityApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        CrashReporter.install(this)
        // Follow-up message templates were removed (2 Dec): drop the saved ones.
        deleteSharedPreferences("templates")
        com.maxility.cards.notify.Notifications.createChannels(this)
        com.maxility.cards.notify.Notifications.scheduleBackupCheck(this)
        com.maxility.cards.notify.Notifications.setNews(settings.newsOn)
        com.maxility.cards.util.Analytics.init(this)
        remote // fetch Remote Config early
        ai // set up early so Google Play purchases made before a restart are confirmed
        nano.start() // Gemini Nano on phones that have it (downloads it if needed, no question to the user)
    }

    /** Gemini Nano, the AI built into some newer phones; does nothing on phones without it. */
    val nano: com.maxility.cards.scan.NanoReader by lazy { com.maxility.cards.scan.NanoReader() }

    val repository: CardRepository by lazy {
        AppDatabase.get(this).let { CardRepository(it.cardDao(), it.projectDao(), it.customFieldDao()) }
    }
    val columns: ColumnPrefs by lazy { ColumnPrefs(this) }
    val settings: AppSettings by lazy { AppSettings(this) }
    /** The user's labels (tags) and stages, with colours. */
    val labels: com.maxility.cards.data.LabelStore by lazy { com.maxility.cards.data.LabelStore(this) }
    val monetization: Monetization by lazy { Monetization(this) }
    val myCard: MyCardStore by lazy { MyCardStore(this) }
    val ai: AiService by lazy { AiService(this, monetization.billing) { monetization.updateAdmin(it) } }
    val cloudSync: CloudSync by lazy { CloudSync(this) }
    /** Owner settings from Firebase Remote Config (kill switch, banner, new version, links). */
    val remote: com.maxility.cards.util.RemoteSettings by lazy { com.maxility.cards.util.RemoteSettings(this) }
    /** AI card reading through the server; falls back to the phone silently. */
    val cardAi: com.maxility.cards.ai.CardAi by lazy { com.maxility.cards.ai.CardAi(this, remote) }

    companion object {
        lateinit var instance: MaxilityApp
            private set
    }
}
