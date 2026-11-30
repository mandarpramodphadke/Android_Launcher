package com.ailauncher.data.memory

import com.ailauncher.data.local.dao.MemoryDao
import com.ailauncher.data.local.entity.MemoryEntity
import com.ailauncher.domain.memory.MemoryRules
import com.ailauncher.domain.memory.MemoryText
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import com.ailauncher.domain.model.MemorySave
import com.ailauncher.domain.repository.MemoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Memories in Room: on the phone only, never in cloud backups (see res/xml/backup_rules.xml). */
@Singleton
class MemoryRepositoryImpl @Inject constructor(private val dao: MemoryDao) : MemoryRepository {

    override val memories: Flow<List<Memory>> = dao.observe().map { rows ->
        val now = System.currentTimeMillis()
        rows.map { it.toMemory() }.filterNot { it.expired(now) }
    }

    override suspend fun all(): List<Memory> {
        val now = System.currentTimeMillis()
        return dao.all().map { it.toMemory() }.filterNot { it.expired(now) }
    }

    override suspend fun remember(text: String): Memory? {
        val cleaned = MemoryText.clean(text) ?: return null
        dao.findByText(cleaned)?.let { return it.toMemory() }
        val now = System.currentTimeMillis()
        val entity = MemoryEntity(text = cleaned, createdAt = now, updatedAt = now)
        val id = dao.insert(entity)
        dao.trim(Memory.MAX_COUNT)
        return entity.copy(id = id).toMemory()
    }

    override suspend fun save(text: String): MemorySave {
        val cleaned = MemoryText.clean(text) ?: return MemorySave.Empty
        if (MemoryRules.isSecret(cleaned)) return MemorySave.RefusedSecret
        val now = System.currentTimeMillis()
        val existing = all()
        val same = dao.findByText(cleaned)?.toMemory()?.takeUnless { it.expired(now) } ?: MemoryRules.duplicateOf(existing, cleaned)
        if (same != null) {
            val refreshed = same.copy(updatedAt = now)
            dao.update(refreshed.toEntity())
            return MemorySave.Duplicate(refreshed)
        }
        val replaced = MemoryRules.conflictWith(existing, cleaned)
        val expires = MemoryRules.expiresAt(cleaned, ZonedDateTime.now())
        val memory = Memory(
            id = 0,
            text = cleaned,
            createdAt = now,
            category = if (expires != null) MemoryCategory.TEMPORARY else MemoryRules.categorize(cleaned),
            importance = MemoryImportance.NORMAL,
            expiresAt = expires,
            updatedAt = now,
        )
        replaced?.let { dao.delete(listOf(it.id)) }
        val id = dao.insert(memory.toEntity())
        dao.trim(Memory.MAX_COUNT)
        return MemorySave.Saved(memory.copy(id = id), replaced)
    }

    override suspend fun update(memory: Memory) {
        val text = MemoryText.clean(memory.text) ?: return
        if (MemoryRules.isSecret(text)) return
        dao.update(memory.copy(text = text, updatedAt = System.currentTimeMillis()).toEntity())
    }

    override suspend fun import(memories: List<Memory>): Int {
        var added = 0
        val now = System.currentTimeMillis()
        for (m in memories) {
            val text = MemoryText.clean(m.text) ?: continue
            if (MemoryRules.isSecret(text) || m.expired(now)) continue
            if (dao.findByText(text) != null || MemoryRules.duplicateOf(all(), text) != null) continue
            dao.insert(m.copy(id = 0, text = text).toEntity())
            added++
        }
        dao.trim(Memory.MAX_COUNT)
        return added
    }

    override suspend fun purgeExpired() = dao.purgeExpired(System.currentTimeMillis())

    override suspend fun delete(id: Long) = dao.delete(listOf(id))

    override suspend fun forget(query: String): List<Memory> {
        val all = all()
        val gone = if (MemoryText.meansEverything(query)) all else MemoryText.matching(all, query)
        if (gone.isNotEmpty()) dao.delete(gone.map { it.id })
        return gone
    }

    override suspend fun clear() = dao.clear()

    private fun MemoryEntity.toMemory() = Memory(
        id = id,
        text = text,
        createdAt = createdAt,
        category = MemoryCategory.entries.firstOrNull { it.name == category } ?: MemoryCategory.NOTE,
        importance = MemoryImportance.entries.getOrNull(importance) ?: MemoryImportance.NORMAL,
        expiresAt = expiresAt,
        updatedAt = updatedAt.takeIf { it > 0 } ?: createdAt,
    )

    private fun Memory.toEntity() = MemoryEntity(
        id = id,
        text = text,
        createdAt = createdAt,
        category = category.name,
        importance = importance.ordinal,
        expiresAt = expiresAt,
        updatedAt = updatedAt,
    )
}
