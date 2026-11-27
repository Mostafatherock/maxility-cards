package com.maxility.cards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeniorityTest {
    @Test
    fun englishTitles() {
        assertEquals(Seniority.CLevel, Seniority.of("CEO & Co-Founder"))
        assertEquals(Seniority.CLevel, Seniority.of("Managing Director"))
        assertEquals(Seniority.VicePresident, Seniority.of("VP Sales EMEA"))
        assertEquals(Seniority.Director, Seniority.of("Director of Marketing"))
        assertEquals(Seniority.Head, Seniority.of("Head of Procurement"))
        assertEquals(Seniority.Manager, Seniority.of("Senior Sales Manager"))
        assertEquals(Seniority.Senior, Seniority.of("Senior Engineer"))
        assertNull(Seniority.of("Sales Representative"))
        assertNull(Seniority.of(""))
    }

    @Test
    fun otherLanguages() {
        assertEquals(Seniority.CLevel, Seniority.of("Geschäftsführer"))
        assertEquals(Seniority.Head, Seniority.of("Abteilungsleiter Einkauf"))
        assertEquals(Seniority.CLevel, Seniority.of("Directeur Général"))
        assertEquals(Seniority.Director, Seniority.of("Directora Comercial"))
        assertEquals(Seniority.CLevel, Seniority.of("代表取締役社長"))
        assertEquals(Seniority.Manager, Seniority.of("销售经理"))
    }
}
