package com.maxility.cards.scan

import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Location
import com.maxility.cards.data.Phone
import com.maxility.cards.data.ranked

/**
 * One line read from the card. [height]: text height in pixels (bigger text = likely name/company); [left] / [top]:
 * its position in the upright photo (-1 when unknown); [width]: its width in pixels (0 when unknown);
 * [conf]: how sure the reader was (0–1; 1 when unknown).
 */
data class OcrLine(
    val text: String, val height: Int = 0, val left: Int = -1, val top: Int = -1,
    val conf: Float = 1f, val width: Int = 0,
) {
    /**
     * Writing the phone can't read (Arabic, Korean, a script font) comes out as letters the reader is unsure of.
     * Such a line never becomes a name, title, company or address (owner 7 Dec: unreadable writing must not
     * break the card). Lines with a digit, "@" or "." are still used for numbers, emails and websites.
     */
    val unsure: Boolean get() = conf < UNSURE && text.none { it.isDigit() || it == '@' || it == '.' }

    companion object { const val UNSURE = 0.45f }
}

data class ParsedCard(
    val name: String = "",
    val title: String = "",
    val company: String = "",
    val phones: List<Phone> = emptyList(),
    val emails: List<String> = emptyList(),
    val websites: List<String> = emptyList(),
    val address: String = "",
    val services: String = "",
    /** Social profile links (full URLs, or "@handle" when the platform isn't known). */
    val social: List<String> = emptyList(),
    /** Text that didn't fit any field. */
    val otherInfo: String = "",
    /** Values for the user's custom fields, by field name. */
    val custom: Map<String, String> = emptyMap(),
    /** The company's sites when the card lists several (each with its address and numbers). */
    val locations: List<Location> = emptyList(),
    /** Fields that were corrected or look doubtful ("emails", "phones", …): shown to check after the scan. */
    val doubtful: Set<String> = emptySet(),
    /** "A subsidiary of / Division of X" read on the card. */
    val group: String = "",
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
        // German
        "geschäftsführer", "geschäftsführerin", "inhaber", "inhaberin", "direktor", "direktorin", "prokurist",
        "vorstand", "leiter", "leiterin", "vertrieb", "berater", "beraterin", "ingenieur", "ingenieurin", "referent",
        "referentin", "sachbearbeiter", "sachbearbeiterin", "assistentin", "gründer", "gründerin",
        // Spanish
        "director", "directora", "gerente", "jefe", "jefa", "ingeniero", "ingeniera", "asesor", "asesora",
        "consultor", "consultora", "ventas", "presidente", "presidenta", "fundador", "fundadora", "socio", "socia",
        "responsable", "coordinador", "coordinadora", "comercial", "ejecutivo", "ejecutiva", "abogado", "abogada",
        // French
        "directeur", "directrice", "gérant", "gérante", "ingénieur", "conseiller", "conseillère", "fondateur",
        "fondatrice", "président", "présidente", "chef", "chargé", "chargée", "commerciale", "avocat", "avocate",
        "associé", "associée",
        // Portuguese
        "diretor", "diretora", "engenheiro", "engenheira", "vendas", "sócio", "sócia", "coordenador",
        "coordenadora", "assessor", "assessora", "advogado", "advogada", "executivo",
        // Italian
        "direttore", "direttrice", "amministratore", "amministratrice", "ingegnere", "consulente", "fondatore",
        "fondatrice", "titolare", "avvocato", "commerciale", "delegato", "responsabile", "acquisti", "vendite",
    )

    /** German job titles are often compounds ("Vertriebsleiter", "Marketingberaterin"). */
    private val TITLE_SUFFIXES = listOf(
        "leiter", "leiterin", "berater", "beraterin", "führer", "führerin", "manager", "managerin",
        "ingenieur", "ingenieurin", "referent", "referentin", "direktor", "direktorin",
    )

    private val COMPANY_WORDS = listOf(
        "llc", "l.l.c", "ltd", "limited", "inc", "corp", "corporation", "company", "co.", "group", "holding",
        "holdings", "gmbh", "ag", "s.a.", "plc", "pvt", "fze", "fzco", "fz-llc", "fzllc", "dmcc", "est.",
        "establishment", "trading", "solutions", "technologies", "technology", "systems", "services",
        "consulting", "consultants", "partners", "enterprises", "industries", "international", "global",
        "studio", "studios", "agency", "labs", "bank", "university", "hospital", "clinic", "media", "realty",
        "properties", "contracting", "logistics", "steel", "structures", "events", "cosmetics", "cosmétiques",
        "a.ş.", "a.s.", "tekstil", "textiles",
        // International company forms
        "kg", "ohg", "ug", "e.k.", "e.v.", "mbh", "gbr", "sarl", "s.a.r.l.", "sas", "s.a.s.", "srl", "s.r.l.",
        "spa", "s.p.a.", "s.l.", "s.l.u.", "lda", "ltda", "b.v.", "bv", "n.v.", "a/s", "oy", "s.c.",
        "gruppe", "grupo", "groupe", "gruppo", "empresa", "société", "società", "sociedad", "compañía", "companhia",
        "unternehmen", "soluciones", "soluções", "consultoría", "consultoria", "technologies", "tecnología",
        "tecnologia", "logística", "logistica", "logistique",
    )

    private val ADDRESS_WORDS = listOf(
        "street", "st.", "road", "rd.", "rd ", "avenue", "ave", "blvd", "boulevard", "lane", "drive", "building",
        "bldg", "tower", "floor", "flr", "suite", "office no", "office #", "unit", "p.o", "po box", "p.o.box",
        "box ", "zip", "district", "plaza", "center", "centre", "city", "dubai", "abu dhabi", "sharjah", "riyadh",
        "ajman", "umm al quwain", "umm al qaiwain", "ras al khaimah", "fujairah", "al ain", "jebel ali", "deira",
        "bur dubai", "musaffah", "khor fakkan", "kalba", "dammam", "khobar", "makkah", "medina", "salalah",
        "jeddah", "doha", "kuwait", "cairo", "manama", "muscat", "amman", "beirut", "london", "new york",
        "uae", "u.a.e", "united arab emirates", "saudi", "ksa", "qatar", "egypt", "usa", "united kingdom",
        // German
        "straße", "strasse", "str.", "platz", "allee", "gasse", "weg ", "ring ", "postfach", "etage", "stock",
        "deutschland", "österreich", "schweiz",
        // Spanish
        "calle", "c/", "avenida", "avda", "plaza", "paseo", "piso", "planta", "carrer", "españa", "méxico",
        // French
        "rue", "avenue", "boulevard", "bd ", "place", "chemin", "cedex", "étage", "bp ", "france", "belgique",
        // Portuguese
        "rua", "travessa", "largo", "praça", "andar", "sala", "portugal", "brasil",
        // Italian
        "via ", "viale", "piazza", "corso", "piano", "cap ", "italia",
    )

    private val PHONE_LABELS = linkedMapOf(
        "whatsapp" to "WhatsApp", "mobile" to "Mobile", "mob" to "Mobile", "cell" to "Mobile", "gsm" to "Mobile",
        "m" to "Mobile", "fax" to "Fax", "f" to "Fax", "direct" to "Direct", "dir" to "Direct", "d" to "Direct",
        "office" to "Office", "off" to "Office", "o" to "Office", "tel" to "Phone", "phone" to "Phone",
        "ph" to "Phone", "t" to "Office", "p" to "Phone", "home" to "Home", "h" to "Home",
        // Other languages
        "mobil" to "Mobile", "handy" to "Mobile", "móvil" to "Mobile", "movil" to "Mobile", "cel" to "Mobile",
        "celular" to "Mobile", "portable" to "Mobile", "port" to "Mobile", "telemóvel" to "Mobile",
        "telemovel" to "Mobile", "cellulare" to "Mobile", "cell." to "Mobile",
        "telefon" to "Phone", "teléfono" to "Phone", "telefono" to "Phone", "telefone" to "Phone",
        "tél" to "Phone", "tél." to "Phone", "telf" to "Phone", "büro" to "Office", "bureau" to "Office",
        "oficina" to "Office", "toll" to "Toll-free", "tollfree" to "Toll-free", "freephone" to "Toll-free", "switchboard" to "Switchboard", "escritório" to "Office", "ufficio" to "Office", "durchwahl" to "Direct",
    )

    /** [customFields] are the names of the user's own fields; labelled lines ("Sister company: ABC") fill them. */
    fun parse(lines: List<OcrLine>, customFields: List<String> = emptyList(), region: String? = null): ParsedCard {
        val clean = lines.map { it.copy(text = cleanLine(it.text.trim())) }.filter { it.text.isNotEmpty() }
            .let { withoutBrandIcons(it) }
        val doubtful = mutableSetOf<String>()
        val consumed = BooleanArray(clean.size)

        // --- Custom fields: "Label: value" lines whose label matches one of the user's fields ---------
        val custom = linkedMapOf<String, String>()
        if (customFields.isNotEmpty()) clean.forEachIndexed { i, line ->
            val m = LABELLED.find(line.text) ?: return@forEachIndexed
            val field = customFields.firstOrNull { labelMatches(m.groupValues[1], it) } ?: return@forEachIndexed
            val value = m.groupValues[2].trim()
            if (value.isEmpty()) return@forEachIndexed
            custom[field] = listOfNotNull(custom[field], value).joinToString("; ")
            consumed[i] = true
        }

        // --- Social profiles ----------------------------------------------------------
        val social = linkedSetOf<String>()
        clean.forEachIndexed { i, line ->
            if (consumed[i]) return@forEachIndexed
            val found = findSocial(line.text)
            if (found.isNotEmpty()) {
                social += found
                // The whole line was social links/handles (plus maybe a label).
                val rest = SOCIAL_URL.replace(line.text, " ").replace(HANDLE, " ").replace(LINKEDIN_COMPANY, " ")
                    .replace(LINKEDIN_SHORT, " ").replace(BARE_HANDLE) { m -> if ("@" + m.value in found) " " else m.value }
                    .replace(SOCIAL_LABEL_WORDS, " ").filter { it.isLetterOrDigit() }
                if (rest.length <= 3) consumed[i] = true
            }
        }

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
            val textWithoutEmails = SOCIAL_URL.replace(EMAIL.replace(line.text, " "), " ")
            URL.findAll(textWithoutEmails).forEach { m ->
                val url = m.value.trimEnd('.', ',', '/')
                if (looksLikeWebsite(url)) {
                    websites += url.lowercase()
                    if (url.length >= line.text.length * 0.5) consumed[i] = true
                }
            }
        }

        // --- Several sites (factory, showroom, branch…), each with its own address and numbers ---------
        val (locations, locationLines) = findLocations(clean, consumed)
        locationLines.forEach { consumed[it] = true }

        // --- Phones ---------------------------------------------------------------
        val phones = mutableListOf<Phone>()
        clean.forEachIndexed { i, line ->
            if (i in locationLines) return@forEachIndexed
            if (EMAIL.containsMatchIn(line.text) && !line.text.any { it.isDigit() }) return@forEachIndexed
            val text = EMAIL.replace(line.text, " ")
            var digitsInLine = 0
            for (m in PHONE.findAll(text)) {
                val digits = m.value.count { it.isDigit() }
                if (digits !in 7..15) continue
                if (looksLikeDateOrPostal(m.value)) continue
                val labelled = Regex("""\p{L}+""").findAll(text.substring(0, m.range.first).lowercase()).any { it.value in PHONE_LABELS }
                if (!plausiblePhone(normalizePhone(m.value), region, labelled)) { doubtful += "phones"; continue }
                val label = labelFor(text, m.range.first)
                for (number in expandRange(normalizePhone(m.value))) {
                    if (phones.none { digitsOnly(it.number) == digitsOnly(number) }) phones += Phone(label, number)
                }
                digitsInLine += digits
            }
            val totalDigits = line.text.count { it.isDigit() }
            if (digitsInLine > 0 && digitsInLine >= totalDigits * 0.7 &&
                line.text.count { it.isLetter() } <= 14
            ) consumed[i] = true
        }

        // --- Country lists ("UAE | KSA | QATAR | OMAN"): where the company works, not part of the address --------
        val countries = linkedSetOf<String>()
        clean.indices.filter { !consumed[it] }.forEach { i ->
            val found = countriesIn(clean[i].text)
            if (found.isNotEmpty()) { countries += found; consumed[i] = true }
        }

        // --- Services ("Freight • Customs • Warehousing", "Services: ...") ----------------
        val serviceLines = clean.indices.filter { !consumed[it] && isServices(clean[it].text) }
        serviceLines.forEach { consumed[it] = true }
        val services = serviceLines.joinToString("; ") { cleanServices(clean[it].text) }

        // --- The brand word, repeated on the card -------------------------------------
        // A word that comes back in the email / website ("sanaartsuae", "sanaartsuae@gmail.com",
        // "www.sana-arts.com") is the brand: a line that is only that word is its social handle (icon in
        // front), never the person's name (owner 5 Dec).
        val stems = brandStems(emails, websites)
        if (stems.isNotEmpty()) clean.forEachIndexed { i, line ->
            if (consumed[i]) return@forEachIndexed
            val (label, token) = handleToken(line.text) ?: return@forEachIndexed
            val squashed = token.lowercase().filter { it.isLetterOrDigit() }
            if (stems.none { st -> squashed.startsWith(st) || (squashed.length >= 5 && st.startsWith(squashed)) }) return@forEachIndexed
            social += label?.let { SOCIAL_LABELS[it.lowercase()] + token } ?: "@$token"
            consumed[i] = true
        }

        // --- Remaining lines: title, company, address, name -------------------------
        // Unreadable writing (see OcrLine.unsure) is left out of every text field; it stays in the raw text.
        // On a card in two languages (Chinese + English), the English lines fill the fields and the Chinese
        // ones go to Other info; a Chinese-only card uses its Chinese lines.
        val readable = clean.indices.filter { !consumed[it] && !clean[it].unsure }
        val latin = readable.filter { HAN_CHAR.findAll(clean[it].text).count() < 2 }
        val hanOnly = readable.filter { it !in latin }
        val bilingual = latin.any { isNameLike(clean[it].text) } && hanOnly.isNotEmpty()
        val candidates = if (bilingual) latin else readable

        val titleIdx = candidates.firstOrNull { isTitle(clean[it].text) }
        // Not an address line that happens to hold a company word ("Dubai Media City, Building 7").
        val companyByKeyword = candidates.firstOrNull { i ->
            val t = clean[i].text
            i != titleIdx && isCompany(t) && !(isAddress(t) && t.any { it.isDigit() })
        }

        val addressIdx = candidates.filter { it != titleIdx && it != companyByKeyword && isAddress(clean[it].text) }.toMutableList()
        // Lines with a number right next to an address line ("Dubai Investment Park 2, Community 597") belong to it.
        var grew = true
        while (grew && addressIdx.isNotEmpty()) {
            grew = false
            for (i in candidates) {
                if (i in addressIdx || i == titleIdx || i == companyByKeyword) continue
                val t = clean[i].text
                if ((i - 1 in addressIdx || i + 1 in addressIdx) && t.any { it.isDigit() } && t.count { it.isLetter() } >= 4 &&
                    !isTitle(t) && !EMAIL.containsMatchIn(t)
                ) { addressIdx += i; grew = true }
            }
        }
        addressIdx.sort()
        val address = addressIdx.joinToString(", ") { withoutCountryTail(clean[it].text) }

        val used = buildSet {
            titleIdx?.let { add(it) }; companyByKeyword?.let { add(it) }; addAll(addressIdx)
        }
        val nameIdx = pickName(clean, candidates.filter { it !in used }, titleIdx, emails)

        var company = companyByKeyword?.let { clean[it].text } ?: ""
        var companyIdx = companyByKeyword
        if (company.isEmpty()) {
            val (guess, idx) = guessCompanyFromDomain(clean, candidates.filter { it !in used && it != nameIdx }, emails, websites)
            company = guess; companyIdx = idx
        }

        // --- Everything left over goes to "Other info", so nothing on the card is lost ------------
        val otherInfo = (candidates.filter { it !in used && it != nameIdx && it != companyIdx } + (if (bilingual) hanOnly else emptyList()))
            .sorted()
            .map { clean[it].text }
            .filter { t -> t.count { it.isLetterOrDigit() } >= 3 || HAN_CHAR.findAll(t).count() >= 2 }
            .let { if (countries.isEmpty()) it else it + ("Countries: " + countries.joinToString(", ")) }
            .joinToString("\n")

        val (checkedEmails, emailFixed) = crossCheckEmails(emails.toList(), websites.toList())
        if (emailFixed) doubtful += "emails"
        // "A subsidiary of X", "Division of X", "Member of X Group" → the group.
        val group = clean.firstNotNullOfOrNull { l -> GROUP_LINE.find(l.text)?.groupValues?.get(2)?.trim()?.trimEnd('.', ',') }.orEmpty()
        return ParsedCard(
            doubtful = doubtful,
            group = group,
            name = nameIdx?.let { arabicAl(toNiceCase(joinNameLines(clean, nameIdx, candidates.filter { it !in used && it != companyIdx }))) } ?: "",
            title = titleIdx?.let { clean[it].text } ?: "",
            company = withoutLogoLetter(company),
            phones = phones.ranked(),
            emails = checkedEmails.map { zeroAsO(it, nameIdx?.let { clean[it].text }.orEmpty()) },
            websites = dropFragments(websites.toList(), checkedEmails),
            address = address.ifEmpty { locations.firstOrNull()?.address.orEmpty() },
            services = services,
            social = social.toList(),
            otherInfo = otherInfo,
            custom = custom,
            locations = locations,
        )
    }

    /** Words that start a site block: "Plastics Factory", "Showroom - Office", "Head Office", "Branch"… */
    private val SITE_WORDS = listOf(
        "factory", "plant", "showroom", "show room", "office", "head office", "branch", "warehouse", "workshop",
        "headquarters", "hq", "store", "shop", "outlet", "depot", "studio", "mill", "works", "site", "unit",
        "fabrik", "werk", "lager", "filiale", "niederlassung", "zentrale", "ausstellung", "werkstatt",
        "usine", "entrepôt", "entrepot", "agence", "succursale", "siège", "siege", "magasin", "atelier",
        "fábrica", "fabrica", "planta", "almacén", "almacen", "sucursal", "sede", "tienda", "taller", "oficina",
        "stabilimento", "magazzino", "negozio", "ufficio", "armazém", "armazem", "filial", "loja", "escritório",
        "fabrika", "depo", "şube", "sube", "ofis", "mağaza", "fabriek", "magazijn", "vestiging", "kantoor",
    )
    private val SITE_SPLIT = Regex("""\s*[|│¦┃]\s*""")
    private val INLINE_ADDRESS = Regex("""^([^:]{3,40}):\s*(.+)$""")

    /** A line that names a site, e.g. "DUBAI | Plastics Factory" or "Showroom - Office". */
    private fun isSiteHeading(text: String): Boolean {
        if (text.length > 60 || text.count { it.isDigit() } > 3) return false
        if (EMAIL.containsMatchIn(text) || URL.containsMatchIn(text)) return false
        if (isTitle(text)) return false // "Office Manager", "Branch Director"
        return containsWord(text, SITE_WORDS)
    }

    /** A city written on its own, in capitals: "DUBAI", "ABU DHABI". */
    private fun isCityLine(text: String): Boolean =
        text.length in 3..25 && text.none { it.isDigit() } && text.any { it.isLetter() } &&
            text.filter { it.isLetter() }.all { it.isUpperCase() } && !containsWord(text, SITE_WORDS)

    /**
     * Groups the card into sites when it lists two or more: a block starts at a site heading (with the city
     * in capitals before it, on the same line before "|" or on the line above) and collects the address
     * line(s) and the numbers that follow, until the next heading. Returns nothing for ordinary cards.
     */
    private fun findLocations(lines: List<OcrLine>, consumed: BooleanArray): Pair<List<Location>, Set<Int>> {
        val headings = lines.indices.filter { !consumed[it] && isSiteHeading(lines[it].text) }
        if (headings.size < 2) return emptyList<Location>() to emptySet()
        val result = mutableListOf<Location>()
        val used = mutableSetOf<Int>()
        headings.forEachIndexed { n, h ->
            val parts = SITE_SPLIT.split(lines[h].text).map { it.trim() }.filter { it.isNotEmpty() }
            var city = parts.firstOrNull { isCityLine(it) }
            var site = parts.filter { it != city }.joinToString(" ").ifEmpty { lines[h].text.trim() }
            // "Head Office: Business Bay, Dubai": the address can follow on the same line.
            var inlineAddress = ""
            INLINE_ADDRESS.find(site)?.let { m ->
                if (containsWord(m.groupValues[1], SITE_WORDS) && m.groupValues[2].count { it.isDigit() } < 7) {
                    site = m.groupValues[1].trim(); inlineAddress = m.groupValues[2].trim()
                }
            }
            val blockUsed = mutableSetOf(h)
            if (city == null && h > 0 && h - 1 !in used && !consumed[h - 1] && isCityLine(lines[h - 1].text)) {
                city = lines[h - 1].text.trim(); blockUsed += h - 1
            }
            val end = headings.getOrNull(n + 1)?.let { next ->
                if (next > 0 && isCityLine(lines[next - 1].text)) next - 1 else next
            } ?: lines.size
            val address = mutableListOf<String>().apply { if (inlineAddress.isNotEmpty()) add(inlineAddress) }
            val phones = mutableListOf<Phone>()
            for (i in h + 1 until minOf(end, h + 7)) {
                if (consumed[i]) continue
                val text = lines[i].text
                val found = PHONE.findAll(text).filter { m -> m.value.count { it.isDigit() } in 7..15 && !looksLikeDateOrPostal(m.value) }.toList()
                if (found.isNotEmpty()) {
                    found.forEach { m ->
                        val number = normalizePhone(m.value)
                        if (phones.none { digitsOnly(it.number) == digitsOnly(number) }) phones += Phone(labelFor(text, m.range.first), number)
                    }
                    blockUsed += i
                } else if (text.count { it.isLetterOrDigit() } >= 3) {
                    address += text.trim(); blockUsed += i
                }
            }
            val name = if (city != null) "${toNiceCase(site)} (${toNiceCase(city)})" else toNiceCase(site)
            result += Location(name, address.joinToString(", "), phones)
            used += blockUsed
        }
        // Real sites have an address or a number; otherwise it was just a title like "Sales Office Manager".
        if (result.count { it.address.isNotBlank() || it.phones.isNotEmpty() } < 2) return emptyList<Location>() to emptySet()
        return result to used
    }


    fun parse(text: String, customFields: List<String> = emptyList(), region: String? = null): ParsedCard =
        parse(text.lines().map { OcrLine(it) }, customFields, region)

    private val GROUP_LINE = Regex("""(?i)\b(a\s+subsidiary\s+of|subsidiary\s+of|a\s+division\s+of|division\s+of|a\s+member\s+of|member\s+of|part\s+of|a\s+company\s+of|ein\s+unternehmen\s+der|filiale\s+de)\s+(.{3,60})""")

    // ---------- reading fixes (look-alike characters, cross-checks) ----------

    /** Common words on cards; a word that differs only by i / l / 1 / I (or o / 0) is corrected to these. */
    private val CARD_WORDS = listOf(
        "Division", "Group", "International", "Trading", "Limited", "Industries", "Industrial", "Holding", "Holdings",
        "Company", "Corporation", "Solutions", "Services", "Logistics", "Engineering", "Consulting", "Director",
        "Manager", "Executive", "Officer", "Sales", "Marketing", "Business", "Development", "Retail", "Travel",
        "Commercial", "Technical", "Building", "Office", "Mobile", "Email", "Website", "Middle", "East", "Africa",
        "Dubai", "Sharjah", "Abu", "Dhabi", "Riyadh", "Jeddah", "Doha", "Kuwait", "Bahrain", "Muscat", "Cairo",
        "Limited", "Global", "Digital", "Media", "Design", "Supply", "Chain", "Import", "Export", "Distribution",
        "Hospital", "Clinic", "Medical", "Pharma", "Chemicals", "Plastics", "Steel", "Electric", "Electrical",
        "Information", "Technology", "Systems", "Network", "Finance", "Investment", "Capital", "Partner",
        "President", "Vice", "Chief", "Head", "Senior", "Assistant", "Specialist", "Coordinator", "Representative",
        "Abteilung", "Leiter", "Geschäftsführer", "Vertrieb", "Directeur", "Commercial", "Gerente", "Director",
    ).associateBy { it.lowercase() }

    private val LOOKALIKE = mapOf('l' to 'i', '1' to 'i', 'I' to 'i', '|' to 'i', 'i' to 'l', '0' to 'o', '5' to 's', '8' to 'b')

    /** "Dlvision" → "Division", "Grоup" etc.: only when swapping look-alike letters gives a known word. */
    internal fun fixWord(word: String): String {
        if (word.length < 4 || CARD_WORDS.containsKey(word.lowercase())) return word
        val lower = word.lowercase()
        val positions = lower.indices.filter { lower[it] in LOOKALIKE.keys || word[it] in LOOKALIKE.keys }
        if (positions.isEmpty() || positions.size > 3) return word
        for (mask in 1 until (1 shl positions.size)) {
            val chars = lower.toCharArray()
            positions.forEachIndexed { b, p -> if (mask and (1 shl b) != 0) chars[p] = LOOKALIKE[word[p]] ?: LOOKALIKE[lower[p]] ?: chars[p] }
            CARD_WORDS[String(chars)]?.let { known ->
                // Keep the card's capitalisation style (ALL CAPS stays ALL CAPS).
                return if (word.all { !it.isLetter() || it.isUpperCase() }) known.uppercase() else known
            }
        }
        return word
    }

    private val WORD = Regex("""[\p{L}0-9|]+""")

    /** Letters that label a line ("T +971…", "M: …", "E: …", "W: …"), so they are never taken for an icon. */
    private val LABEL_LETTERS = setOf('t', 'm', 'f', 'd', 'o', 'p', 'h', 'e', 'w')
    private val HAN_CHAR = Regex("""\p{IsHan}""")

    /** "w w w . s a n d h i l l . c o m" (letters printed with spaces between them) → "www.sandhill.com". */
    private fun joinSpacedLetters(text: String): String {
        val parts = text.trim().split(Regex("""\s+"""))
        if (parts.size < 8 || parts.count { it.length == 1 } < parts.size * 0.85) return text
        return parts.joinToString("")
    }

    /**
     * The small icons in front of contact lines (phone, envelope, globe, pin, Instagram…) are read as a stray letter
     * or symbol ("Q www…", "© +971…", "团/company/…"), and a different one on each shot. They are removed here so
     * every shot reads the same. Labels such as "T", "M", "F" and ordinary words ("A subsidiary of") stay.
     */
    private fun withoutIcons(text: String): String {
        var t = text.trim()
        // A single Han character glued in front of Latin text on a Latin line ("团/company/x").
        if (HAN_CHAR.findAll(t).count() == 1) t = t.replace(Regex("""(^|\s)\p{IsHan}(?=[/A-Za-z@])"""), "$1")
        // Symbols in front of the text ("© +971…", "• www…", "☎ 050…").
        t = t.replace(Regex("""^[^\p{L}\p{N}+(@/#\s]{1,2}\s*"""), "")
        // One stray letter before a number, an email, a website or a handle ("C +971…", "Q www…").
        val m = Regex("""^(\p{L})\s+(?=[+(\d]|www\.|https?://|[\w.%+-]+@|/|[a-z0-9]+[._][a-z0-9])""").find(t)
        if (m != null && m.groupValues[1].lowercase()[0] !in LABEL_LETTERS) t = t.substring(m.value.length)
        // A capital that isn't a word ("A", "I") or a label, before lowercase text: the pin icon ("Q al madar 3").
        val pin = Regex("""^([B-HJ-Z])\s+(?=[a-z])""").find(t)
        if (pin != null && pin.groupValues[1].lowercase()[0] !in LABEL_LETTERS) t = t.substring(pin.value.length)
        return t
    }

    /** "name@site,com" / "name@site . com" → "name@site.com" when the line has an "@" but no readable email. */
    private fun mendEmail(text: String): String {
        if (!text.contains('@') || EMAIL.containsMatchIn(text)) return text
        val mended = text.replace(Regex("""(@[A-Za-z0-9\-]+)\s*[,·]\s*([A-Za-z]{2,})"""), "$1.$2")
            .replace(Regex("""(@[A-Za-z0-9\-.]+?)\s+\.\s*([A-Za-z]{2,})"""), "$1.$2")
        return if (EMAIL.containsMatchIn(mended)) mended else text
    }

    /**
     * A website or email the reader split at its dot: "www.site. com", "name@site. io" (space after the dot) and
     * "site-name,fr" (comma for the dot) become "www.site.com", "name@site.io", "site-name.fr". Only before a
     * usual ending (com, io, fr…), so "Paris, France" stays as it is.
     */
    internal fun mendDomain(text: String): String =
        Regex("""([A-Za-z0-9-]{2,})(\.\s+|,)([a-z]{2,11})\b""").replace(text) { m ->
            if (m.groupValues[3] in COMMON_TLDS) "${m.groupValues[1]}.${m.groupValues[3]}" else m.value
        }

    /** Arabic-Indic and Persian digits → 0-9, icons in front removed, and look-alike fixes in ordinary words. */
    internal fun cleanLine(text: String): String {
        val converted = buildString { text.forEach { c -> append(when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); else -> c }) } }
        val digits = mendEmail(mendDomain(withoutIcons(joinSpacedLetters(converted))))
        if (EMAIL.containsMatchIn(digits) || URL.containsMatchIn(digits)) return digits
        return WORD.replace(digits) { m -> if (m.value.any { it.isLetter() } && m.value.count { it.isDigit() } <= 1) fixWord(m.value) else m.value }
    }

    /**
     * A number is kept only when it can be a real phone number (libphonenumber), for its country code or the
     * default country. Garbled lines (e.g. Arabic read by the Latin reader) don't turn into fake numbers.
     */
    private fun plausiblePhone(number: String, region: String?, labelled: Boolean): Boolean {
        if (region == null) return true
        if (number.count { it == '(' } != number.count { it == ')' }) return false
        val util = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
        val intl = number.trim().startsWith("+")
        val parsed = runCatching { util.parse(number, if (intl) "ZZ" else region) }.getOrNull() ?: return false
        return util.isValidNumber(parsed) || (intl && util.isPossibleNumber(parsed)) || labelled
    }

    /** What the card seems to show vs what was read, for one kind of field ("phones", "emails", "websites"). */
    data class CountCheck(val field: String, val seen: Int, val read: Int)

    /**
     * Count check for the review step: how many phone numbers, emails and websites the raw text seems to hold,
     * compared with how many were read ("The card shows 3 phone numbers, 2 were read"). Only shortfalls are returned.
     */
    fun countCheck(rawText: String, phones: List<String>, emails: List<String>, websites: List<String>): List<CountCheck> {
        val text = rawText.replace("--- Back ---", " ")
        val seenEmails = EMAIL.findAll(text).map { it.value.replace(" ", "").trimEnd('.').lowercase() }.toSet()
        val withoutEmails = EMAIL.replace(text, " ")
        val seenSites = URL.findAll(SOCIAL_URL.replace(withoutEmails, " ")).map { it.value.trimEnd('.', ',', '/').lowercase() }
            .filter { looksLikeWebsite(it) }.map { hostOf(it) }.toSet()
        val siteKeys = dropFragments(seenSites.toList(), seenEmails.toList()).toSet()
        val seenPhones = text.lines().flatMap { line ->
            PHONE.findAll(EMAIL.replace(line, " ")).map { it.value }
                .filter { it.count(Char::isDigit) in 7..15 && !looksLikeDateOrPostal(it) }
                .flatMap { expandRange(normalizePhone(it)) }
                .map { it.filter(Char::isDigit).takeLast(9) }
                .toList()
        }.toSet()
        val readPhones = phones.map { it.filter(Char::isDigit).takeLast(9) }.toSet()
        val readSites = websites.map { hostOf(it) }.toSet()
        return listOfNotNull(
            CountCheck("phones", seenPhones.size, readPhones.size).takeIf { seenPhones.count { it !in readPhones } > 0 && seenPhones.size > readPhones.size },
            CountCheck("emails", seenEmails.size, emails.size).takeIf { seenEmails.size > emails.size },
            CountCheck("websites", siteKeys.size, readSites.size).takeIf { siteKeys.size > readSites.size },
        )
    }

    /** Country names / codes, for lines like "UAE | KSA | QATAR | OMAN" (where the company works, not its address). */
    private val COUNTRIES = mapOf(
        "uae" to "UAE", "u.a.e" to "UAE", "u.a.e." to "UAE", "united arab emirates" to "UAE", "ksa" to "KSA",
        "saudi arabia" to "Saudi Arabia", "saudi" to "Saudi Arabia", "qatar" to "Qatar", "oman" to "Oman",
        "kuwait" to "Kuwait", "bahrain" to "Bahrain", "egypt" to "Egypt", "jordan" to "Jordan", "lebanon" to "Lebanon",
        "iraq" to "Iraq", "india" to "India", "pakistan" to "Pakistan", "uk" to "UK", "united kingdom" to "UK",
        "usa" to "USA", "us" to "USA", "germany" to "Germany", "france" to "France", "spain" to "Spain", "italy" to "Italy",
        "turkey" to "Turkey", "türkiye" to "Türkiye", "china" to "China", "hong kong" to "Hong Kong", "singapore" to "Singapore",
        "malaysia" to "Malaysia", "africa" to "Africa", "europe" to "Europe", "gcc" to "GCC", "mena" to "MENA", "asia" to "Asia",
        "morocco" to "Morocco", "algeria" to "Algeria", "tunisia" to "Tunisia", "kenya" to "Kenya", "nigeria" to "Nigeria",
        "netherlands" to "Netherlands", "belgium" to "Belgium", "switzerland" to "Switzerland", "austria" to "Austria",
    )
    private val LIST_SEPARATORS = Regex("""\s*[|│¦┃•·/,]\s*""")

    /** "UAE | KSA | QATAR | OMAN" → [UAE, KSA, Qatar, Oman]; empty when the line isn't just a list of countries. */
    internal fun countriesIn(text: String): List<String> {
        val parts = text.split(LIST_SEPARATORS).map { it.trim().trimEnd('.').lowercase() }.filter { it.isNotEmpty() }
        if (parts.size < 2) return emptyList()
        val names = parts.map { COUNTRIES[it] ?: return emptyList() }
        return names.distinct()
    }

    /** An address line with a country list glued on after "|": "P.O. Box 1, Dubai | UAE | KSA" keeps only the address. */
    private fun withoutCountryTail(text: String): String {
        val parts = text.split(Regex("""\s*[|│¦┃]\s*"""))
        if (parts.size < 3) return text
        for (cut in 1 until parts.size) {
            val tail = parts.drop(cut).joinToString(" | ")
            if (countriesIn(tail).isNotEmpty()) return parts.take(cut).joinToString(" | ").trim()
        }
        return text
    }

    /**
     * Drops a website that is only a piece of another website or email address on the card ("houseuae.com" read
     * from "www.greenhouseuae.com"): OCR often splits a long address, and the piece isn't a real site.
     */
    internal fun dropFragments(websites: List<String>, emails: List<String>): List<String> {
        val hosts = websites.map { hostOf(it) }
        val domains = emails.map { it.substringAfter('@').lowercase() }
        return websites.filterIndexed { i, _ ->
            val h = hosts[i]
            val longer = hosts.filterIndexed { j, _ -> j != i } + domains
            longer.none { o -> o != h && o.length > h.length && o.endsWith(h) && o[o.length - h.length - 1] != '.' }
        }
    }

    private fun hostOf(url: String) = url.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')

    /**
     * Email domain vs the website on the card: "se1@bahreinpipes.com" with "www.bahrainpipes.com" becomes
     * "se1@bahrainpipes.com". Returns the fixed emails and whether anything was changed (marked to check).
     */
    internal fun crossCheckEmails(emails: List<String>, websites: List<String>): Pair<List<String>, Boolean> {
        var changed = false
        val hosts = websites.map { hostOf(it) }.filter { it.contains('.') }
        val fixed = emails.map { e ->
            val at = e.indexOf('@'); if (at < 0) return@map e
            val domain = e.substring(at + 1)
            if (hosts.isEmpty() || domain in hosts) return@map e
            val near = hosts.firstOrNull { h -> kotlin.math.abs(h.length - domain.length) <= 1 && levenshtein(h, domain) in 1..2 }
            if (near != null) { changed = true; e.substring(0, at + 1) + near } else e
        }.distinct()
        return fixed to changed
    }


    // --- Social profiles ---------------------------------------------------------------

    private val SOCIAL_DOMAINS = mapOf(
        "instagram.com" to "instagram.com", "instagr.am" to "instagram.com",
        "linkedin.com" to "linkedin.com", "lnkd.in" to "lnkd.in",
        "facebook.com" to "facebook.com", "fb.com" to "facebook.com", "fb.me" to "facebook.com",
        "twitter.com" to "x.com", "x.com" to "x.com",
        "tiktok.com" to "tiktok.com", "youtube.com" to "youtube.com", "youtu.be" to "youtu.be",
        "t.me" to "t.me", "telegram.me" to "t.me", "snapchat.com" to "snapchat.com",
        "wa.me" to "wa.me", "threads.net" to "threads.net", "pinterest.com" to "pinterest.com",
        "behance.net" to "behance.net", "github.com" to "github.com",
    )
    private val SOCIAL_URL = Regex(
        """(?i)(?:https?://)?(?:www\.|[a-z]{2}\.|m\.)?(""" +
            SOCIAL_DOMAINS.keys.joinToString("|") { Regex.escape(it) } +
            """)(/[^\s,;]*)?"""
    )

    /** Platform words that may label a handle: "Instagram: @name", "IG name", "in/name". */
    private val SOCIAL_LABELS = linkedMapOf(
        "instagram" to "https://instagram.com/", "insta" to "https://instagram.com/", "ig" to "https://instagram.com/",
        "linkedin" to "https://linkedin.com/in/", "facebook" to "https://facebook.com/", "fb" to "https://facebook.com/",
        "twitter" to "https://x.com/", "x" to "https://x.com/", "tiktok" to "https://tiktok.com/@",
        "youtube" to "https://youtube.com/@", "yt" to "https://youtube.com/@", "telegram" to "https://t.me/",
        "snapchat" to "https://snapchat.com/add/", "snap" to "https://snapchat.com/add/",
        "threads" to "https://threads.net/@",
    )
    private val SOCIAL_LABEL_WORDS = Regex("""(?i)\b(""" + SOCIAL_LABELS.keys.joinToString("|") + """)\b""")
    private val LABELLED_HANDLE = Regex(
        """(?i)\b(""" + SOCIAL_LABELS.keys.joinToString("|") + """)\b(?:\s*[:：\-–|/]\s*@?|\s*@)([A-Za-z0-9_.]*[A-Za-z][A-Za-z0-9_.]*)"""
    )
    private val HANDLE = Regex("""(?<![\w.@])@([A-Za-z0-9_.]{2,40})\b""")
    private val LINKEDIN_SHORT = Regex("""(?i)(?<![\w/])in/([A-Za-z0-9_\-]{2,60})""")
    /** "/company/maxility", "in/company/maxility" (LinkedIn company page printed without the domain). */
    private val LINKEDIN_COMPANY = Regex("""(?i)(?<![\w.])(?:in)?/company/([A-Za-z0-9_\-]{2,60})""")
    /** A handle printed without "@" next to its icon: "maxility.mena", "maxility_mena". */
    private val BARE_HANDLE = Regex("""(?<![\w@/.])([a-z][a-z0-9]*(?:[._][a-z0-9]+)+)(?![\w@/])""")

    /** Handles without "@" on a line that is only handles / social links (e.g. a row of icons + names). */
    private fun bareHandles(text: String): List<String> {
        val tokens = text.trim().split(Regex("""\s+"""))
        val handles = tokens.filter { t -> BARE_HANDLE.matchEntire(t) != null && !looksLikeWebsite(t) }
        if (handles.isEmpty()) return emptyList()
        val others = tokens.filter { it !in handles }
        val allSocial = others.all { t -> LINKEDIN_COMPANY.containsMatchIn(t) || SOCIAL_URL.containsMatchIn(t) || HANDLE.containsMatchIn(t) || LINKEDIN_SHORT.containsMatchIn(t) }
        return if (allSocial && (handles.size >= 2 || others.isNotEmpty())) handles.map { "@$it" } else emptyList()
    }

    private fun findSocial(text: String): List<String> {
        val out = mutableListOf<String>()
        SOCIAL_URL.findAll(text).forEach { m ->
            val domain = SOCIAL_DOMAINS[m.groupValues[1].lowercase()] ?: return@forEach
            val path = m.groupValues[2].trimEnd('.', ',', '/')
            out += "https://$domain$path"
        }
        if (out.isNotEmpty()) return out
        if (EMAIL.containsMatchIn(text)) return out
        LINKEDIN_COMPANY.findAll(text).forEach { out += "https://linkedin.com/company/${it.groupValues[1]}" }
        if (out.isEmpty()) LINKEDIN_SHORT.find(text)?.let { out += "https://linkedin.com/in/${it.groupValues[1]}" }
        LABELLED_HANDLE.findAll(text).forEach { m ->
            val base = SOCIAL_LABELS[m.groupValues[1].lowercase()] ?: return@forEach
            out += base + m.groupValues[2].trimEnd('.')
        }
        if (out.none { it.startsWith("https://instagram") || it.startsWith("https://x.com") || it.startsWith("https://tiktok") }) HANDLE.findAll(text).forEach { out += "@" + it.groupValues[1].trimEnd('.') }
        out += bareHandles(text)
        return out.distinct()
    }

    // --- Custom field labels ------------------------------------------------------------

    private val LABELLED = Regex("""^([\p{L}][\p{L}\p{N} .'&/]{1,40}?)\s*[:：\-–—]\s*(.+)$""")

    /** Lowercase letters/digits, with simple English plurals made singular ("companies" → "company"). */
    private fun norm(s: String) = s.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).joinToString("") { singular(it) }

    private fun singular(w: String) = when {
        w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
        w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
        else -> w
    }

    /** "Sister Co." matches "Sister company"; small typos are tolerated. */
    internal fun labelMatches(label: String, field: String): Boolean {
        val a = norm(label); val b = norm(field)
        if (a.length < 2 || b.length < 2) return false
        if (a == b) return true
        if (a.length >= 4 && b.startsWith(a)) return true
        if (b.length >= 4 && a.startsWith(b)) return true
        // Word-by-word prefixes: "sister co" vs "sister company".
        val wa = label.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }
        val wb = field.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }
        if (wa.size == wb.size && wa.size > 1 && wa.zip(wb).all { (x, y) -> y.startsWith(x) || x.startsWith(y) }) return true
        return b.length >= 6 && levenshtein(a, b) <= 2
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }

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

    /** "+971 6 538811-12" = two lines: "+971 6 538811" and "+971 6 538812". German "-0" extensions stay as they are. */
    private fun expandRange(number: String): List<String> {
        val m = Regex("""^(.*?)(\d{5,})-(\d{2})$""").find(number) ?: return listOf(number)
        val (prefix, base, end) = m.destructured
        val second = base.dropLast(2) + end
        return if (second.toLong() > base.toLong()) listOf(prefix + base, prefix + second) else listOf(number)
    }

    private fun normalizePhone(raw: String): String {
        var s = raw.trim().replace(Regex("""\s+"""), " ")
        if (s.startsWith("00")) s = "+" + s.removePrefix("00")
        return s.trim('-', '.', '/', ' ')
    }

    private fun labelFor(line: String, matchStart: Int): String {
        val prefix = line.substring(0, matchStart).lowercase()
        val words = Regex("""\p{L}+""").findAll(prefix).map { it.value }.toList()
        for (w in words.asReversed()) PHONE_LABELS[w]?.let { return it }
        return "Phone"
    }

    private fun containsWord(text: String, words: List<String>): Boolean {
        val lower = " " + text.lowercase() + " "
        return words.any { word ->
            val w = word.trim()
            if (w.any { !it.isLetter() }) lower.contains(word)
            else Regex("""(?<!\p{L})${Regex.escape(w)}(?!\p{L})""").containsMatchIn(lower)
        }
    }

    private fun isTitle(text: String): Boolean {
        if (text.length > 60 || text.count { it.isDigit() } > 1) return false
        if (containsWord(text, TITLE_WORDS)) return true
        if (HAN_CHAR.containsMatchIn(text) && !CN_COMPANY.any { text.contains(it) } && CN_TITLE.any { text.contains(it) }) return true
        return text.lowercase().split(Regex("""[^\p{L}]+""")).any { w -> w.length > 7 && TITLE_SUFFIXES.any { w.endsWith(it) } }
    }

    private fun isCompany(text: String): Boolean =
        text.length <= 60 && (containsWord(text, COMPANY_WORDS) || CN_COMPANY.any { text.contains(it) })

    /** Chinese company and job-title words (matched inside the text: Chinese has no spaces). */
    private val CN_COMPANY = listOf("有限公司", "公司", "集团", "股份", "企业", "工厂", "事务所", "银行", "大学", "医院", "研究院", "中心")
    private val CN_TITLE = listOf("总经理", "经理", "总监", "董事长", "董事", "主任", "主管", "工程师", "总裁", "经理人", "销售", "顾问", "设计师", "会计", "律师", "教授", "博士", "创始人", "代表", "助理", "部长", "院长", "秘书")

    /** German street names are compounds ("Hauptstraße", "Marienplatz", "Goetheweg"). */
    private val ADDRESS_SUFFIXES = listOf("straße", "strasse", "platz", "allee", "gasse", "weg", "ring", "damm", "ufer")

    private fun isAddress(text: String): Boolean {
        if (containsWord(text, ADDRESS_WORDS)) return true
        val words = text.lowercase().split(Regex("""[^\p{L}]+"""))
        if (text.any { it.isDigit() } && words.any { w -> w.length > 5 && ADDRESS_SUFFIXES.any { w.endsWith(it) } }) return true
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
        // Chinese names are two to four characters.
        val han = HAN_CHAR.findAll(text).count()
        if (han >= 2) return han <= 4 && han == letters && words.size == 1 && !isCompany(text) && !isTitle(text)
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
    ): Pair<String, Int?> {
        val domain = (emails.map { it.substringAfter('@') } + websites.map {
            it.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')
        }).firstOrNull { it.substringBefore('.') !in FREE_MAIL } ?: return "" to null
        val stem = plain(domain.substringBefore('.')).filter { it.isLetterOrDigit() }
        // Prefer a line on the card whose letters match the domain (e.g. "ACME Corp" for acme.com).
        candidates.firstOrNull { i ->
            val text = lines[i].text.trim().trimEnd('.')
            // Not a handle / link line ("maxility.mena", "/company/maxility", "maxility_mena").
            if (text.contains('@') || text.contains('/') || text.contains('_') || Regex("""[a-z0-9-]{2,}\.[a-z]{2,}""").containsMatchIn(text)) return@firstOrNull false
            val squashed = plain(text).filter { it.isLetterOrDigit() }
            // At least 3 letters: a logo letter ("M") is not the company "maxility" (owner 5 Dec).
            squashed.length >= 3 && (squashed.startsWith(stem) || stem.startsWith(squashed))
        }?.let { return lines[it].text.trim().trimEnd('.') to it }
        // A stylised logo the reader got slightly wrong ("Nailty" for maxility.com): the domain's spelling wins.
        candidates.firstOrNull { i ->
            val squashed = lines[i].text.lowercase().filter { it.isLetter() }
            squashed.length >= 4 && stem.length >= 5 && !lines[i].text.contains('@') && !lines[i].text.contains('/') &&
                editDistance(squashed, stem) <= stem.length * 0.4
        }?.let { return stem.replaceFirstChar { it.uppercase() } to it }
        return stem.replaceFirstChar { it.uppercase() } to null
    }

    /**
     * A name printed over two lines in the same large type ("Mostafa" / "Fathy"): the line right above or below
     * is joined when one of the two is a single word, both look like a name and the type is the same size.
     */
    /** The brand's letters from the email (its domain, or the name before @ for Gmail etc.) and the website. */
    private fun brandStems(emails: Set<String>, websites: Set<String>): Set<String> = buildSet {
        emails.forEach { e ->
            val local = e.substringBefore('@'); val domain = e.substringAfter('@').substringBefore('.')
            add(if (domain in FREE_MAIL) local else domain)
        }
        websites.forEach { add(hostOf(it).substringBefore('.')) }
    }.map { st -> st.filter { it.isLetterOrDigit() } }.filter { it.length >= 4 }.toSet()

    /**
     * A line that is one handle-like word, maybe after an icon read as a letter / symbol or a platform word:
     * "O sanaartsuae", "Instagram sanaartsuae", "sanaartsuae". Returns the platform word (if any) and the word.
     */
    private fun handleToken(text: String): Pair<String?, String>? {
        val words = text.trim().split(Regex("""\s+""")).toMutableList()
        var label: String? = null
        if (words.size == 2) {
            val first = words[0].trimEnd(':')
            when {
                first.lowercase() in SOCIAL_LABELS -> { label = first; words.removeAt(0) }
                first.length == 1 || first.none { it.isLetterOrDigit() } -> words.removeAt(0)
            }
        }
        val token = words.singleOrNull()?.removePrefix("@") ?: return null
        if (!Regex("""[A-Za-z][A-Za-z0-9._]{3,39}""").matches(token)) return null
        // Handles are printed in lowercase or with . _ digits; "Karim" / "KARIM" is a name even if the email is karim@gmail.com.
        if (label == null && token != token.lowercase() && token.none { it == '.' || it == '_' || it.isDigit() }) return null
        return label to token
    }

    private fun editDistance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    private fun joinNameLines(lines: List<OcrLine>, nameIdx: Int, free: List<Int>): String {
        val name = lines[nameIdx]
        val words = name.text.trim().split(Regex("""\s+""")).size
        fun fits(i: Int): Boolean {
            if (i !in free || i == nameIdx) return false
            val other = lines[i]
            if (!isNameLike(other.text) || isTitle(other.text) || isCompany(other.text)) return false
            val otherWords = other.text.trim().split(Regex("""\s+""")).size
            if (minOf(words, otherWords) != 1 || words + otherWords > 4) return false
            if (name.height <= 0 || other.height <= 0) return false
            // Letters below the line ("y" in "Fathy") make one line a little taller, so a third is allowed.
            return kotlin.math.abs(name.height - other.height) <= maxOf(name.height, other.height) * 0.35
        }
        return when {
            fits(nameIdx - 1) -> lines[nameIdx - 1].text.trim() + " " + name.text.trim()
            fits(nameIdx + 1) -> name.text.trim() + " " + lines[nameIdx + 1].text.trim()
            else -> name.text
        }
    }

    /**
     * An icon glued to a handle ("Amaxility.mena", "Omaxility_mena") when the card's email / website shows the
     * brand ("maxility"): the extra first letter is dropped.
     */
    private fun withoutBrandIcons(lines: List<OcrLine>): List<OcrLine> {
        val stems = lines.flatMap { l ->
            EMAIL.findAll(l.text).map { it.value.substringAfter('@').substringBefore('.') }.toList() +
                URL.findAll(l.text).map { hostOf(it.value).substringBefore('.') }.toList()
        }.map { it.lowercase() }.filter { it.length >= 4 && it !in FREE_MAIL }.distinct()
        if (stems.isEmpty()) return lines
        return lines.map { line ->
            if (EMAIL.containsMatchIn(line.text)) return@map line
            val fixed = line.text.split(" ").joinToString(" ") { token ->
                val lower = token.lowercase()
                val stem = stems.firstOrNull { st -> !lower.startsWith(st) && !lower.startsWith("@$st") && lower.length > st.length + 1 && lower.drop(1).startsWith(st) }
                if (stem != null && (token.drop(1).contains('.') || token.drop(1).contains('_'))) token.drop(1) else token
            }
            line.copy(text = fixed)
        }
    }

    /** Lowercase without accents: "Lumière Cosmétiques" -> "lumiere cosmetiques" (domains are written without them). */
    internal fun plain(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}+"""), "").replace('ı', 'i')

    /**
     * A logo's big letter read in front of the company ("N Northwind Solutions Inc.", "S Swift Cargo") or a small
     * icon read as a lowercase letter ("n Desert Rose"): the single letter goes.
     */
    internal fun withoutLogoLetter(company: String): String {
        val m = Regex("""^(\p{L})\s+(\p{L})""").find(company) ?: return company
        val (a, b) = m.groupValues[1] to m.groupValues[2]
        val same = a.equals(b, ignoreCase = true)
        val icon = a[0].isLowerCase() && b[0].isUpperCase()
        return if (same || icon) company.substring(m.groups[2]!!.range.first) else company
    }

    /** "Sara AI Mansoori": the reader often takes the Arabic "Al" for "AI" (capital i). */
    internal fun arabicAl(name: String): String =
        name.replace(Regex("""(?<=^|\s)AI(?=[\s-]\p{Lu})"""), "Al")

    /** "0.bennett@…" for Oliver Bennett: a zero in an email that has no other digits, read for the letter o. */
    internal fun zeroAsO(email: String, name: String): String {
        val local = email.substringBefore('@')
        if ('0' !in local || local.any { it in '1'..'9' }) return email
        val words = plain(name).split(Regex("""[^\p{L}]+""")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return email
        val fixed = local.replace('0', 'o')
        val fits = words.any { w -> w.length >= 3 && fixed.contains(w) } &&
            (fixed.contains(words.first()) || fixed.startsWith(words.first().take(1)))
        return if (fits) fixed + email.substring(local.length) else email
    }

    /** "JOHN SMITH" -> "John Smith"; leaves mixed case (e.g. "McDonald") alone. */
    private fun toNiceCase(text: String): String =
        if (text.any { it.isLowerCase() }) text
        else text.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}
