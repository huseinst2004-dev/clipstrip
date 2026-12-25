package com.clipstrip.app.data

import androidx.room.withTransaction
import com.clipstrip.app.domain.ClipItem
import com.clipstrip.app.domain.ClipboardRepository
import com.clipstrip.app.domain.MAX_CHARS
import com.clipstrip.app.domain.MAX_ITEMS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Write-through cache: the UI reads [items] (memory) and never waits on disk.
 * The cache is updated first (optimistic), then the row is persisted on Dispatchers.IO.
 */
class ClipboardRepositoryImpl(
    private val db: AppDb,
    scope: CoroutineScope,
) : ClipboardRepository {

    private val dao = db.dao()
    private val mutex = Mutex() // serialises cache mutations (listener can fire twice on some OEMs)
    private val _items = MutableStateFlow<List<ClipItem>>(emptyList())
    override val items: StateFlow<List<ClipItem>> = _items.asStateFlow()

    init {
        // Warm the cache from disk once. Merge (don't overwrite) in case a copy arrived meanwhile.
        scope.launch(Dispatchers.IO) {
            val disk = dao.latest(MAX_ITEMS).map { ClipItem(it.text, it.createdAt) }
            mutex.withLock {
                _items.value = (_items.value + disk)
                    .distinctBy { it.text }
                    .sortedByDescending { it.createdAt }
                    .take(MAX_ITEMS)
            }
        }
    }

    override suspend fun add(text: String): Boolean {
        if (text.isBlank()) return false
        val clean = if (text.length > MAX_CHARS) text.take(MAX_CHARS) else text
        val item = ClipItem(clean, System.currentTimeMillis())

        mutex.withLock {
            val cur = _items.value
            if (cur.firstOrNull()?.text == clean) return false // consecutive duplicate / double event
            // Non-consecutive duplicate: drop the old copy so the entry moves to the top.
            _items.value = (listOf(item) + cur.filterNot { it.text == clean }).take(MAX_ITEMS)
        }

        withContext(Dispatchers.IO) {
            db.withTransaction {
                dao.upsert(ClipEntity(item.text, item.createdAt))
                dao.trim(MAX_ITEMS)
            }
        }
        return true
    }

    override suspend fun delete(text: String) {
        mutex.withLock { _items.value = _items.value.filterNot { it.text == text } }
        withContext(Dispatchers.IO) { dao.delete(text) }
    }

    override suspend fun clear() {
        mutex.withLock { _items.value = emptyList() }
        withContext(Dispatchers.IO) { dao.clear() }
    }
}
