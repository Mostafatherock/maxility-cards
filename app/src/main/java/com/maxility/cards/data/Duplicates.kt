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

    /**
     * "Scan again to improve": a second shot of the same card. Keeps every field found in either reading and, where
     * both read a field differently, the clearer one, so a worse second scan never loses anything. Photos stay.
     */
    fun improve(first: CardEntity, again: CardEntity): CardEntity {
        fun clearer(a: String, b: String): String {
            if (a.isBlank()) return b
            if (b.isBlank() || a.equals(b, ignoreCase = true)) return a
            return if (clarity(b) > clarity(a) + 0.05) b else a
        }
        val phones = first.phones.toMutableList()
        for (p in again.phones) {
            if (p.number.isBlank() || phones.any { phoneKey(it.number) == phoneKey(p.number) }) continue
            val blank = phones.indexOfFirst { it.number.isBlank() }
            if (blank >= 0) phones[blank] = p else if (phones.size < CardEntity.MAX_PHONES) phones += p
        }
        fun union(old: List<String>, fresh: List<String>) = old + fresh.filter { f -> old.none { it.equals(f, ignoreCase = true) } }
        return first.copy(
            name = clearer(first.name, again.name),
            title = clearer(first.title, again.title),
            company = clearer(first.company, again.company),
            phones = phones,
            emails = union(first.emails, again.emails),
            websites = union(first.websites, again.websites),
            social = union(first.social, again.social),
            qrCodes = union(first.qrCodes, again.qrCodes),
            address = if (again.address.length > first.address.length * 1.2 && clarity(again.address) >= clarity(first.address)) again.address else first.address.ifBlank { again.address },
            services = clearer(first.services, again.services),
            locations = first.locations.ifEmpty { again.locations },
            companyGroup = first.companyGroup.ifEmpty { again.companyGroup },
            otherInfo = first.otherInfo.ifBlank { again.otherInfo },
            customValues = again.customValues + first.customValues,
            rawText = listOf(first.rawText, again.rawText).filter { it.isNotBlank() }.joinToString("\n\n--- Scan again ---\n\n"),
        )
    }

    /** How clean a reading looks: share of letters, spaces and usual punctuation (OCR junk scores low). */
    internal fun clarity(s: String): Double {
        if (s.isBlank()) return 0.0
        val good = s.count { it.isLetter() || it == ' ' || it in ".,&-'/()" }
        val odd = s.count { it in "|{}[]<>~^`_\\" } * 2
        return (good - odd).toDouble() / s.length
    }

    /** Last 9 digits, so "+971 50 123 4567" and "050 123 4567" match. */
    fun phoneKey(n: String) = n.filter { it.isDigit() }.takeLast(9)

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
}
