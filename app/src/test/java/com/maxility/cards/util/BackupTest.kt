package com.maxility.cards.util

import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Phone
import com.maxility.cards.data.Location
import com.maxility.cards.data.Column
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val card = CardEntity(
        name = "Jordan Rivers", title = "Head of Operations", company = "Northwind Logistics",
        phones = listOf(Phone("Mobile", "+971 50 123 4567"), Phone("Office", "+971 4 765 4321")),
        emails = listOf("jordan@northwind.example"), websites = listOf("northwind.example"),
        address = "Dubai, UAE", services = "Freight, customs", memoText = "Met at booth 12, \"wants\" pricing",
        tags = listOf("Hot", "Logistics"), stage = "Prospect", favorite = true, createdAt = 1_764_000_000_000,
    )

    @Test
    fun backupJsonRoundTrip() {
        val item = BackupFormat.Item(card, "Gitex 2026", mapOf("Sister company" to "ABC Trading"), BackupFormat.Files("photos/a.jpg", "", "voice/a.m4a", ""))
        val back = BackupFormat.read(BackupFormat.write(listOf(item))).single()
        assertEquals(card.copy(id = 0), back.card)
        assertEquals("Gitex 2026", back.projectName)
        assertEquals(mapOf("Sister company" to "ABC Trading"), back.custom)
        assertEquals("voice/a.m4a", back.files.audio)
    }

    @Test
    fun csvQuotesSeparatorsAndBom() {
        val rows = Csv.parse("﻿\"Name\",\"Memo\"\r\n\"Jordan\",\"line 1\nline \"\"2\"\"\"\r\n")
        assertEquals(listOf("Name", "Memo"), rows[0])
        assertEquals("line 1\nline \"2\"", rows[1][1])
        // Excel in Europe uses ";"
        assertEquals(listOf(listOf("Name", "Firma"), listOf("Jordan", "Northwind")), Csv.parse("Name;Firma\nJordan;Northwind\n"))
    }

    @Test
    fun rowToItemMapsColumnsProjectFilesAndCustom() {
        val keys = listOf("NAME", "COMPANY", "PHONE1", "EMAIL1", "TAGS", "#project", "#front", "custom:Booth")
        val item = Importer.rowToItem(keys, listOf("Jordan Rivers", "Northwind", "+971 50 123 4567", "jordan@northwind.example", "Hot; VIP", "Gitex", "photos/j.jpg", "B12"))
        assertEquals("Jordan Rivers", item.card.name)
        assertEquals("+971 50 123 4567", item.card.phones.first().number)
        assertEquals(listOf("Hot", "VIP"), item.card.tags)
        assertEquals("Gitex", item.projectName)
        assertEquals("photos/j.jpg", item.files.front)
        assertEquals(mapOf("Booth" to "B12"), item.custom)
    }

    @Test
    fun namesSplitIntoFirstAndLast() {
        assertEquals("Jordan A." to "Rivers", splitName("Jordan A.  Rivers"))
        assertEquals("" to "王小明", splitName("王小明"))
        assertEquals("" to "", splitName("  "))
    }

    @Test
    fun vcfHasOneContactPerCardWithLabel() {
        val v = ExportFormats.vcf(listOf(card, card.copy(name = "Sam Lee", phones = emptyList())), "Gitex 2026")
        assertEquals(2, Regex("BEGIN:VCARD").findAll(v).count())
        assertTrue(v.contains("N:Rivers;Jordan;;;"))
        assertTrue(v.contains("TEL;TYPE=CELL:+971 50 123 4567"))
        assertTrue(v.contains("CATEGORIES:Gitex 2026,Hot,Logistics"))
    }

    @Test
    fun crmCsvUsesTheCrmsColumnNames() {
        val hub = ExportFormats.crmCsv(ExportFormats.Crm.HubSpot, listOf(card)) { "Gitex 2026" }.removePrefix("﻿")
        val rows = Csv.parse(hub)
        assertEquals("First Name", rows[0][0])
        assertEquals(listOf("Jordan", "Rivers", "jordan@northwind.example", "+971 4 765 4321", "+971 50 123 4567"), rows[1].take(5))
        val sf = Csv.parse(ExportFormats.crmCsv(ExportFormats.Crm.Salesforce, listOf(card)) { "Gitex 2026" })
        assertEquals("Lead Source", sf[0][9])
        assertEquals("Gitex 2026", sf[1][9])
    }

    @Test
    fun icsHasOneEventPerCardFifteenMinutesApart() {
        val start = 1_767_261_600_000L // 2026-01-01 10:00 UTC
        val ics = ExportFormats.ics(listOf(card, card.copy(id = 2, name = "Sam, Lee")), start, { "Follow up: $it" }) { "Gitex" }
        assertEquals(2, Regex("BEGIN:VEVENT").findAll(ics).count())
        assertTrue(ics.contains("DTSTART:20260101T100000Z"))
        assertTrue(ics.contains("DTSTART:20260101T101500Z"))
        assertTrue(ics.contains("SUMMARY:Follow up: Sam\\, Lee – Northwind Logistics"))
    }

    private val sites = card.copy(
        address = "Plot 45, Jebel Ali",
        locations = listOf(
            Location("Plastics Factory (Dubai)", "Plot 45, Jebel Ali", listOf(Phone("Phone", "+971 4 880 1000"), Phone("Fax", "+971 4 880 1001"))),
            Location("Showroom (Ajman)", "Sheikh Rashid Street", listOf(Phone("Phone", "+971 6 740 3000"))),
        ),
    )

    @Test
    fun locationsSurviveBackupVcfAndCsv() {
        val item = BackupFormat.Item(sites, null, emptyMap(), BackupFormat.Files("", "", "", ""))
        assertEquals(sites.locations, BackupFormat.read(BackupFormat.write(listOf(item))).single().card.locations)

        val v = ExportFormats.vcf(listOf(sites), null)
        assertTrue(v.contains("item1.ADR;TYPE=WORK:;;Plot 45\\, Jebel Ali;;;;\r\nitem1.X-ABLabel:Plastics Factory (Dubai)"))
        assertTrue(v.contains("TEL;TYPE=WORK,FAX:+971 4 880 1001\r\nitem3.X-ABLabel:Plastics Factory (Dubai) Fax"))
        assertTrue(v.contains("X-ABLabel:Showroom (Ajman)"))
        assertTrue(!v.contains("\nADR;TYPE=WORK:;;Plot 45")) // not twice

        assertEquals(
            "Plastics Factory (Dubai): Phone +971 4 880 1000 · Fax +971 4 880 1001 | Showroom (Ajman): Sheikh Rashid Street · Phone +971 6 740 3000",
            Column.LOCATIONS.get(sites),
        )
        assertEquals("", Column.LOCATIONS.get(card))
    }
}
