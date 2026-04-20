package com.barra.core.model

import kotlinx.coroutines.flow.StateFlow

interface RopeBuildingRepository {
    val profile: StateFlow<RopeBuildingProfile>
    val libraryNames: StateFlow<List<String>>

    suspend fun updateProfile(transform: (RopeBuildingProfile) -> RopeBuildingProfile)

    /** Persists [profile] into the named library under [RopeBuildingProfile.name]. */
    suspend fun saveCurrentToLibrary()

    suspend fun loadFromLibrary(name: String): Boolean

    /**
     * Все карточки из JSON-библиотеки DataStore (для импорта в Room, R1).
     */
    suspend fun loadAllLibraryProfiles(): List<RopeBuildingProfile>

    /**
     * One-shot migration from legacy `SharedPreferences` (`barra_rope_buildings` / `buildings_json`)
     * into DataStore. Safe to call multiple times.
     */
    suspend fun migrateFromLegacySharedPreferencesIfNeeded()
}
