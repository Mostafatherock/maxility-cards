package com.maxility.cards.ownkey

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Gitex build's Claude answer uses the server's field names (otherInfo, services). */
class OwnAiParseTest {
    @Test fun serverShapeAnswer() {
        val f = OwnAi.parse("""Here: {"name":"Sara Al Mansoori","title":"Marketing Director","company":"Gulf Pearl Trading",
            "phones":[{"label":"Mobile","number":"+971 50 765 4321"}],"emails":["sara.m@gulfpearl.com"],"websites":["gulfpearl.com"],
            "address":"Al Quoz, Dubai","social":[],"services":"","otherInfo":"سارة المنصوري"}""")
        assertEquals("Sara Al Mansoori", f.name)
        assertEquals("+971 50 765 4321", f.phones.single().number)
        assertEquals("Mobile", f.phones.single().label)
        assertEquals("سارة المنصوري", f.other)
    }
}
