package com.maxility.cards.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardParserTest {

    @Test
    fun typicalCard() {
        val card = CardParser.parse(
            """
            ACME Technologies LLC
            John Smith
            Senior Sales Manager
            M: +971 50 123 4567
            T: +971 4 765 4321
            F: +971 4 765 4300
            john.smith@acme-tech.com
            www.acme-tech.com
            Office 1203, Bay Tower, Business Bay, Dubai, UAE
            """.trimIndent()
        )
        assertEquals("John Smith", card.name)
        assertEquals("Senior Sales Manager", card.title)
        assertEquals("ACME Technologies LLC", card.company)
        assertEquals(listOf("john.smith@acme-tech.com"), card.emails)
        assertEquals(listOf("www.acme-tech.com"), card.websites)
        assertEquals(3, card.phones.size)
        assertEquals("Mobile", card.phones[0].label)
        assertEquals("+971 50 123 4567", card.phones[0].number)
        assertEquals("Phone", card.phones[1].label)
        assertEquals("Fax", card.phones[2].label)
        assertTrue(card.address.contains("Dubai"))
    }

    @Test
    fun allCapsNameAndCompanyFromDomain() {
        val card = CardParser.parse(
            """
            SARAH AHMED
            Marketing Director
            sarah@brightwave.io
            (415) 555-0199
            """.trimIndent()
        )
        assertEquals("Sarah Ahmed", card.name)
        assertEquals("Marketing Director", card.title)
        assertEquals("Brightwave", card.company)
        assertEquals(1, card.phones.size)
    }

    @Test
    fun keepsAtMostFivePhonesAndHandles00Prefix() {
        val card = CardParser.parse(
            """
            Omar Khalid
            Mob 00966 55 111 2222
            Tel 011 222 3333
            WhatsApp +966 55 444 5555
            Direct 011 222 4444
            Fax 011 222 5555
            Home 011 222 6666
            """.trimIndent()
        )
        assertEquals(5, card.phones.size)
        assertEquals("+966 55 111 2222", card.phones[0].number)
        assertEquals("WhatsApp", card.phones[2].label)
    }

    @Test
    fun usesTextHeightToPickName() {
        val card = CardParser.parse(
            listOf(
                OcrLine("Global Imports", 30),
                OcrLine("Lina Haddad", 60),
                OcrLine("Buyer", 20),
                OcrLine("lina.h@globalimports.com", 18),
            )
        )
        assertEquals("Lina Haddad", card.name)
        assertEquals("Global Imports", card.company)
    }

    @Test
    fun servicesLine() {
        val card = CardParser.parse(
            """
            Northwind Logistics LLC
            Jordan Rivers
            Sales Manager
            Freight • Customs Clearance • Warehousing
            jordan@northwind.com
            """.trimIndent()
        )
        assertEquals("Freight, Customs Clearance, Warehousing", card.services)
        assertEquals("Jordan Rivers", card.name)

        val card2 = CardParser.parse("Lina Haddad\nDirector\nServices: Web design, SEO, Branding\nlina@site.com")
        assertEquals("Web design, SEO, Branding", card2.services)
        assertEquals("Director", card2.title)
    }
}
