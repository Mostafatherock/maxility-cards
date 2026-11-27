package com.maxility.cards.data

/**
 * Seniority worked out from the job title on the card, on the phone (free, no AI): owner / C-level,
 * VP, director, head of, manager, senior. Keywords cover the app's main languages; null if unclear.
 */
enum class Seniority { CLevel, VicePresident, Director, Head, Manager, Senior;

    companion object {
        /** Words in alphabetic scripts must stand alone ("vp" not inside "mvp"); CJK words match anywhere. */
        private fun rule(words: List<String>, cjk: List<String> = emptyList()): Regex {
            val latin = words.joinToString("|") { Regex.escape(it) }
            val parts = mutableListOf("(?<![\\p{L}\\p{N}])(?:$latin)(?![\\p{L}\\p{N}])")
            if (cjk.isNotEmpty()) parts += "(?:" + cjk.joinToString("|") { Regex.escape(it) } + ")"
            return Regex(parts.joinToString("|"), setOf(RegexOption.IGNORE_CASE))
        }

        private val rules: List<Pair<Seniority, Regex>> = listOf(
            CLevel to rule(
                listOf(
                    "ceo", "cfo", "coo", "cto", "cmo", "cio", "cso", "cpo", "chief", "founder", "co-founder", "cofounder", "owner",
                    "president", "managing director", "general manager",
                    "geschäftsführer", "geschäftsführerin", "inhaber", "inhaberin", "vorstand", "gründer", "gründerin",
                    "pdg", "président", "directeur général", "directrice générale", "gérant", "gérante", "fondateur", "fondatrice",
                    "director general", "directora general", "gerente general", "fundador", "fundadora", "propietario", "consejero delegado",
                    "amministratore delegato", "titolare", "fondatore", "presidente",
                    "oprichter", "eigenaar", "algemeen directeur", "prezes", "właściciel", "założyciel",
                    "генеральный директор", "основатель", "владелец",
                ),
                listOf("代表取締役", "社長", "会長", "창업자", "대표이사", "사장", "总经理", "總經理", "创始人", "創辦人", "董事长", "董事長"),
            ),
            VicePresident to rule(
                listOf("vp", "svp", "evp", "vice president", "vice-president", "vicepresidente", "vice-président", "vizepräsident"),
                listOf("副总裁", "副總裁", "부사장", "副社長"),
            ),
            Director to rule(
                listOf("director", "directora", "directeur", "directrice", "direktor", "direktorin", "direttore", "direttrice", "diretor", "diretora", "dyrektor", "директор"),
                listOf("取締役", "이사", "总监", "總監"),
            ),
            Head to rule(
                listOf(
                    "head of", "head", "leiter", "leiterin", "bereichsleiter", "bereichsleiterin", "abteilungsleiter", "abteilungsleiterin",
                    "jefe", "jefa", "responsable", "responsabile", "hoofd", "kierownik", "руководитель",
                ),
                listOf("部長", "부장", "主管"),
            ),
            Manager to rule(listOf("manager", "managerin", "gerente", "gestor", "gestora", "menedżer", "менеджер"), listOf("マネージャー", "매니저", "经理", "經理")),
            Senior to rule(listOf("senior", "sr", "lead", "principal", "staff", "sénior", "sênior")),
        )

        fun of(title: String): Seniority? {
            if (title.isBlank()) return null
            return rules.firstOrNull { (_, re) -> re.containsMatchIn(title) }?.first
        }
    }
}
