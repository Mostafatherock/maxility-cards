package com.maxility.cards.data

/** Finding and merging cards for the same person. */
object Duplicates {

    /** The saved card most likely to be the same person as [new], or null. */
    fun findMatch(new: CardEntity, saved: List<CardEntity>): CardEntity? =
        saved.filter { it.id != new.id }
            .map { it to score(new, it) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }?.first

    /** 0 = different people. Same email or phone is a strong match; same name + company also counts. */
    internal fun score(a: CardEntity, b: CardEntity): Int {
        var score = 0
        val emailsA = a.emails.map { it.trim().lowercase() }.toSet()
        if (b.emails.any { it.trim().lowercase() in emailsA }) score += 3
        val phonesA = a.phones.map { phoneKey(it.number) }.filter { it.length >= 7 }.toSet()
        if (b.phones.any { phoneKey(it.number) in phonesA }) score += 3
        val nameA = norm(a.name); val nameB = norm(b.name)
        if (nameA.length >= 4 && nameA == nameB) {
            val compA = norm(a.company); val compB = norm(b.company)
            score += when {
                compA.isNotEmpty() && compA == compB -> 3
                compA.isEmpty() || compB.isEmpty() -> 1
                else -> 0
            }
        }
        // A name match alone ("Ahmed" at two companies) isn't enough.
        return if (score >= 3) score else 0
    }

    /**
     * Adds what [new] has and [existing] lacks: empty fields are filled, new phones/emails/links are added,
     * the new photo becomes the back photo if the existing card has none. Existing values are never overwritten.
     */
    fun merge(existing: CardEntity, new: CardEntity): CardEntity {
        fun pick(old: String, fresh: String) = old.ifBlank { fresh }
        fun union(old: List<String>, fresh: List<String>) =
            (old + fresh.filter { f -> old.none { it.equals(f, ignoreCase = true) } })
        val phones = existing.phones.toMutableList()
        for (p in new.phones) {
            if (p.number.isBlank() || phones.any { phoneKey(it.number) == phoneKey(p.number) }) continue
            val blank = phones.indexOfFirst { it.number.isBlank() }
            if (blank >= 0) phones[blank] = p else if (phones.size < CardEntity.MAX_PHONES) phones += p
        }
        val backPhoto = when {
            existing.backImagePath.isNotEmpty() -> existing.backImagePath
            new.imagePath.isNotEmpty() && new.imagePath != existing.imagePath -> new.imagePath
            else -> ""
        }
        return existing.copy(
            name = pick(existing.name, new.name),
            title = pick(existing.title, new.title),
            company = pick(existing.company, new.company),
            phones = phones,
            emails = union(existing.emails, new.emails),
            websites = union(existing.websites, new.websites),
            social = union(existing.social, new.social),
            qrCodes = union(existing.qrCodes, new.qrCodes),
            address = pick(existing.address, new.address),
            services = pick(existing.services, new.services),
            locations = existing.locations.ifEmpty { new.locations },
            companyGroup = existing.companyGroup.ifEmpty { new.companyGroup },
            activities = (existing.activities + new.activities).distinct(),
            otherInfo = pick(existing.otherInfo, new.otherInfo),
            customValues = new.customValues + existing.customValues, // existing values win
            imagePath = existing.imagePath.ifEmpty { new.imagePath },
            backImagePath = backPhoto,
            rawText = listOf(existing.rawText, new.rawText).filter { it.isNotBlank() }.joinToString("\n\n"),
        )
    }

    /** Last 9 digits, so "+971 50 123 4567" and "050 123 4567" match. */
    fun phoneKey(n: String) = n.filter { it.isDigit() }.takeLast(9)

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
}
