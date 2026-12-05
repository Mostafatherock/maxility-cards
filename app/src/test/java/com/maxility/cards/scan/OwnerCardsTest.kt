package com.maxility.cards.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's sample cards (5 Dec), with made-up names and numbers in the same layouts. The lines are what the
 * phone's reader gave (or would give) on two different shots: the small icons in front of lines come out as
 * random letters ("A", "O", "@", "M", "团"), different each time. Both shots must give the same result.
 */
class OwnerCardsTest {
    private fun l(text: String, h: Int = 30) = OcrLine(text, height = h)

    // Front: name over two lines in large type, icons before every contact line, logo text on the dark half.
    // Back: three social handles on one line, each with its platform icon in front.
    private val shot1 = listOf(
        l("Karim", 64), l("Haddad", 64), l("General Manager", 32),
        l("+971 58 111 2222"), l("+971 55 333 4444"),
        l("M karim@brightline.com"), l("Q www.brightline.com"), l("United Arab Emirates"),
        l("Brightline.", 50), l("Growth, measured everywhere", 18),
        l("@brightlineLmena 团/company/brightline"),
    )
    private val shot2 = listOf(
        l("Karim", 64), l("Haddad", 64), l("General Manager", 32),
        l("+971 58 111 2222"), l("+971 55 333 4444"),
        l("karim@brightline.com"), l("www.brightline.com"), l("United Arab Emirates"),
        l("Brightline.", 50), l("Growth, measured everywhere", 18),
        l("Abrightline.mena Obrightline_mena in/company/brightline"),
    )

    @Test
    fun ownCardSameEveryTime() {
        for (shot in listOf(shot1, shot2)) {
            val card = CardParser.parse(shot, region = "AE")
            println(card)
            assertEquals("Karim Haddad", card.name)
            assertEquals("General Manager", card.title)
            assertEquals("Brightline", card.company)
            assertEquals(listOf("karim@brightline.com"), card.emails)
            assertEquals(listOf("www.brightline.com"), card.websites)
            assertEquals(2, card.phones.size)
            assertTrue(card.address, card.address.contains("United Arab Emirates"))
            assertTrue(card.social.toString(), card.social.any { it.contains("linkedin.com/company/brightline") })
            assertFalse(card.title.contains("brightline", ignoreCase = true))
        }
        val second = CardParser.parse(shot2, region = "AE")
        assertTrue(second.social.toString(), "@brightline.mena" in second.social && "@brightline_mena" in second.social)
    }

    @Test
    fun spacedOutWebsiteIsJoined() {
        val card = CardParser.parse(
            listOf(l("SAMIR DHANUKA", 40), l("Marketing Manager"), l("+971 50 222 0396"), l("marketing@sandhill.ae"), l("w w w . s a n d h i l l . c o m")),
            region = "AE",
        )
        assertEquals(listOf("www.sandhill.com"), card.websites)
        assertEquals("Samir Dhanuka", card.name)
    }

    @Test
    fun companyWithLlcIsNotJoinedToName() {
        val card = CardParser.parse(
            listOf(l("CRYSTAL GLOW", 34), l("DECOR WORKS L.L.C", 20), l("+971 50 111 2233"), l("crystalglow@gmail.com"), l("Ajman, UAE")),
            region = "AE",
        )
        assertFalse(card.name, card.name.contains("Decor", ignoreCase = true))
        assertTrue(card.company, card.company.contains("DECOR WORKS", ignoreCase = true))
    }

    @Test
    fun singleLetterLabelsStay() {
        val card = CardParser.parse(listOf(l("Rami Saleh", 40), l("T : +971 4 823 9533"), l("M : +971 56 654 4743")), region = "AE")
        assertEquals(2, card.phones.size)
    }

    @Test
    fun iconLettersRemoved() {
        assertEquals("+971 58 111 2222", CardParser.cleanLine("C +971 58 111 2222"))
        assertEquals("/company/brightline", CardParser.cleanLine("团/company/brightline"))
        assertEquals("www.sandhill.com", CardParser.cleanLine("w w w . s a n d h i l l . c o m"))
        assertEquals("A subsidiary of Haji Group", CardParser.cleanLine("A subsidiary of Haji Group"))
        assertEquals("T +971 4 885 1234", CardParser.cleanLine("T +971 4 885 1234"))
    }

    @Test
    fun samePhonesPrintedTwiceAreSavedOnce() {
        val card = CardParser.parse(
            listOf(l("C +971 50 111 2233"), l("+971 50 444 5566"), l("CRYSTAL GLOW", 30), l("DECOR WORKS L.L.C", 20),
                l("+971 50 111 2233"), l("+971 50 444 5566"), l("crystalglow@gmail.com"), l("Ajman, UAE")),
            region = "AE",
        )
        assertEquals(2, card.phones.size)
    }

    @Test
    fun mobLabelWithNumberWithoutSpaces() {
        val card = CardParser.parse(
            listOf(l("Walid Nasser", 36), l("Sales Director - MENA & AFRICA"), l("mob. +201021160268"), l("sales19@plastico.gr"), l("Plastico S.A. | Plastic Piping Systems")),
            region = "AE",
        )
        assertEquals(1, card.phones.size)
        assertEquals("Walid Nasser", card.name)
        assertEquals(listOf("sales19@plastico.gr"), card.emails)
    }

    @Test
    fun logoLetterIsNotTheCompany() {
        val card = CardParser.parse(
            listOf(l("Karim", 64), l("Haddad", 80), l("General Manager", 32), l("+971 58 111 2222"),
                l("karim@brightline.com"), l("www.brightline.com"), l("M", 40)),
            region = "AE",
        )
        assertEquals("Brightline", card.company)
        // "Haddad" is taller in the reader's box (descender / different shot): still one name.
        assertEquals("Karim Haddad", card.name)
    }

    @Test
    fun misreadLogoTakesTheDomainSpelling() {
        val card = CardParser.parse(
            listOf(l("Karim Haddad", 64), l("General Manager", 32), l("+971 58 111 2222"), l("karim@brightline.com"), l("Brigtine", 50)),
            region = "AE",
        )
        assertEquals("Brightline", card.company)
    }

    /**
     * Owner's example (5 Dec): name alone in big type at the top, then WhatsApp / phone / Instagram / email /
     * website / pin icons. The brand word repeats (handle, email, website), so it is never the name.
     */
    private fun brandCard(vararg icons: String) = listOf(
        l("RAHIM", 60), l("Business Development Executive"),
        l(icons[0] + "055 111 22 33"), l(icons[0] + "055 44 555 66"), l(icons[1] + "06 777 88 99"),
        l(icons[2] + "lunacraftsuae"), l(icons[3] + "lunacraftsuae@gmail.com"), l("www.luna-crafts.com"),
        l(icons[4] + "al nahda 2, umm al quwain"),
    )

    @Test
    fun repeatedBrandWordIsNeverTheName() {
        for (icons in listOf(arrayOf("", "", "", "", ""), arrayOf("© ", "L ", "O ", "= ", "Q "), arrayOf("WhatsApp ", "", "Instagram ", "", ""))) {
            val card = CardParser.parse(brandCard(*icons), region = "AE")
            assertEquals("Rahim", card.name)
            assertEquals("Business Development Executive", card.title)
            assertEquals(3, card.phones.size)
            assertEquals(listOf("lunacraftsuae@gmail.com"), card.emails)
            assertTrue(card.social.toString(), card.social.single().endsWith("lunacraftsuae"))
            assertEquals("al nahda 2, umm al quwain", card.address)
        }
    }

    @Test
    fun nameThatIsAlsoTheEmailStaysTheName() {
        val card = CardParser.parse(
            listOf(l("Karim", 64), l("Haddad", 64), l("Sales Manager", 30), l("+971 50 123 4567"), l("karimhaddad@gmail.com")),
            region = "AE",
        )
        assertEquals("Karim Haddad", card.name)
        assertTrue(card.social.toString(), card.social.isEmpty())
    }
}
