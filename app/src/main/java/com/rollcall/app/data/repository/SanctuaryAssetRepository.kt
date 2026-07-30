package com.rollcall.app.data.repository

import com.rollcall.app.data.local.AttendanceDao
import com.rollcall.app.data.local.SanctuaryAssetEntity
import com.rollcall.app.model.SanctuaryAsset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class SanctuaryAssetRepository(private val dao: AttendanceDao) {

    val allAssets: Flow<List<SanctuaryAsset>> = dao.getAllSanctuaryAssets().map { entities ->
        entities.map { SanctuaryAsset(it.id, it.type, it.positionX, it.positionY) }
    }

    suspend fun addAsset(type: String, x: Float, y: Float) {
        val id = UUID.randomUUID().toString().take(8)
        dao.insertSanctuaryAsset(SanctuaryAssetEntity(id, type, x, y))
    }
}
