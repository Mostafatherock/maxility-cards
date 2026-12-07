package com.maxility.cards.scan

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fixes found by the emulator accuracy report (roadmap best-reader-07). */
class ReaderFixesTest {

    @Test fun logoLetterInFrontOfCompanyGoes() {
        assertEquals("Northwind Solutions Inc.", CardParser.withoutLogoLetter("N Northwind Solutions Inc."))
        assertEquals("Swift Cargo Services", CardParser.withoutLogoLetter("S Swift Cargo Services"))
        assertEquals("Desert Rose Events", CardParser.withoutLogoLetter("n Desert Rose Events"))
        assertEquals("A Plus Trading", CardParser.withoutLogoLetter("A Plus Trading"))
    }

    @Test fun arabicAlNotAI() {
        assertEquals("Sara Al Mansoori", CardParser.arabicAl("Sara AI Mansoori"))
        assertEquals("Noura Al-Qahtani", CardParser.arabicAl("Noura AI-Qahtani"))
        assertEquals("AI", CardParser.arabicAl("AI"))
    }

    @Test fun zeroReadForO() {
        assertEquals("o.bennett@stonebridge-design.co.uk", CardParser.zeroAsO("0.bennett@stonebridge-design.co.uk", "Oliver Bennett"))
        assertEquals("sales2020@x.com", CardParser.zeroAsO("sales2020@x.com", "Oliver Bennett"))
        assertEquals("j0hn@x.com", CardParser.zeroAsO("j0hn@x.com", "Mary Smith"))
    }

    @Test fun companyFoundByDomainWithAccentsAndHyphen() {
        val card = CardParser.parse(listOf(
            OcrLine("Camille Dubois", 60), OcrLine("Directrice Commerciale", 30), OcrLine("Lumière Cosmétiques", 40),
            OcrLine("+33 1 42 68 53 00", 25), OcrLine("camille.dubois@lumiere-cosmetiques.fr", 25), OcrLine("lumiere-cosmetiques.fr", 25),
        ), region = "FR")
        assertEquals("Lumière Cosmétiques", card.company)
    }

    @Test fun addressWithCompanyWordIsNotTheCompany() {
        val card = CardParser.parse(listOf(
            OcrLine("Fatima Khan", 60), OcrLine("Account Executive", 30), OcrLine("Desert Rose Events", 40),
            OcrLine("+971 52 444 1188", 25), OcrLine("fatima@desertroseevents.com", 25), OcrLine("Dubai Media City, Building 7", 25),
        ), region = "AE")
        assertEquals("Desert Rose Events", card.company)
    }

    @Test fun italianTitleAndSrl() {
        val card = CardParser.parse(listOf(
            OcrLine("Marco Rossi", 60), OcrLine("Responsabile Acquisti", 30), OcrLine("Ferrara Alimentari S.r.l.", 40),
            OcrLine("+39 02 8765 4321", 25), OcrLine("m.rossi@ferrara-alimentari.it", 25),
        ), region = "IT")
        assertEquals("Responsabile Acquisti", card.title)
        assertEquals("Ferrara Alimentari S.r.l.", card.company)
    }

    @Test fun splitDomainsJoined() {
        assertEquals("www.desertroseevents.com", CardParser.mendDomain("www.desertroseevents. com"))
        assertEquals("james@whitfieldcole.com", CardParser.mendDomain("james@whitfieldcole. com"))
        assertEquals("lumiere-cosmetiques.fr", CardParser.mendDomain("lumiere-cosmetiques,fr"))
        assertEquals("cobaltrobotics.io", CardParser.mendDomain("cobaltrobotics. io"))
        assertEquals("Paris, France", CardParser.mendDomain("Paris, France"))
        assertEquals("Office 12, Dubai", CardParser.mendDomain("Office 12, Dubai"))
    }

    @Test fun splitWebsiteReadAsWebsite() {
        val card = CardParser.parse(listOf(OcrLine("Michael Brooks", 60), OcrLine("mbrooks@cobaltrobotics.io", 25), OcrLine("cobaltrobotics. io", 25)), region = "US")
        assertEquals(listOf("cobaltrobotics.io"), card.websites.map { it.removePrefix("https://").removePrefix("http://") })
    }
}
