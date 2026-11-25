package com.maxility.cards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DuplicatesTest {
    private val jordan = CardEntity(
        id = 1, name = "Jordan Rivers", company = "Northwind Logistics",
        phones = listOf(Phone("Mobile", "+971 50 123 4567")), emails = listOf("jordan@northwind.com"),
        imagePath = "old.jpg", memoText = "Met at Gitex",
    )

    @Test
    fun matchesBySamePhoneInLocalFormat() {
        val new = CardEntity(id = 2, name = "J. Rivers", phones = listOf(Phone("Phone", "050 123 4567")))
        assertEquals(jordan, Duplicates.findMatch(new, listOf(jordan)))
    }

    @Test
    fun matchesByEmailIgnoringCase() {
        val new = CardEntity(id = 2, emails = listOf("Jordan@Northwind.com"))
        assertEquals(jordan, Duplicates.findMatch(new, listOf(jordan)))
    }

    @Test
    fun matchesByNameAndCompany() {
        val new = CardEntity(id = 2, name = "JORDAN RIVERS", company = "Northwind Logistics")
        assertEquals(jordan, Duplicates.findMatch(new, listOf(jordan)))
    }

    @Test
    fun sameNameDifferentCompanyIsNotADuplicate() {
        val new = CardEntity(id = 2, name = "Jordan Rivers", company = "Acme Corp")
        assertNull(Duplicates.findMatch(new, listOf(jordan)))
    }

    @Test
    fun mergeAddsWithoutOverwriting() {
        val new = CardEntity(
            id = 2, name = "Jordan R.", title = "Sales Manager",
            phones = listOf(Phone("Mobile", "050 123 4567"), Phone("Office", "+971 4 555 0100")),
            emails = listOf("jordan@northwind.com", "jr@northwind.com"), imagePath = "new.jpg",
        )
        val merged = Duplicates.merge(jordan, new)
        assertEquals("Jordan Rivers", merged.name)          // kept
        assertEquals("Sales Manager", merged.title)          // filled
        assertEquals(2, merged.phones.size)                  // same mobile not added twice
        assertEquals(listOf("jordan@northwind.com", "jr@northwind.com"), merged.emails)
        assertEquals("old.jpg", merged.imagePath)
        assertEquals("new.jpg", merged.backImagePath)        // new photo kept as second photo
        assertEquals("Met at Gitex", merged.memoText)
    }
}
