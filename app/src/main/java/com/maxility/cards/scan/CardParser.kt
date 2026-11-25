package com.maxility.cards.scan

import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Phone

/** One line of OCR output. [height] is the text height in pixels (bigger text = likely name/company). */
data class OcrLine(val text: String, val height: Int = 0)

data class ParsedCard(
    val name: String = "",
    val title: String = "",
    val company: String = "",
    val phones: List<Phone> = emptyList(),
    val emails: List<String> = emptyList(),
    val websites: List<String> = emptyList(),
    val address: String = "",
    val services: String = "",
)

/**
 * Turns the raw text of a business card into structured fields using fast heuristics
 * (no network, runs in a few milliseconds).
 */
object CardParser {

    private val EMAIL = Regex("""[A-Za-z0-9._%+\-]+\s?@\s?[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)*\.[A-Za-z]{2,}""")

    private val URL = Regex(
        """(?i)\b((?:https?://)?(?:www\.)?[a-z0-9][a-z0-9\-]*(?:\.[a-z0-9\-]+)*\.(?:[a-z]{2,24})(?:/[^\s,;]*)?)"""
    )

    // Digits with the usual separators; at least 7 digits overall (checked after matching).
    private val PHONE = Regex("""(?:\+|00)?\(?\d[\d\s().\-/]{5,}\d""")

    private val COMMON_TLDS = setOf(
        "com", "net", "org", "io", "co", "biz", "info", "me", "app", "dev", "tech", "ai", "uk", "us",
        "ca", "au", "de", "fr", "it", "es", "nl", "ch", "in", "sg", "hk", "cn", "jp", "ae", "sa", "qa",
        "kw", "bh", "om", "eg", "jo", "lb", "ma", "tr", "za", "ng", "ke", "eu", "global", "group",
        "agency", "studio", "online", "site", "store", "pro", "consulting", "solutions", "media",
    )

    private val FREE_MAIL = setOf(
        "gmail", "yahoo", "hotmail", "outlook", "live", "icloud", "aol", "proton", "protonmail", "gmx", "mail", "yandex",
    )

    private val TITLE_WORDS = listOf(
        "ceo", "cto", "cfo", "coo", "cmo", "cio", "vp", "svp", "evp", "md", "founder", "co-founder", "cofounder",
        "owner", "president", "chairman", "chairwoman", "director", "manager", "head", "lead", "chief", "officer",
        "executive", "engineer", "developer", "designer", "architect", "consultant", "advisor", "adviser",
        "analyst", "specialist", "coordinator", "supervisor", "partner", "associate", "assistant", "accountant",
        "representative", "agent", "broker", "sales", "marketing", "account", "business development", "hr",
        "recruiter", "attorney", "lawyer", "counsel", "doctor", "dr.", "professor", "scientist", "technician",
        "administrator", "secretary", "intern", "trainer", "photographer", "producer", "editor", "strategist",
        "planner", "buyer", "realtor", "surveyor", "pharmacist", "nurse", "dentist", "general", "senior",
        "principal", "managing",
    )

    private val COMPANY_WORDS = listOf(
        "llc", "l.l.c", "ltd", "limited", "inc", "corp", "corporation", "company", "co.", "group", "holding",
        "holdings", "gmbh", "ag", "s.a.", "plc", "pvt", "fze", "fzco", "fz-llc", "fzllc", "dmcc", "est.",
        "establishment", "trading", "solutions", "technologies", "technology", "systems", "services",
        "consulting", "consultants", "partners", "enterprises", "industries", "international", "global",
        "studio", "studios", "agency", "labs", "bank", "university", "hospital", "clinic", "media", "realty",
        "properties", "contracting", "logistics",
    )

    private val ADDRESS_WORDS = listOf(
        "street", "st.", "road", "rd.", "rd ", "avenue", "ave", "blvd", "boulevard", "lane", "drive", "building",
        "bldg", "tower", "floor", "flr", "suite", "office no", "office #", "unit", "p.o", "po box", "p.o.box",
        "box ", "zip", "district", "plaza", "center", "centre", "city", "dubai", "abu dhabi", "sharjah", "riyadh",
        "jeddah", "doha", "kuwait", "cairo", "manama", "muscat", "amman", "beirut", "london", "new york",
        "uae", "u.a.e", "united arab emirates", "saudi", "ksa", "qatar", "egypt", "usa", "united kingdom",
    )

    private val PHONE_LABELS = linkedMapOf(
        "whatsapp" to "WhatsApp", "mobile" to "Mobile", "mob" to "Mobile", "cell" to "Mobile", "gsm" to "Mobile",
        "m" to "Mobile", "fax" to "Fax", "f" to "Fax", "direct" to "Direct", "dir" to "Direct", "d" to "Direct",
        "office" to "Office", "off" to "Office", "o" to "Office", "tel" to "Phone", "phone" to "Phone",
        "ph" to "Phone", "t" to "Phone", "p" to "Phone", "home" to "Home", "h" to "Home",
    )

    fun parse(lines: List<OcrLine>): ParsedCard {
        val clean = lines.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
        val consumed = BooleanArray(clean.size)

        // --- Emails ---------------------------------------------------------------
        val emails = linkedSetOf<String>()
        clean.forEachIndexed { i, line ->
            EMAIL.findAll(line.text).forEach { m ->
                emails += m.value.replace(" ", "").trimEnd('.').lowercase()
                if (m.value.length >= line.text.length * 0.5) consumed[i] = true
            }
        }

        // --- Websites -------------------------------------------------------------
        val websites = linkedSetOf<String>()
        clean.forEachIndexed { i, line ->
            val textWithoutEmails = EMAIL.replace(line.text, " ")
            URL.findAll(textWithoutEmails).forEach { m ->
                val url = m.value.trimEnd('.', ',', '/')
                if (looksLikeWebsite(url)) {
                    websites += url.lowercase()
                    if (url.length >= line.text.length * 0.5) consumed[i] = true
                }
            }
        }

        // --- Phones ---------------------------------------------------------------
        val phones = mutableListOf<Phone>()
        clean.forEachIndexed { i, line ->
            if (EMAIL.containsMatchIn(line.text) && !line.text.any { it.isDigit() }) return@forEachIndexed
            val text = EMAIL.replace(line.text, " ")
            var digitsInLine = 0
            for (m in PHONE.findAll(text)) {
                val digits = m.value.count { it.isDigit() }
                if (digits !in 7..15) continue
                if (looksLikeDateOrPostal(m.value)) continue
                val number = normalizePhone(m.value)
                if (phones.none { digitsOnly(it.number) == digitsOnly(number) } && phones.size < CardEntity.MAX_PHONES) {
                    phones += Phone(labelFor(text, m.range.first), number)
                }
                digitsInLine += digits
            }
            val totalDigits = line.text.count { it.isDigit() }
            if (digitsInLine > 0 && digitsInLine >= totalDigits * 0.7 &&
                line.text.count { it.isLetter() } <= 14
            ) consumed[i] = true
        }

        // --- Services ("Freight • Customs • Warehousing", "Services: ...") ----------------
        val serviceLines = clean.indices.filter { !consumed[it] && isServices(clean[it].text) }
        serviceLines.forEach { consumed[it] = true }
        val services = serviceLines.joinToString("; ") { cleanServices(clean[it].text) }

        // --- Remaining lines: title, company, address, name -------------------------
        val candidates = clean.indices.filter { !consumed[it] }

        val titleIdx = candidates.firstOrNull { isTitle(clean[it].text) }
        val companyByKeyword = candidates.firstOrNull { it != titleIdx && isCompany(clean[it].text) }

        val addressIdx = candidates.filter { it != titleIdx && it != companyByKeyword && isAddress(clean[it].text) }
        val address = addressIdx.joinToString(", ") { clean[it].text }

        val used = buildSet {
            titleIdx?.let { add(it) }; companyByKeyword?.let { add(it) }; addAll(addressIdx)
        }
        val nameIdx = pickName(clean, candidates.filter { it !in used }, titleIdx, emails)

        var company = companyByKeyword?.let { clean[it].text } ?: ""
        if (company.isEmpty()) {
            company = guessCompanyFromDomain(clean, candidates.filter { it !in used && it != nameIdx }, emails, websites)
        }

        return ParsedCard(
            name = nameIdx?.let { toNiceCase(clean[it].text) } ?: "",
            title = titleIdx?.let { clean[it].text } ?: "",
            company = company,
            phones = phones,
            emails = emails.toList(),
            websites = websites.toList(),
            address = address,
            services = services,
        )
    }

    fun parse(text: String): ParsedCard = parse(text.lines().map { OcrLine(it) })

    // ---------------------------------------------------------------------------------

    private fun looksLikeWebsite(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.startsWith("http") || lower.startsWith("www.")) return true
        val host = lower.substringBefore('/')
        val tld = host.substringAfterLast('.')
        if (host.count { it == '.' } < 1 || tld.any { it.isDigit() }) return false
        return tld in COMMON_TLDS && host.length > 4
    }

    private fun looksLikeDateOrPostal(s: String): Boolean =
        Regex("""^\d{1,2}[./\-]\d{1,2}[./\-]\d{2,4}$""").matches(s.trim())

    private fun digitsOnly(s: String) = s.filter { it.isDigit() }

    private fun normalizePhone(raw: String): String {
        var s = raw.trim().replace(Regex("""\s+"""), " ")
        if (s.startsWith("00")) s = "+" + s.removePrefix("00")
        return s.trim('-', '.', '/', ' ')
    }

    private fun labelFor(line: String, matchStart: Int): String {
        val prefix = line.substring(0, matchStart).lowercase()
        val words = Regex("""[a-z]+""").findAll(prefix).map { it.value }.toList()
        for (w in words.asReversed()) PHONE_LABELS[w]?.let { return it }
        return "Phone"
    }

    private fun containsWord(text: String, words: List<String>): Boolean {
        val lower = " " + text.lowercase() + " "
        return words.any { w ->
            if (w.any { !it.isLetter() }) lower.contains(w)
            else Regex("""(?<![a-z])${Regex.escape(w)}(?![a-z])""").containsMatchIn(lower)
        }
    }

    private fun isTitle(text: String): Boolean =
        text.length <= 60 && text.count { it.isDigit() } <= 1 && containsWord(text, TITLE_WORDS)

    private fun isCompany(text: String): Boolean = text.length <= 60 && containsWord(text, COMPANY_WORDS)

    private fun isAddress(text: String): Boolean {
        if (containsWord(text, ADDRESS_WORDS)) return true
        // "123 Something ..." style lines.
        return Regex("""^\d{1,5}[,\s]+[A-Za-z]""").containsMatchIn(text) && text.length > 10
    }

    private val SERVICE_PREFIX = Regex(
        """(?i)^(our\s+)?(services|products|specialists?\s+in|specializ(ing|ed)\s+in|specialis(ing|ed)\s+in|we\s+offer|expertise|solutions)\b\s*:?\s*"""
    )
    private val SERVICE_SEPARATORS = Regex("""\s*[•·|▪►◆●]\s*""")

    private fun isServices(text: String): Boolean {
        if (text.contains('@') || text.count { it.isDigit() } > 2) return false
        if (SERVICE_PREFIX.containsMatchIn(text)) return true
        if (isTitle(text)) return false // "CEO | Founder" is a job title, not services
        // Two or more items separated by bullets/pipes.
        if (text.split(SERVICE_SEPARATORS).count { it.isNotBlank() } >= 2) return true
        // "Freight, Customs, Warehousing" — 3+ short comma-separated items that aren't an address.
        val parts = text.split(',').map { it.trim() }
        return parts.size >= 3 && parts.all { it.isNotEmpty() && it.split(' ').size <= 4 } && !isAddress(text)
    }

    private fun cleanServices(text: String): String =
        text.replace(SERVICE_PREFIX, "").split(SERVICE_SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString(", ")

    private fun isNameLike(text: String): Boolean {
        val words = text.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.size !in 1..5) return false
        if (text.any { it.isDigit() } || text.contains('@')) return false
        val letters = text.count { it.isLetter() }
        if (letters < 3 || letters < text.length * 0.7) return false
        return true
    }

    private fun pickName(
        lines: List<OcrLine>, candidates: List<Int>, titleIdx: Int?, emails: Set<String>,
    ): Int? {
        val nameish = candidates.filter { isNameLike(lines[it].text) }
        if (nameish.isEmpty()) return null
        val maxHeight = lines.maxOfOrNull { it.height } ?: 0
        val localParts = emails.map { it.substringBefore('@') }

        return nameish.maxByOrNull { i ->
            val text = lines[i].text
            val words = text.split(Regex("""\s+"""))
            var score = 0.0
            if (words.size in 2..3) score += 3
            if (words.all { w -> w.first().isUpperCase() }) score += 2
            // Name is usually right above (or below) the job title.
            if (titleIdx != null && (i == titleIdx - 1 || i == titleIdx + 1)) score += 3
            // john.smith@... or jsmith@... matches "John Smith".
            val lowerWords = words.map { it.lowercase().filter(Char::isLetter) }.filter { it.length > 1 }
            if (localParts.any { lp -> lowerWords.count { lp.contains(it) } >= 1 }) score += 4
            if (maxHeight > 0) score += 2.0 * lines[i].height / maxHeight
            score -= i * 0.1 // earlier lines slightly preferred
            score
        }
    }

    private fun guessCompanyFromDomain(
        lines: List<OcrLine>, candidates: List<Int>, emails: Set<String>, websites: Set<String>,
    ): String {
        val domain = (emails.map { it.substringAfter('@') } + websites.map {
            it.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')
        }).firstOrNull { it.substringBefore('.') !in FREE_MAIL } ?: return ""
        val stem = domain.substringBefore('.').lowercase()
        // Prefer a line on the card whose letters match the domain (e.g. "ACME Corp" for acme.com).
        candidates.firstOrNull { i ->
            val squashed = lines[i].text.lowercase().filter { it.isLetterOrDigit() }
            squashed.isNotEmpty() && (squashed.startsWith(stem) || stem.startsWith(squashed))
        }?.let { return lines[it].text }
        return stem.replaceFirstChar { it.uppercase() }
    }

    /** "JOHN SMITH" -> "John Smith"; leaves mixed case (e.g. "McDonald") alone. */
    private fun toNiceCase(text: String): String =
        if (text.any { it.isLowerCase() }) text
        else text.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}
