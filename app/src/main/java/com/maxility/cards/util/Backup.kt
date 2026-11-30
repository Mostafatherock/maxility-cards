package com.maxility.cards.util

import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Phone
import org.json.JSONArray
import org.json.JSONObject

/**
 * The exact data inside a Maxility backup ZIP (maxility_backup.json), next to the readable CSV:
 * every field, tags, stage, project and custom fields by name, so an import restores cards exactly,
 * whatever the app language or column order. File paths are relative to the ZIP.
 */
object BackupFormat {
    const val FILE_NAME = "maxility_backup.json"
    const val VERSION = 1

    data class Files(val front: String = "", val back: String = "", val audio: String = "", val photo: String = "")

    data class Item(val card: CardEntity, val projectName: String?, val custom: Map<String, String>, val files: Files)

    fun write(items: List<Item>): String {
        val arr = JSONArray()
        for (it in items) {
            val c = it.card
            arr.put(
                JSONObject()
                    .put("name", c.name).put("title", c.title).put("company", c.company)
                    .put("phones", JSONArray(c.phones.map { p -> JSONObject().put("label", p.label).put("number", p.number) }))
                    .put("emails", JSONArray(c.emails)).put("websites", JSONArray(c.websites)).put("social", JSONArray(c.social))
                    .put("address", c.address).put("services", c.services).put("qrCodes", JSONArray(c.qrCodes))
                    .put("locations", JSONArray(com.maxility.cards.data.Converters().fromLocations(c.locations).ifEmpty { "[]" }))
                    .put("activities", JSONArray(com.maxility.cards.data.Converters().fromActivities(c.activities).ifEmpty { "[]" }))
                    .put("remindAt", c.remindAt).put("group", c.companyGroup)
                    .put("rawText", c.rawText).put("memo", c.memoText).put("otherInfo", c.otherInfo)
                    .put("tags", JSONArray(c.tags)).put("stage", c.stage).put("favorite", c.favorite)
                    .put("createdAt", c.createdAt).put("project", it.projectName ?: JSONObject.NULL)
                    .put("custom", JSONObject(it.custom))
                    .put("files", JSONObject().put("front", it.files.front).put("back", it.files.back).put("audio", it.files.audio).put("photo", it.files.photo)),
            )
        }
        return JSONObject().put("app", "Maxility Cards").put("version", VERSION).put("cards", arr).toString(1)
    }

    fun read(text: String): List<Item> {
        val root = JSONObject(text)
        val arr = root.optJSONArray("cards") ?: return emptyList()
        fun strings(a: JSONArray?) = a?.let { x -> (0 until x.length()).map { x.optString(it) }.filter { it.isNotEmpty() } }.orEmpty()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val phones = o.optJSONArray("phones")?.let { a ->
                (0 until a.length()).map { j -> a.getJSONObject(j).let { p -> Phone(p.optString("label", "Phone"), p.optString("number")) } }
            }.orEmpty()
            val custom = o.optJSONObject("custom")?.let { m -> m.keys().asSequence().associateWith { k -> m.optString(k) } }.orEmpty()
            val f = o.optJSONObject("files")
            Item(
                CardEntity(
                    name = o.optString("name"), title = o.optString("title"), company = o.optString("company"),
                    phones = phones, emails = strings(o.optJSONArray("emails")), websites = strings(o.optJSONArray("websites")),
                    social = strings(o.optJSONArray("social")), address = o.optString("address"), services = o.optString("services"),
                    qrCodes = strings(o.optJSONArray("qrCodes")), rawText = o.optString("rawText"), memoText = o.optString("memo"),
                    otherInfo = o.optString("otherInfo"), tags = strings(o.optJSONArray("tags")), stage = o.optString("stage"),
                    favorite = o.optBoolean("favorite"), createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    locations = com.maxility.cards.data.Converters().toLocations(o.optJSONArray("locations")?.toString().orEmpty()),
                    activities = com.maxility.cards.data.Converters().toActivities(o.optJSONArray("activities")?.toString().orEmpty()),
                    remindAt = o.optLong("remindAt", 0L), companyGroup = o.optString("group"),
                ),
                o.optString("project").takeIf { it.isNotEmpty() && !o.isNull("project") },
                custom,
                Files(f?.optString("front").orEmpty(), f?.optString("back").orEmpty(), f?.optString("audio").orEmpty(), f?.optString("photo").orEmpty()),
            )
        }
    }
}

/** RFC 4180 CSV: quoted fields, "" inside quotes, commas / semicolons / tabs, CRLF or LF. */
object Csv {
    fun parse(text: String): List<List<String>> {
        val t = text.removePrefix("﻿")
        val sep = detectSeparator(t)
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < t.length) {
            val ch = t[i]
            when {
                quoted && ch == '"' && i + 1 < t.length && t[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' && (quoted || cell.isEmpty()) -> quoted = !quoted
                !quoted && ch == sep -> { row += cell.toString(); cell.clear() }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < t.length && t[i + 1] == '\n') i++
                    row += cell.toString(); cell.clear()
                    if (row.any { it.isNotEmpty() }) rows += row
                    row = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        row += cell.toString()
        if (row.any { it.isNotEmpty() }) rows += row
        return rows
    }

    /** Excel in many European languages saves with ";" — pick what the header line uses. */
    private fun detectSeparator(t: String): Char {
        val first = t.lineSequence().firstOrNull().orEmpty()
        return listOf(',', ';', '\t').maxBy { c -> first.count { it == c } }
    }

    fun line(cells: List<String>): String = cells.joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }
}

/** Splits "Jordan A. Rivers" into ("Jordan A.", "Rivers"); names without spaces (e.g. Chinese) go to the last name. */
fun splitName(full: String): Pair<String, String> {
    val parts = full.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "" to ""
        parts.size == 1 -> "" to parts[0]
        else -> parts.dropLast(1).joinToString(" ") to parts.last()
    }
}
