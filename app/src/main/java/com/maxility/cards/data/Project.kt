package com.maxility.cards.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A folder of cards, e.g. one per event or exhibition. */
@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class ProjectWithCount(
    @Embedded val project: Project,
    val cardCount: Int,
)

@Dao
interface ProjectDao {
    @Query(
        """SELECT p.*, (SELECT COUNT(*) FROM cards c WHERE c.projectId = p.id) AS cardCount
           FROM projects p ORDER BY p.createdAt DESC"""
    )
    fun observeWithCounts(): Flow<List<ProjectWithCount>>

    @Query("SELECT * FROM projects ORDER BY createdAt DESC")
    suspend fun getAll(): List<Project>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: Long): Project?

    @Insert
    suspend fun insert(project: Project): Long

    @Update
    suspend fun update(project: Project)

    @Delete
    suspend fun delete(project: Project)
}

/** Filter for the dashboard: everything, cards in no project, or one project. */
sealed interface ProjectFilter {
    data object All : ProjectFilter
    data object None : ProjectFilter
    data class In(val id: Long) : ProjectFilter

    /** Encoded for the database query and preferences: -1 = all, 0 = none, else the project id. */
    val code: Long get() = when (this) { All -> -1; None -> 0; is In -> id }

    companion object {
        fun from(code: Long): ProjectFilter = when (code) { -1L -> All; 0L -> None; else -> In(code) }
    }
}
