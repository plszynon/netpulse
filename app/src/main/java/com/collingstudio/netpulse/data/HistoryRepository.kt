package com.collingstudio.netpulse.data

import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: SpeedTestDao) {
    fun observeAll(): Flow<List<SpeedTestEntity>> = dao.observeAll()
    fun observeLatest(): Flow<SpeedTestEntity?> = dao.observeLatest()
    suspend fun getLatest(): SpeedTestEntity? = dao.getLatest()
    suspend fun get(id: Long): SpeedTestEntity? = dao.getById(id)
    suspend fun insert(entity: SpeedTestEntity): Long = dao.insert(entity)
    suspend fun delete(id: Long) = dao.deleteById(id)
    suspend fun clear() = dao.deleteAll()
}
