package com.maxility.cards.data

import androidx.room.TypeConverter

/** Lists are stored as text using ASCII unit/record separators, which never appear on a card. */
class Converters {
    @TypeConverter
    fun fromList(list: List<String>): String = list.joinToString(ITEM)

    @TypeConverter
    fun toList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(ITEM)

    @TypeConverter
    fun fromPhones(list: List<Phone>): String =
        list.joinToString(ITEM) { it.label + FIELD + it.number }

    @TypeConverter
    fun toPhones(value: String): List<Phone> =
        if (value.isEmpty()) emptyList() else value.split(ITEM).map {
            val parts = it.split(FIELD, limit = 2)
            if (parts.size == 2) Phone(parts[0], parts[1]) else Phone("", parts[0])
        }

    @TypeConverter
    fun fromCustom(map: Map<Long, String>): String =
        map.filterValues { it.isNotEmpty() }.entries.joinToString(ITEM) { "${it.key}$FIELD${it.value}" }

    @TypeConverter
    fun toCustom(value: String): Map<Long, String> =
        if (value.isEmpty()) emptyMap() else value.split(ITEM).mapNotNull {
            val parts = it.split(FIELD, limit = 2)
            val id = parts[0].toLongOrNull() ?: return@mapNotNull null
            id to parts.getOrElse(1) { "" }
        }.toMap()

    /** Locations as JSON (names and addresses can contain anything). */
    @TypeConverter
    fun fromLocations(list: List<Location>): String = if (list.isEmpty()) "" else org.json.JSONArray(list.map { l ->
        org.json.JSONObject().put("name", l.name).put("address", l.address)
            .put("phones", org.json.JSONArray(l.phones.map { org.json.JSONObject().put("label", it.label).put("number", it.number) }))
    }).toString()

    @TypeConverter
    fun toLocations(value: String): List<Location> = if (value.isBlank()) emptyList() else runCatching {
        val a = org.json.JSONArray(value)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val p = o.optJSONArray("phones")
            Location(o.optString("name"), o.optString("address"),
                (0 until (p?.length() ?: 0)).map { j -> p!!.getJSONObject(j).let { Phone(it.optString("label"), it.optString("number")) } })
        }
    }.getOrDefault(emptyList())

    @TypeConverter
    fun fromActivities(list: List<Activity>): String = if (list.isEmpty()) "" else org.json.JSONArray(list.map {
        org.json.JSONObject().put("type", it.type.name).put("text", it.text).put("at", it.at)
    }).toString()

    @TypeConverter
    fun toActivities(value: String): List<Activity> = if (value.isBlank()) emptyList() else runCatching {
        val a = org.json.JSONArray(value)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Activity(ActivityType.entries.firstOrNull { it.name == o.optString("type") } ?: ActivityType.Note, o.optString("text"), o.optLong("at"))
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val ITEM = "\u001E"
        const val FIELD = "\u001F"
    }
}
