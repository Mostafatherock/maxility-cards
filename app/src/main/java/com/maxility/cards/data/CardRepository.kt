package com.maxility.cards.data

import java.io.File

class CardRepository(private val dao: CardDao) {
    fun observeAll() = dao.observeAll()
    fun search(query: String) = if (query.isBlank()) dao.observeAll() else dao.search(query.trim())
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
}
