package com.barra.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private object RopeBuildingPrefsKeys {
    val CURRENT = stringPreferencesKey("rope_current_building_json")
    val LIBRARY = stringPreferencesKey("rope_buildings_library_json")
}

class DataStoreRopeBuildingRepository(
    private val appContext: Context,
    scope: CoroutineScope,
) : RopeBuildingRepository {

    private val dataStore = appContext.applicationContext.barraDataStore

    override val profile = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs.parseCurrentProfile() }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, RopeBuildingProfile.Empty)

    override val libraryNames = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs.parseLibraryNames() }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override suspend fun updateProfile(transform: (RopeBuildingProfile) -> RopeBuildingProfile) {
        dataStore.edit { prefs ->
            val cur = prefs.parseCurrentProfile()
            prefs[RopeBuildingPrefsKeys.CURRENT] = transform(cur).toJsonString()
        }
    }

    override suspend fun saveCurrentToLibrary() {
        val p = profile.value
        if (p.name.isBlank()) return
        dataStore.edit { prefs ->
            val arr = JSONArray(prefs[RopeBuildingPrefsKeys.LIBRARY] ?: "[]")
            val list = mutableListOf<JSONObject>()
            var replaced = false
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("name") == p.name) {
                    list.add(p.toJson())
                    replaced = true
                } else {
                    list.add(o)
                }
            }
            if (!replaced) list.add(p.toJson())
            val out = JSONArray()
            list.forEach { out.put(it) }
            prefs[RopeBuildingPrefsKeys.LIBRARY] = out.toString()
        }
    }

    override suspend fun loadFromLibrary(name: String): Boolean {
        val libJson = dataStore.data.first()[RopeBuildingPrefsKeys.LIBRARY] ?: "[]"
        val loaded = findProfileInLibrary(libJson, name) ?: return false
        dataStore.edit { it[RopeBuildingPrefsKeys.CURRENT] = loaded.toJsonString() }
        return true
    }

    override suspend fun loadAllLibraryProfiles(): List<RopeBuildingProfile> {
        val libJson = dataStore.data.first()[RopeBuildingPrefsKeys.LIBRARY] ?: "[]"
        val arr = runCatching { JSONArray(libJson) }.getOrDefault(JSONArray())
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(profileFromJson(o))
            }
        }
    }

    override suspend fun migrateFromLegacySharedPreferencesIfNeeded() {
        val legacyPrefs = appContext.applicationContext.getSharedPreferences(
            LEGACY_PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        val legacyLibrary = legacyPrefs.getString(LEGACY_KEY_BUILDINGS, null)
        dataStore.edit { prefs ->
            if (prefs.contains(RopeBuildingPrefsKeys.CURRENT)) return@edit
            if (legacyLibrary != null) {
                prefs[RopeBuildingPrefsKeys.LIBRARY] = legacyLibrary
                val first = firstProfileFromLibraryJson(legacyLibrary)
                prefs[RopeBuildingPrefsKeys.CURRENT] = (first ?: RopeBuildingProfile.Empty).toJsonString()
            } else {
                prefs[RopeBuildingPrefsKeys.LIBRARY] = "[]"
                prefs[RopeBuildingPrefsKeys.CURRENT] = RopeBuildingProfile.Empty.toJsonString()
            }
        }
    }

    private companion object {
        const val LEGACY_PREFS_NAME = "barra_rope_buildings"
        const val LEGACY_KEY_BUILDINGS = "buildings_json"
    }
}

private fun Preferences.parseCurrentProfile(): RopeBuildingProfile {
    val json = this[RopeBuildingPrefsKeys.CURRENT] ?: return RopeBuildingProfile.Empty
    return runCatching { profileFromJson(JSONObject(json)) }.getOrDefault(RopeBuildingProfile.Empty)
}

private fun Preferences.parseLibraryNames(): List<String> {
    val json = this[RopeBuildingPrefsKeys.LIBRARY] ?: "[]"
    val arr = runCatching { JSONArray(json) }.getOrDefault(JSONArray())
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val n = o.optString("name", "").trim()
            if (n.isNotEmpty()) add(n)
        }
    }.distinct()
}

private fun RopeBuildingProfile.toJsonString(): String = toJson().toString()

private fun RopeBuildingProfile.toJson(): JSONObject = JSONObject().apply {
    put("name", name)
    put("address", address ?: JSONObject.NULL)
    put("roofM", roofM ?: JSONObject.NULL)
    put("groundM", groundM ?: JSONObject.NULL)
    val fh = JSONObject()
    floorHeights.forEach { (k, v) -> fh.put(k, v) }
    put("floorHeights", fh)
    put("targetFloorKey", targetFloorKey ?: JSONObject.NULL)
    put("techFloorKey", techFloorKey ?: JSONObject.NULL)
    val pa = JSONArray()
    points.forEach { p -> pa.put(p ?: JSONObject.NULL) }
    put("points", pa)
    put("anchorM", anchorM ?: JSONObject.NULL)
    put("alarmEnabled", alarmEnabled)
    put("alarmStartM", alarmStartM.toDouble())
    catalogBuildingId?.let { put("catalogBuildingId", it) }
    put("hasZeroFloor", hasZeroFloor)
    put("basementFloorsCount", basementFloorsCount ?: JSONObject.NULL)
    val tfn = JSONArray()
    targetFloorNumbers.forEach { tfn.put(it) }
    put("targetFloorNumbers", tfn)
    put("activeTargetFloorNumber", activeTargetFloorNumber ?: JSONObject.NULL)
    put("autoSelectNextTarget", autoSelectNextTarget)
    val shortNames = JSONObject()
    targetShortNames.forEach { (k, v) ->
        if (v.isNotBlank()) shortNames.put(k, v.trim())
    }
    put("targetShortNames", shortNames)
    put("targetType", targetType?.name ?: JSONObject.NULL)
    put("targetPositionM", targetPositionM ?: JSONObject.NULL)
    put("raCoordinateSystem", raCoordinateSystem.name)
    put("raCalibrationType", raCalibrationType?.name ?: JSONObject.NULL)
    put("raCalibSensorM", raCalibSensorM ?: JSONObject.NULL)
    put("raCalibBuildM", raCalibBuildM ?: JSONObject.NULL)
}

private fun profileFromJson(o: JSONObject): RopeBuildingProfile {
    val fhJson = o.optJSONObject("floorHeights") ?: JSONObject()
    val fh = buildMap {
        fhJson.keys().forEach { k -> put(k, fhJson.optDouble(k, Double.NaN)) }
    }.filterValues { !it.isNaN() }
    val pa = o.optJSONArray("points") ?: JSONArray()
    val points = listOf(
        pa.optNullableDouble(0),
        pa.optNullableDouble(1),
        pa.optNullableDouble(2),
    )
    val targetFloorNumbers = buildList {
        val arr = o.optJSONArray("targetFloorNumbers") ?: return@buildList
        for (i in 0 until arr.length()) {
            when (val x = arr.opt(i)) {
                is Number -> add(x.toInt())
                else -> Unit
            }
        }
    }.filter { it in -5..200 }
    val targetShortNames = buildMap {
        val obj = o.optJSONObject("targetShortNames") ?: JSONObject()
        obj.keys().forEach { key ->
            val value = obj.optString(key, "").trim()
            if (value.isNotEmpty()) put(key, value)
        }
    }
    val hasZeroFloor = o.optBoolean("hasZeroFloor", fh.containsKey("0"))
    return RopeBuildingProfile(
        name = o.optString("name", "Building"),
        address = o.optStringOrNull("address"),
        roofM = o.optNullableDouble("roofM"),
        groundM = o.optNullableDouble("groundM"),
        floorHeights = fh,
        targetFloorKey = o.optStringOrNull("targetFloorKey"),
        techFloorKey = o.optStringOrNull("techFloorKey"),
        points = points,
        anchorM = o.optNullableDouble("anchorM"),
        alarmEnabled = o.optBoolean("alarmEnabled", false),
        alarmStartM = o.optDouble("alarmStartM", 5.0).toFloat(),
        catalogBuildingId = o.optStringOrNull("catalogBuildingId"),
        hasZeroFloor = hasZeroFloor,
        basementFloorsCount = o.optIntOrNull("basementFloorsCount")?.coerceAtLeast(0),
        targetFloorNumbers = targetFloorNumbers,
        activeTargetFloorNumber = o.optIntOrNull("activeTargetFloorNumber"),
        autoSelectNextTarget = o.optBoolean("autoSelectNextTarget", true),
        targetShortNames = targetShortNames,
        targetType = o.optStringOrNull("targetType")?.let { runCatching { enumValueOf<com.barra.core.model.RaTargetType>(it) }.getOrNull() },
        targetPositionM = o.optNullableDouble("targetPositionM"),
        raCoordinateSystem = o.optStringOrNull("raCoordinateSystem")
            ?.let { runCatching { enumValueOf<com.barra.core.model.RaCoordinateSystem>(it) }.getOrNull() }
            ?: com.barra.core.model.RaCoordinateSystem.GLOBAL,
        raCalibrationType = o.optStringOrNull("raCalibrationType")
            ?.let { runCatching { enumValueOf<com.barra.core.model.RopeCalibrationTarget>(it) }.getOrNull() },
        raCalibSensorM = o.optNullableDouble("raCalibSensorM"),
        raCalibBuildM = o.optNullableDouble("raCalibBuildM"),
    )
}

private fun findProfileInLibrary(libraryJson: String, name: String): RopeBuildingProfile? {
    val arr = runCatching { JSONArray(libraryJson) }.getOrNull() ?: return null
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        if (o.optString("name") == name) return profileFromJson(o)
    }
    return null
}

private fun firstProfileFromLibraryJson(libraryJson: String): RopeBuildingProfile? {
    val arr = runCatching { JSONArray(libraryJson) }.getOrNull() ?: return null
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        return profileFromJson(o)
    }
    return null
}

private fun JSONObject.optNullableDouble(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    return optDouble(key, Double.NaN).takeUnless { it.isNaN() }
}

private fun JSONArray.optNullableDouble(index: Int): Double? {
    if (index >= length()) return null
    if (isNull(index)) return null
    val d = optDouble(index, Double.NaN)
    return d.takeUnless { it.isNaN() }
}

private fun JSONObject.optStringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val s = optString(key, "").trim()
    return s.ifEmpty { null }
}

private fun JSONObject.optIntOrNull(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    return when (val x = opt(key)) {
        is Number -> x.toInt()
        is String -> x.toIntOrNull()
        else -> null
    }
}
