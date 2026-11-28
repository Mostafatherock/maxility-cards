package com.maxility.cards.data

import java.io.File

class CardRepository(
    private val dao: CardDao,
    private val projects: ProjectDao,
    private val customFields: CustomFieldDao,
) {
    fun observeAll() = dao.observeAll()
    fun search(query: String, filter: ProjectFilter = ProjectFilter.All) = dao.search(query.trim(), filter.code)
    fun observe(id: Long) = dao.observe(id)
    fun observeReminders() = dao.observeReminders()
    suspend fun get(id: Long) = dao.get(id)
    suspend fun getAll() = dao.getAll()
    suspend fun getByIds(ids: Collection<Long>) = dao.getByIds(ids)
    suspend fun insert(card: CardEntity) = dao.insert(card)
    suspend fun update(card: CardEntity) = dao.update(card)
    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    /** Deletes a card and its files, except any file listed in [keepFiles] (e.g. reused by a merged card). */
    suspend fun delete(card: CardEntity, keepFiles: Set<String> = emptySet()) {
        dao.delete(card)
        listOf(card.imagePath, card.backImagePath, card.audioPath, card.photoPath)
            .filter { it.isNotEmpty() && it !in keepFiles }.forEach { File(it).delete() }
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

    // --- Custom fields -----------------------------------------------------------
    fun observeCustomFields() = customFields.observeAll()
    suspend fun allCustomFields() = customFields.getAll()
    suspend fun createCustomField(name: String, type: FieldType = FieldType.Text, options: List<String> = emptyList()): Long =
        customFields.insert(CustomField(name = name.trim(), type = type.name, options = options))
    suspend fun updateCustomField(field: CustomField) = customFields.update(field)
    suspend fun renameCustomField(field: CustomField, name: String) = customFields.update(field.copy(name = name.trim()))

    /** Deletes a custom field; its values either move into "Other info" or are dropped. */
    /** Deletes a custom field; with [keepInMemo] its saved values are added to each card's memo. */
    suspend fun deleteCustomField(field: CustomField, keepInMemo: Boolean) {
        for (card in dao.getAll()) {
            val value = card.customValues[field.id] ?: continue
            val memo = if (keepInMemo && value.isNotBlank()) {
                listOf(card.memoText, "${field.name}: $value").filter { it.isNotBlank() }.joinToString("\n")
            } else card.memoText
            dao.update(card.copy(customValues = card.customValues - field.id, memoText = memo))
        }
        customFields.delete(field)
    }
}
