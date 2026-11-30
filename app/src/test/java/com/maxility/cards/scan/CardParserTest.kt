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
        assertEquals("Office", card.phones[1].label) // "T"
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
    fun keepsAllSixPhonesAndHandles00Prefix() {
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
        assertEquals(6, card.phones.size) // every number is kept
        assertEquals("+966 55 111 2222", card.phones[0].number)
        assertEquals("WhatsApp", card.phones[1].label) // mobile numbers first
        assertEquals("Fax", card.phones.last().label)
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

    @Test
    fun socialHandles() {
        val card = CardParser.parse(
            """
            Maya Chen
            Product Designer
            maya@studio-demo.com
            www.studio-demo.com
            instagram.com/maya.designs
            IG: @maya_ig
            in/mayachen
            Tel +1 555 0100 x 23
            """.trimIndent()
        )
        assertEquals("Maya Chen", card.name)
        assertEquals(listOf("www.studio-demo.com"), card.websites)
        assertTrue(card.social.contains("https://instagram.com/maya.designs"))
        assertTrue(card.social.contains("https://instagram.com/maya_ig"))
        assertTrue(card.social.contains("https://linkedin.com/in/mayachen"))
        assertEquals(3, card.social.size)
        assertEquals(1, card.phones.size)
    }

    @Test
    fun customFieldsAndOtherInfo() {
        val card = CardParser.parse(
            """
            Omar Haddad
            General Manager
            Haddad Trading LLC
            Sister Co.: Blue Palm Logistics
            Proud sponsor of the Spring Expo
            omar@haddadtrading.com
            """.trimIndent(),
            customFields = listOf("Sister company"),
        )
        assertEquals("Omar Haddad", card.name)
        assertEquals("Blue Palm Logistics", card.custom["Sister company"])
        assertEquals("Proud sponsor of the Spring Expo", card.otherInfo)
        assertEquals("Haddad Trading LLC", card.company)
    }

    @Test
    fun labelMatching() {
        assertTrue(CardParser.labelMatches("Sister Co.", "Sister company"))
        assertTrue(CardParser.labelMatches("sister companies", "Sister company"))
        assertTrue(CardParser.labelMatches("Sistr company", "Sister company"))
        assertTrue(!CardParser.labelMatches("Tel", "Sister company"))
    }

    @Test
    fun germanCard() {
        val card = CardParser.parse(
            """
            Müller Logistik GmbH
            Anna Schmidt
            Vertriebsleiterin
            Mobil: +49 170 1234567
            Telefon: +49 89 123456-0
            anna.schmidt@mueller-logistik.de
            Hauptstraße 12, 80331 München
            """.trimIndent()
        )
        assertEquals("Anna Schmidt", card.name)
        assertEquals("Vertriebsleiterin", card.title)
        assertEquals("Müller Logistik GmbH", card.company)
        assertEquals("Mobile", card.phones[0].label)
        assertEquals("Phone", card.phones[1].label)
        assertTrue(card.address.contains("Hauptstraße"))
    }

    @Test
    fun frenchAndSpanishCards() {
        val fr = CardParser.parse("Dupont Conseil SARL\nMarie Dupont\nDirectrice commerciale\nTél. 01 23 45 67 89\n12 rue de la Paix, 75002 Paris")
        assertEquals("Marie Dupont", fr.name)
        assertEquals("Directrice commerciale", fr.title)
        assertEquals("Dupont Conseil SARL", fr.company)
        assertTrue(fr.address.contains("rue de la Paix"))

        val es = CardParser.parse("Carlos Ruiz\nGerente de Ventas\nGrupo Ibérica S.L.\nMóvil: +34 612 345 678\nCalle Mayor 5, Madrid")
        assertEquals("Carlos Ruiz", es.name)
        assertEquals("Gerente de Ventas", es.title)
        assertEquals("Grupo Ibérica S.L.", es.company)
        assertEquals("Mobile", es.phones[0].label)
    }

    /** What the icon reader turns "logo + text" into must be understood by the parser. */
    @Test
    fun iconLabelledLinesBecomeLinksAndPhoneLabels() {
        val card = CardParser.parse(
            listOf(
                OcrLine("Jordan Rivers"), OcrLine("Northwind Logistics"),
                OcrLine("instagram: maxility"), OcrLine("linkedin: jordanrivers x: jordanrivers"),
                OcrLine("WhatsApp: +971 50 123 4567"), OcrLine("Fax: +971 4 765 4300"),
            )
        )
        assertTrue(card.social.toString(), card.social.contains("https://instagram.com/maxility"))
        assertTrue(card.social.toString(), card.social.contains("https://linkedin.com/in/jordanrivers"))
        assertTrue(card.social.toString(), card.social.contains("https://x.com/jordanrivers"))
        assertEquals("WhatsApp", card.phones.first { it.number.contains("50 123") }.label)
        assertEquals("Fax", card.phones.first { it.number.contains("4300") }.label)
    }

    /** The owner's example: three sites on the back, each with city, site name, address, T and F. */
    @Test
    fun severalSitesBecomeLocations() {
        val card = CardParser.parse(
            """
            Karim Haddad
            Sales Director
            M: +971 50 111 2222
            karim@goldline-industries.com
            www.goldline-industries.com
            DUBAI | Plastics Factory
            Plot 45, Jebel Ali Industrial Area 1
            T +971 4 880 1000  F +971 4 880 1001
            SHARJAH
            Brass Products Factory
            Industrial Area 13, Sharjah
            T +971 6 530 2000
            F +971 6 530 2001
            AJMAN | Showroom - Office
            Sheikh Rashid Street, Al Jurf
            T +971 6 740 3000  F +971 6 740 3001
            """.trimIndent()
        )
        assertEquals("Karim Haddad", card.name)
        assertEquals(listOf("+971 50 111 2222"), card.phones.map { it.number })
        assertEquals(3, card.locations.size)
        val (a, b, c) = card.locations
        assertEquals("Plastics Factory (Dubai)", a.name)
        assertEquals("Plot 45, Jebel Ali Industrial Area 1", a.address)
        assertEquals(listOf("Office" to "+971 4 880 1000", "Fax" to "+971 4 880 1001"), a.phones.map { it.label to it.number })
        assertEquals("Brass Products Factory (Sharjah)", b.name)
        assertEquals("Industrial Area 13, Sharjah", b.address)
        assertEquals(2, b.phones.size)
        assertEquals("Showroom - Office (Ajman)", c.name)
        assertEquals("Fax", c.phones[1].label)
        assertEquals(a.address, card.address)
    }

    @Test
    fun oneOfficeAddressIsNotALocation() {
        val card = CardParser.parse(
            """
            Sara Lopez
            Office Manager
            T: +34 91 555 0101
            Head Office: Calle Mayor 10, Madrid
            """.trimIndent()
        )
        assertTrue(card.locations.isEmpty())
        assertEquals(1, card.phones.size)
    }

    /** The owner's example: the person's mobile on the front, three sites with T / F (one as a range) on the back. */
    @Test
    fun manyNumbersMobileFirstFaxLastRangesSplit() {
        val card = CardParser.parse(
            """
            Omar Nasser
            Purchasing Manager
            mob. +971 50 999 8888
            omar@example-group.com
            T +971 4 880 1000
            F +971 4 880 1001
            T +971 6 538811-12
            F +971 6 538813
            T +971 6 740 3000
            F +971 6 740 3001
            """.trimIndent()
        )
        assertEquals(8, card.phones.size)
        assertEquals("Mobile" to "+971 50 999 8888", card.phones[0].label to card.phones[0].number)
        assertTrue(card.phones.any { it.number == "+971 6 538811" } && card.phones.any { it.number == "+971 6 538812" })
        assertEquals(listOf("Office", "Office", "Office", "Office"), card.phones.drop(1).take(4).map { it.label })
        assertEquals(listOf("Fax", "Fax", "Fax"), card.phones.takeLast(3).map { it.label })
    }

    /** The owner's Bahrain card: the email domain was misread; the website on the card fixes it. */
    @Test
    fun emailDomainFixedFromTheWebsite() {
        val card = CardParser.parse(
            """
            Hassan Ali
            Sales Engineer
            se1@bahreinpipes.com
            www.bahrainpipes.com
            T +973 1772 1234 extn. 205
            """.trimIndent(),
            region = "BH",
        )
        assertEquals(listOf("se1@bahrainpipes.com"), card.emails)
        assertTrue("emails" in card.doubtful)
    }

    @Test
    fun lookAlikeLettersInCommonWords() {
        assertEquals("Division", CardParser.fixWord("Dlvision"))
        assertEquals("GROUP", CardParser.fixWord("GR0UP"))
        assertEquals("Hajl", CardParser.fixWord("Hajl")) // unknown names are left alone
        val card = CardParser.parse("Ahmed Saleh\nDlvision of Haji Hassan Group\nahmed@hhgroup.com")
        assertEquals("Haji Hassan Group", card.group)
    }

    /** Garbage from an Arabic side read by the Latin reader must not become phone numbers. */
    @Test
    fun implausibleNumbersAreDropped() {
        val card = CardParser.parse(
            """
            Mira Haddad
            Travel Retail Manager
            M +971 55 194 3286
            181 155 0(00
            """.trimIndent(),
            region = "AE",
        )
        assertEquals(listOf("+971 55 194 3286"), card.phones.map { it.number })
    }

    @Test
    fun arabicIndicDigitsBecomeNumbers() {
        val card = CardParser.parse("Omar\nموبايل: ٠٥٠١٢٣٤٥٦٧", region = "AE")
        assertEquals("0501234567", card.phones.single().number.filter { it.isDigit() })
    }
}
