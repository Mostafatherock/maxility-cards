package com.maxility.cards.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A field the user created themselves, e.g. "Sister company". */
@Entity(tableName = "custom_fields")
data class CustomField(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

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
