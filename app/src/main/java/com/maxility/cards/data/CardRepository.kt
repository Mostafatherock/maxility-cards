package com.maxility.cards.data

import java.io.File

class CardRepository(private val dao: CardDao, private val projects: ProjectDao) {
    fun observeAll() = dao.observeAll()
    fun search(query: String, filter: ProjectFilter = ProjectFilter.All) = dao.search(query.trim(), filter.code)
    fun observe(id: Long) = dao.observe(id)
    suspend fun get(id: Long) = dao.get(id)
    suspend fun getAll() = dao.getAll()
    suspend fun getByIds(ids: Collection<Long>) = dao.getByIds(ids)
    suspend fun insert(card: CardEntity) = dao.insert(card)
    suspend fun update(card: CardEntity) = dao.update(card)

    suspend fun delete(card: CardEntity) {
        dao.delete(card)
        listOf(card.imagePath, card.backImagePath, card.audioPath).filter { it.isNotEmpty() }.forEach { File(it).delete() }
    }

    // --- Projects ----------------------------------------------------------------
    fun observeProjects() = projects.observeWithCounts()
    suspend fun allProjects() = projects.getAll()
    suspend fun project(id: Long) = projects.get(id)
    suspend fun createProject(name: String): Long = projects.insert(Project(name = name.trim()))
    suspend fun renameProject(project: Project, name: String) = projects.update(project.copy(name = name.trim()))
    suspend fun moveToProject(cardIds: Collection<Long>, projectId: Long?) = dao.moveToProject(cardIds, projectId)

    /** Deletes a project; its cards either move to "No project" or are deleted too. */
    suspend fun deleteProject(project: Project, deleteCards: Boolean) {
        val cards = dao.getInProject(project.id)
        if (deleteCards) cards.forEach { delete(it) } else dao.moveToProject(cards.map { it.id }, null)
        projects.delete(project)
    }
}
