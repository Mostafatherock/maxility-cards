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

    /** [project]: -1 = all cards, 0 = cards in no project, otherwise that project's id. */
    @Query(
        """SELECT * FROM cards WHERE
           (:project = -1 OR (:project = 0 AND projectId IS NULL) OR projectId = :project)
           AND (:q = '' OR name LIKE '%' || :q || '%' OR company LIKE '%' || :q || '%'
           OR title LIKE '%' || :q || '%' OR emails LIKE '%' || :q || '%'
           OR phones LIKE '%' || :q || '%' OR memoText LIKE '%' || :q || '%'
           OR services LIKE '%' || :q || '%' OR address LIKE '%' || :q || '%'
           OR social LIKE '%' || :q || '%' OR otherInfo LIKE '%' || :q || '%' OR rawText LIKE '%' || :q || '%' OR customValues LIKE '%' || :q || '%' OR tags LIKE '%' || :q || '%' OR locations LIKE '%' || :q || '%' OR activities LIKE '%' || :q || '%' OR companyGroup LIKE '%' || :q || '%')
           ORDER BY createdAt DESC"""
    )
    fun search(q: String, project: Long): Flow<List<CardEntity>>

    /** Cards with a follow-up reminder, soonest first. */
    @Query("SELECT * FROM cards WHERE remindAt > 0 ORDER BY remindAt ASC")
    fun observeReminders(): Flow<List<CardEntity>>

    @Query("UPDATE cards SET projectId = :projectId WHERE id IN (:ids)")
    suspend fun moveToProject(ids: Collection<Long>, projectId: Long?)

    @Query("SELECT * FROM cards WHERE projectId = :projectId")
    suspend fun getInProject(projectId: Long): List<CardEntity>

    @Query("SELECT * FROM cards WHERE id = :id")
    fun observe(id: Long): Flow<CardEntity?>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun get(id: Long): CardEntity?

    @Query("SELECT * FROM cards ORDER BY createdAt DESC")
    suspend fun getAll(): List<CardEntity>

    @Query("SELECT * FROM cards WHERE id IN (:ids) ORDER BY createdAt DESC")
    suspend fun getByIds(ids: Collection<Long>): List<CardEntity>

    @Query("UPDATE cards SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Insert
    suspend fun insert(card: CardEntity): Long

    @Update
    suspend fun update(card: CardEntity)

    @Delete
    suspend fun delete(card: CardEntity)
}
