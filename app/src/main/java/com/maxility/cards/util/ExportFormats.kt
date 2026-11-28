package com.maxility.cards.util

import com.maxility.cards.data.CardEntity

/** Contacts (.vcf) and CRM-ready CSV files. */
object ExportFormats {

    /** All cards in one vCard 3.0 file: importing it creates one contact per card. */
    fun vcf(cards: List<CardEntity>, groupName: String?): String = buildString {
        fun esc(s: String) = s.trim().replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")
        for (c in cards) {
            val (first, last) = splitName(c.name)
            append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
            append("N:${esc(last)};${esc(first)};;;\r\n")
            append("FN:${esc(c.name.ifBlank { c.company })}\r\n")
            if (c.company.isNotBlank()) append("ORG:${esc(c.company)}\r\n")
            if (c.title.isNotBlank()) append("TITLE:${esc(c.title)}\r\n")
            c.phones.filter { it.number.isNotBlank() }.forEach { p ->
                val type = when (p.label) {
                    "Mobile", "WhatsApp" -> "CELL"; "Fax" -> "WORK,FAX"; "Home" -> "HOME"; else -> "WORK"
                }
                append("TEL;TYPE=$type:${esc(p.number)}\r\n")
            }
            c.emails.forEach { append("EMAIL;TYPE=WORK:${esc(it)}\r\n") }
            c.websites.forEach { append("URL:${esc(it)}\r\n") }
            if (c.locations.isEmpty()) {
                if (c.address.isNotBlank()) append("ADR;TYPE=WORK:;;${esc(c.address)};;;;\r\n")
            } else {
                // Each site's address and numbers, labelled with the site's name (shown as the label on phones).
                var item = 0
                c.locations.forEach { l ->
                    val label = esc(l.name.ifBlank { c.company })
                    if (l.address.isNotBlank()) { item++; append("item$item.ADR;TYPE=WORK:;;${esc(l.address)};;;;\r\nitem$item.X-ABLabel:$label\r\n") }
                    l.phones.filter { it.number.isNotBlank() }.forEach { p ->
                        item++
                        val fax = if (p.label == "Fax") ",FAX" else ""
                        append("item$item.TEL;TYPE=WORK$fax:${esc(p.number)}\r\nitem$item.X-ABLabel:$label${if (p.label == "Fax") " Fax" else ""}\r\n")
                    }
                }
            }
            val note = listOf(c.memoText, c.services).filter { it.isNotBlank() }.joinToString("\n")
            if (note.isNotBlank()) append("NOTE:${esc(note)}\r\n")
            val cats = listOfNotNull(groupName?.takeIf { it.isNotBlank() }) + c.tags
            if (cats.isNotEmpty()) append("CATEGORIES:${cats.joinToString(",") { esc(it) }}\r\n")
            append("END:VCARD\r\n")
        }
    }

    /**
     * Follow-ups for any calendar: one event per card, from [startMillis] (e.g. tomorrow 10:00), 15 minutes
     * apart, with the contact details and memo in the description. [title] turns a name into "Follow up: …".
     */
    fun ics(cards: List<CardEntity>, startMillis: Long, title: (String) -> String, projectOf: (CardEntity) -> String): String = buildString {
        fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")
        val fmt = java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        val stamp = fmt.format(java.util.Date())
        append("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Maxility//Maxility Cards//EN\r\nCALSCALE:GREGORIAN\r\n")
        cards.forEachIndexed { i, c ->
            val begin = startMillis + i * 15 * 60_000L
            val who = listOf(c.name, c.company).filter { it.isNotBlank() }.joinToString(" – ")
            val desc = buildString {
                if (c.title.isNotBlank()) appendLine(c.title)
                c.phones.filter { it.number.isNotBlank() }.forEach { appendLine("${it.label}: ${it.number}") }
                c.emails.forEach { appendLine(it) }
                c.websites.forEach { appendLine(it) }
                projectOf(c).takeIf { it.isNotBlank() }?.let { appendLine(it) }
                if (c.memoText.isNotBlank()) { appendLine(); appendLine(c.memoText) }
            }.trim()
            append("BEGIN:VEVENT\r\n")
            append("UID:maxility-${c.id}-$begin@maxility.cards\r\n")
            append("DTSTAMP:$stamp\r\n")
            append("DTSTART:${fmt.format(java.util.Date(begin))}\r\n")
            append("DTEND:${fmt.format(java.util.Date(begin + 15 * 60_000L))}\r\n")
            append("SUMMARY:${esc(title(who))}\r\n")
            if (desc.isNotBlank()) append("DESCRIPTION:${esc(desc)}\r\n")
            if (c.address.isNotBlank()) append("LOCATION:${esc(c.address)}\r\n")
            append("END:VEVENT\r\n")
        }
        append("END:VCALENDAR\r\n")
    }

    enum class Crm(val label: String) { HubSpot("HubSpot"), Salesforce("Salesforce"), Zoho("Zoho CRM"), Pipedrive("Pipedrive") }

    /** A CSV in the CRM's own import format (its column names; lead source = the project / event). */
    fun crmCsv(crm: Crm, cards: List<CardEntity>, projectOf: (CardEntity) -> String): String {
        fun mobile(c: CardEntity) = c.phones.firstOrNull { it.label == "Mobile" || it.label == "WhatsApp" }?.number.orEmpty()
        fun work(c: CardEntity) = c.phones.firstOrNull { it.label != "Mobile" && it.label != "WhatsApp" && it.label != "Fax" && it.number.isNotBlank() }?.number
            ?: c.phones.firstOrNull { it.number.isNotBlank() }?.number.orEmpty()
        fun notes(c: CardEntity) = listOf(c.memoText, c.services, c.tags.joinToString(", ")).filter { it.isNotBlank() }.joinToString("\n")
        val header: List<String>
        val row: (CardEntity) -> List<String>
        when (crm) {
            Crm.HubSpot -> {
                header = listOf("First Name", "Last Name", "Email", "Phone Number", "Mobile Phone Number", "Job Title", "Company Name", "Website URL", "Street Address", "Lead Status", "Notes", "Event")
                row = { c -> val (f, l) = splitName(c.name); listOf(f, l, c.emails.firstOrNull().orEmpty(), work(c), mobile(c), c.title, c.company, c.websites.firstOrNull().orEmpty(), c.address, "NEW", notes(c), projectOf(c)) }
            }
            Crm.Salesforce -> {
                header = listOf("First Name", "Last Name", "Title", "Company", "Email", "Phone", "Mobile", "Website", "Street", "Lead Source", "Description")
                row = { c -> val (f, l) = splitName(c.name); listOf(f, l.ifBlank { c.company }, c.title, c.company.ifBlank { "-" }, c.emails.firstOrNull().orEmpty(), work(c), mobile(c), c.websites.firstOrNull().orEmpty(), c.address, projectOf(c).ifBlank { "Trade Show" }, notes(c)) }
            }
            Crm.Zoho -> {
                header = listOf("First Name", "Last Name", "Title", "Company", "Email", "Phone", "Mobile", "Website", "Street", "Lead Source", "Description")
                row = { c -> val (f, l) = splitName(c.name); listOf(f, l.ifBlank { c.company }, c.title, c.company, c.emails.firstOrNull().orEmpty(), work(c), mobile(c), c.websites.firstOrNull().orEmpty(), c.address, projectOf(c).ifBlank { "Trade Show" }, notes(c)) }
            }
            Crm.Pipedrive -> {
                header = listOf("Name", "First name", "Last name", "Email", "Phone", "Organization", "Job title", "Notes", "Label")
                row = { c -> val (f, l) = splitName(c.name); listOf(c.name, f, l, c.emails.firstOrNull().orEmpty(), work(c).ifBlank { mobile(c) }, c.company, c.title, notes(c), projectOf(c)) }
            }
        }
        return buildString {
            append('\uFEFF')
            append(Csv.line(header)).append("\r\n")
            cards.forEach { append(Csv.line(row(it))).append("\r\n") }
        }
    }
}
