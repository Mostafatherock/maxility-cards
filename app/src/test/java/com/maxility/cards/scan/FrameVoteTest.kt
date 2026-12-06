package com.maxility.cards.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameVoteTest {
    private fun l(text: String, conf: Float = 0.9f) = OcrLine(text, height = 30, conf = conf)

    @Test fun iconLettersThatChangeBetweenShotsAreDropped() {
        val a = listOf(l("Karim Haddad"), l("M karim@brightline.com"), l("Q www.brightline.com"), l("A +971 58 111 2222"))
        val b = listOf(l("Karim Haddad"), l("karim@brightline.com"), l("O www.brightline.com"), l("+971 58 111 2222"))
        val c = listOf(l("Karim Haddad"), l("@ karim@brightline.com"), l("www.brightline.com"), l("C +971 58 111 2222"))
        val merged = FrameVote.merge(a, listOf(b, c)).map { it.text }
        assertEquals(listOf("Karim Haddad", "karim@brightline.com", "www.brightline.com", "+971 58 111 2222"), merged)
    }

    @Test fun twoShotsAgreeingBeatTheMainShot() {
        val merged = FrameVote.merge(listOf(l("karim@brightiine.com")), listOf(listOf(l("karim@brightline.com")), listOf(l("karim@brightline.com"))))
        assertEquals("karim@brightline.com", merged.single().text)
    }

    @Test fun noiseSeenInOneShotOnlyIsDropped() {
        val merged = FrameVote.merge(listOf(l("Karim Haddad"), l("团"), l("xq", 0.3f)), listOf(listOf(l("Karim Haddad")), listOf(l("Karim Haddad"))))
        assertEquals(listOf("Karim Haddad"), merged.map { it.text })
    }

    @Test fun numbersSeenOnceAreKept() {
        val merged = FrameVote.merge(listOf(l("Karim Haddad"), l("+971 4 222 3333")), listOf(listOf(l("Karim Haddad"))))
        assertTrue(merged.any { it.text == "+971 4 222 3333" })
    }

    @Test fun lineMissedByMainShotButReadByAllOthersIsAdded() {
        val merged = FrameVote.merge(listOf(l("Karim Haddad")), listOf(listOf(l("Karim Haddad"), l("General Manager")), listOf(l("Karim Haddad"), l("General Manager"))))
        assertTrue(merged.any { it.text == "General Manager" })
    }

    @Test fun realOneLetterWordsStay() {
        assertEquals("A subsidiary of Emirates Group", FrameVote.agreed("A subsidiary of Emirates Group", listOf("A subsidiary of Emirates Group")))
    }

    @Test fun singleShotIsUnchanged() {
        val a = listOf(l("M karim@brightline.com"))
        assertEquals(a, FrameVote.merge(a, emptyList()))
    }
}
