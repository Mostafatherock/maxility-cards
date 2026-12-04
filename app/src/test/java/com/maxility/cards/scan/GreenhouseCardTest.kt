package com.maxility.cards.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner's 3rd example (2 Dec): Greenhouse Foodstuff card, English front, back is a grid of brand logos. */
class GreenhouseCardTest {
    private val front = """
        GREENHOUSE
        Foodstuff Trading LLC
        Rahul Menon
        Key Account Manager
        T: +971 4 885 1234
        M: +971 50 123 4567
        Dubai Investment Park 2, Community 597
        P.O. Box 12345, Dubai, UAE
        UAE | KSA | QATAR | OMAN
        rahul@greenhouseuae.com
        www.greenhouseuae.com
        houseuae.com
    """.trimIndent()

    @Test
    fun greenhouseCard() {
        val card = CardParser.parse(front, region = "AE")
        println(card)
        assertEquals(listOf("www.greenhouseuae.com"), card.websites)
        assertTrue(card.address, card.address.contains("Dubai Investment Park 2"))
        assertTrue(card.address, card.address.contains("P.O. Box 12345"))
        assertFalse(card.address, card.address.contains("KSA"))
        assertTrue(card.otherInfo, card.otherInfo.contains("UAE, KSA, Qatar, Oman") || card.services.isEmpty())
        assertEquals("Key Account Manager", card.title)
        assertEquals(2, card.phones.size)
    }

    @Test
    fun countryLineIsCountries() {
        assertEquals(listOf("UAE", "KSA", "Qatar", "Oman"), CardParser.countriesIn("UAE | KSA | QATAR | OMAN"))
        assertEquals(emptyList<String>(), CardParser.countriesIn("Freight | Customs | Warehousing"))
    }

    @Test
    fun websiteFragmentDropped() {
        assertEquals(listOf("www.greenhouseuae.com"), CardParser.dropFragments(listOf("www.greenhouseuae.com", "houseuae.com"), listOf("rahul@greenhouseuae.com")))
        assertEquals(emptyList<String>(), CardParser.dropFragments(listOf("houseuae.com"), listOf("rahul@greenhouseuae.com")))
        assertEquals(listOf("www.greenhouseuae.com"), CardParser.dropFragments(listOf("www.greenhouseuae.com"), listOf("rahul@greenhouseuae.com")))
        assertEquals(listOf("www.acme.com", "shop.acme.de"), CardParser.dropFragments(listOf("www.acme.com", "shop.acme.de"), emptyList()))
    }
}

class ArabicCheckTest {
    private fun line(t: String) = OcrLine(t, 20, 0, 0)

    @Test
    fun logoNoiseIsNotArabic() {
        val noise = listOf(line("لأمناصسمم 2") to 62f, line("عامدم غامعمؤدعنام") to 58f, line("أوطنام 7") to 60f)
        assertEquals(emptyList<OcrLine>(), ArabicReader.realArabic(noise))
    }

    @Test
    fun realArabicIsKept() {
        val real = listOf(line("شركة النسمة للتجارة") to 66f, line("مدير المبيعات") to 70f, line("لأمناصسمم") to 58f)
        assertEquals(listOf("شركة النسمة للتجارة", "مدير المبيعات"), ArabicReader.realArabic(real).map { it.text })
    }
}

class CountCheckTest {
    @Test
    fun missingPhoneIsReported() {
        val raw = "John Smith\nT: +971 4 765 4321\nM: +971 50 123 4567\nF: +971 4 765 4300\njohn@acme.com\nwww.acme.com"
        val c = CardParser.countCheck(raw, listOf("+971 4 765 4321", "+971 50 123 4567"), listOf("john@acme.com"), listOf("www.acme.com"))
        assertEquals(listOf(CardParser.CountCheck("phones", 3, 2)), c)
    }

    @Test
    fun nothingMissing() {
        val raw = "T: +971 4 765 4321\njohn@acme.com\nwww.acme.com"
        assertEquals(emptyList<CardParser.CountCheck>(), CardParser.countCheck(raw, listOf("+971 4 765 4321"), listOf("john@acme.com"), listOf("www.acme.com")))
    }
}
