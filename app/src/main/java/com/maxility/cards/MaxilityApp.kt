package com.maxility.cards

import android.app.Application
import com.maxility.cards.data.AppDatabase
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.ColumnPrefs

class MaxilityApp : Application() {
    val repository: CardRepository by lazy {
        CardRepository(AppDatabase.get(this).cardDao())
    }
    val columns: ColumnPrefs by lazy { ColumnPrefs(this) }
}
