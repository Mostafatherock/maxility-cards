package com.maxility.cards.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** What a custom field holds. Values are stored as text: Yes / No as "Yes" or "", multi-select as "a; b". */
enum class FieldType { Text, LongText, Dropdown, YesNo, MultiSelect;
    val hasOptions get() = this == Dropdown || this == MultiSelect
    companion object { fun of(s: String) = entries.firstOrNull { it.name == s } ?: Text }
}

/** A field the user created themselves, e.g. "Sister company". */
@Entity(tableName = "custom_fields")
data class CustomField(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "Text") val type: String = FieldType.Text.name,
    /** Choices for Dropdown / Multi-select. */
    @androidx.room.ColumnInfo(defaultValue = "") val options: List<String> = emptyList(),
) {
    val fieldType: FieldType get() = FieldType.of(type)
}

/** "a; b" ↔ list, for multi-select values. */
fun multiValues(v: String): List<String> = v.split(";").map { it.trim() }.filter { it.isNotEmpty() }

@Dao
interface CustomFieldDao {
    @Query("SELECT * FROM custom_fields ORDER BY createdAt")
    fun observeAll(): Flow<List<CustomField>>

    @Query("SELECT * FROM custom_fields ORDER BY createdAt")
    suspend fun getAll(): List<CustomField>

    @Insert
    suspend fun insert(field: CustomField): Long

    @Update
    suspend fun update(field: CustomField)

    @Delete
    suspend fun delete(field: CustomField)
}
