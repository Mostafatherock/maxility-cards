package com.maxility.cards.ui

import com.maxility.cards.data.CardEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageTemplatesTest {
    @Test
    fun fillsPlaceholders() {
        val card = CardEntity(name = "Jordan Rivers", company = "Northwind")
        val text = "Hi {first name}, great meeting you at {event}. Thanks, {my name}, {my company}"
        assertEquals(
            "Hi Jordan, great meeting you at Gitex 2026. Thanks, Sam Lee, Maxility",
            MessageTemplates.fill(text, card, "Gitex 2026", "Sam Lee", "Maxility"),
        )
    }
}
