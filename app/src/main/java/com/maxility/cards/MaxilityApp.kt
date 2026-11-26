package com.maxility.cards

import android.app.Application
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
        CrashReporter.install(this)
    }

    val repository: CardRepository by lazy {
        AppDatabase.get(this).let { CardRepository(it.cardDao(), it.projectDao(), it.customFieldDao()) }
    }
    val columns: ColumnPrefs by lazy { ColumnPrefs(this) }
    val settings: AppSettings by lazy { AppSettings(this) }
    val monetization: Monetization by lazy { Monetization(this) }
    val myCard: MyCardStore by lazy { MyCardStore(this) }
}
