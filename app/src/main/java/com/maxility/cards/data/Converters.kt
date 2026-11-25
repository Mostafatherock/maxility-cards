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

    private companion object {
        const val ITEM = "\u001E"
        const val FIELD = "\u001F"
    }
}
