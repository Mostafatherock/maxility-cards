package com.maxility.cards.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CardEntity>>

    @Query(
        """SELECT * FROM cards WHERE name LIKE '%' || :q || '%' OR company LIKE '%' || :q || '%'
           OR title LIKE '%' || :q || '%' OR emails LIKE '%' || :q || '%'
           OR phones LIKE '%' || :q || '%' OR memoText LIKE '%' || :q || '%'
           OR services LIKE '%' || :q || '%' OR address LIKE '%' || :q || '%'
           ORDER BY createdAt DESC"""
    )
    fun search(q: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE id = :id")
    fun observe(id: Long): Flow<CardEntity?>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun get(id: Long): CardEntity?

    @Query("SELECT * FROM cards ORDER BY createdAt DESC")
    suspend fun getAll(): List<CardEntity>

    @Query("SELECT * FROM cards WHERE id IN (:ids) ORDER BY createdAt DESC")
    suspend fun getByIds(ids: Collection<Long>): List<CardEntity>

    @Insert
    suspend fun insert(card: CardEntity): Long

    @Update
    suspend fun update(card: CardEntity)

    @Delete
    suspend fun delete(card: CardEntity)
}
