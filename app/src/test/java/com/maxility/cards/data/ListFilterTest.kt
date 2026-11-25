package com.maxility.cards.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ListFilterTest {
    private val cards = listOf(
        CardEntity(id = 1, name = "Zoe Adams", company = "Beta", createdAt = 1, favorite = true, tags = listOf("VIP"), stage = "Customer"),
        CardEntity(id = 2, name = "adam Brown", company = "Acme", createdAt = 3, tags = listOf("Gitex")),
        CardEntity(id = 3, name = "", company = "Cobalt", createdAt = 2, stage = "Lead", tags = listOf("VIP", "Gitex")),
    )

    @Test
    fun sorts() {
        assertEquals(listOf(2L, 3L, 1L), ListFilter(sort = ListSort.Newest).apply(cards).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), ListFilter(sort = ListSort.NameAZ).apply(cards).map { it.id }) // "adam", "Cobalt" (company), "Zoe"
        assertEquals(listOf(2L, 1L, 3L), ListFilter(sort = ListSort.Company).apply(cards).map { it.id })
    }

    @Test
    fun filters() {
        assertEquals(listOf(1L), ListFilter(favoritesOnly = true).apply(cards).map { it.id })
        assertEquals(listOf(3L, 1L), ListFilter(tags = setOf("VIP")).apply(cards).map { it.id })
        assertEquals(listOf(3L), ListFilter(tags = setOf("VIP"), stages = setOf("Lead")).apply(cards).map { it.id })
    }
}
