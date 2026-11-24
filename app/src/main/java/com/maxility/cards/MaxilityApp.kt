package com.maxility.cards

import android.app.Application
import com.maxility.cards.data.AppDatabase
import com.maxility.cards.data.CardRepository

class MaxilityApp : Application() {
    val repository: CardRepository by lazy {
        CardRepository(AppDatabase.get(this).cardDao())
    }
}
