package com.barra.core.database

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory batching for high-rate rope logging: flushes when [maxBatchSize] is reached or [flush] is called.
 */
class RawDataWriteBuffer(
    private val dao: RawDataDao,
    private val maxBatchSize: Int = 50,
) {

    private val mutex = Mutex()
    private val buffer = mutableListOf<RawDataEntity>()

    suspend fun append(entity: RawDataEntity) = mutex.withLock {
        buffer.add(entity)
        if (buffer.size >= maxBatchSize) {
            val batch = buffer.toList()
            buffer.clear()
            dao.insertAll(batch)
        }
    }

    suspend fun appendAll(entities: List<RawDataEntity>) = mutex.withLock {
        buffer.addAll(entities)
        while (buffer.size >= maxBatchSize) {
            val batch = buffer.take(maxBatchSize)
            buffer.subList(0, maxBatchSize).clear()
            dao.insertAll(batch)
        }
    }

    suspend fun flush() = mutex.withLock {
        if (buffer.isNotEmpty()) {
            dao.insertAll(buffer.toList())
            buffer.clear()
        }
    }
}
