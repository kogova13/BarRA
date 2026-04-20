package com.barra.core.model

import kotlinx.coroutines.flow.Flow

/**
 * Каталог зданий в Room (R1 фундамент). Профиль в DataStore остаётся рабочим до перевода UI (R2+).
 */
interface RopeBuildingCatalogRepository {
    fun observeSummaries(): Flow<List<RopeBuildingSummary>>

    suspend fun countBuildings(): Int

    /**
     * Однократный импорт из legacy JSON (DataStore библиотека + текущий профиль), если таблица пуста.
     */
    suspend fun importLegacyProfilesIfEmpty(profiles: List<RopeBuildingProfile>)

    /** Собрать [RopeBuildingProfile] из нормализованного здания (для «Открыть здание»). */
    suspend fun profileFromBuildingId(buildingId: String): RopeBuildingProfile?

    /**
     * Сохранить/обновить здание в Room по профилю (метки, цели, оценки).
     * Возвращает [RopeBuildingProfile.catalogBuildingId] (тот же или новый UUID).
     */
    suspend fun upsertBuildingFromProfile(
        profile: RopeBuildingProfile,
        gpsLat: Double?,
        gpsLon: Double?,
        gpsAccuracyM: Float?,
        gpsTimestampMillis: Long?,
    ): String

    suspend fun deleteBuilding(buildingId: String)

    suspend fun markBuildingUsed(buildingId: String)
}
