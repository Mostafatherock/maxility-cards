package com.maxility.cards.scan

import com.maxility.cards.data.Phone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NanoReaderTest {
    private val lines = listOf(
        OcrLine("Brightline."), OcrLine("Karim Haddad"), OcrLine("General Manager"),
        OcrLine("+971 58 111 2222"), OcrLine("karim@brightline.com"), OcrLine("Al Quoz 3, Dubai"),
    )

    @Test fun parsesJsonInsideOtherText() {
        val c = NanoReader.parse("""Sure! ```json
            {"name":"Karim Haddad","title":"General Manager","company":"Brightline","phones":[{"label":"Mobile","number":"+971 58 111 2222"}],"emails":["karim@brightline.com"],"websites":[],"address":"Al Quoz 3, Dubai"}
            ```""")!!
        assertEquals("Karim Haddad", c.name)
        assertEquals(listOf(Phone("Mobile", "+971 58 111 2222")), c.phones)
    }

    @Test fun inventedValuesAreDropped() {
        val c = ParsedCard(name = "Karim Haddad", title = "CEO", company = "Brightline LLC",
            phones = listOf(Phone("Mobile", "+971 58 111 2222"), Phone("Office", "+971 4 999 8888")),
            emails = listOf("karim@brightline.com", "info@brightline.com"), address = "Al Quoz 3, Dubai, UAE")
        val v = NanoReader.verified(c, lines)
        assertEquals("Karim Haddad", v.name)
        assertEquals("", v.title)            // "CEO" is not on the card
        assertEquals("", v.company)          // "Brightline LLC": "LLC" is not on the card
        assertEquals(1, v.phones.size)
        assertEquals(listOf("karim@brightline.com"), v.emails)
        assertEquals("", v.address)          // "UAE" is not on the card
    }

    @Test fun mergeKeepsWhatThePhoneHadInOtherInfo() {
        val phone = ParsedCard(name = "Brightline", title = "General Manager", phones = listOf(Phone("Phone", "+971 58 111 2222")), otherInfo = "Karim Haddad")
        val nano = ParsedCard(name = "Karim Haddad", company = "Brightline")
        val m = NanoReader.merge(phone, nano)
        assertEquals("Karim Haddad", m.name)
        assertEquals("Brightline", m.company)
        assertEquals("General Manager", m.title)
        assertTrue(!m.otherInfo.contains("Karim Haddad"))
        assertEquals(1, m.phones.size)
    }
}
