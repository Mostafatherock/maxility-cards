package com.maxility.cards.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writing the phone can't read never becomes a name, title or company (owner 7 Dec). */
class UnreadableGuardTest {
    private fun l(text: String, h: Int = 30, conf: Float = 0.92f) = OcrLine(text, height = h, conf = conf)

    @Test fun arabicReadAsLatinLettersIsNotTheName() {
        // An Arabic name and company above the English ones, read by the Latin reader as unsure letters.
        val lines = listOf(
            l("Jlall Lus yiall", 60, conf = 0.21f), l("asi ylo dbs", 40, conf = 0.33f),
            l("Omar Saleh", 44), l("Sales Manager"), l("Gulf Star Trading LLC"),
            l("+971 50 123 4567"), l("omar@gulfstar.ae"),
        )
        val c = CardParser.parse(lines, region = "AE")
        assertEquals("Omar Saleh", c.name)
        assertEquals("Sales Manager", c.title)
        assertEquals("Gulf Star Trading LLC", c.company)
        assertFalse(c.otherInfo.contains("Jlall"))
    }

    @Test fun cardFullOfUnreadableWritingGivesNoMadeUpName() {
        val lines = listOf(l("Jlall Lus yiall", 60, conf = 0.2f), l("asi ylo dbs", 40, conf = 0.3f), l("+971 50 123 4567"))
        val c = CardParser.parse(lines, region = "AE")
        assertEquals("", c.name)
        assertEquals("", c.company)
        assertEquals(1, c.phones.size)
    }

    @Test fun unsureLineWithAnEmailIsStillUsed() {
        val c = CardParser.parse(listOf(l("Omar Saleh", 44), l("omar@gulfstar.ae", conf = 0.3f)), region = "AE")
        assertEquals(listOf("omar@gulfstar.ae"), c.emails)
    }

    @Test fun chineseOnlyCardUsesChineseName() {
        val lines = listOf(l("王小明", 60), l("销售经理"), l("深圳光明科技有限公司"), l("+86 138 0013 8000"), l("wang@gmkj.cn"))
        val c = CardParser.parse(lines, region = "CN")
        assertEquals("王小明", c.name)
        assertEquals("销售经理", c.title)
        assertEquals("深圳光明科技有限公司", c.company)
    }

    @Test fun bilingualCardFillsFieldsInEnglishAndKeepsChineseInOtherInfo() {
        val lines = listOf(
            l("王小明", 60), l("David Wang", 50), l("Sales Manager"), l("销售经理"),
            l("Guangming Technology Co., Ltd."), l("深圳光明科技有限公司"), l("+86 138 0013 8000"), l("david@gmkj.cn"),
        )
        val c = CardParser.parse(lines, region = "CN")
        assertEquals("David Wang", c.name)
        assertEquals("Sales Manager", c.title)
        assertEquals("Guangming Technology Co., Ltd.", c.company)
        assertTrue(c.otherInfo.contains("王小明"))
        assertTrue(c.otherInfo.contains("深圳光明科技有限公司"))
    }
}
