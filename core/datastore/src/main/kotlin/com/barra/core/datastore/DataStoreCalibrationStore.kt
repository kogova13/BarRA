package com.barra.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barra.core.model.AglMethodKind
import com.barra.core.model.CalibrationState
import com.barra.core.model.CalibrationStore
import com.barra.core.model.MslSourceKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

class DataStoreCalibrationStore(
    context: Context,
) : CalibrationStore {

    private val dataStore = context.applicationContext.barraDataStore

    override val calibration: Flow<CalibrationState> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            when (prefs[Keys.KIND]) {
                null, VALUE_NONE -> CalibrationState.Uncalibrated
                VALUE_SEA -> {
                    val p = prefs[Keys.PRESSURE]?.toDouble()
                    val t = prefs[Keys.AT] ?: 0L
                    if (p != null && p > 0.0) {
                        val sk = parseMslSource(prefs[Keys.MSL_SOURCE])
                        val detail = prefs[Keys.MSL_DETAIL]?.takeIf { it.isNotBlank() }
                        val fv = prefs[Keys.MSL_FILTER_VER] ?: 0
                        CalibrationState.SeaLevel(
                            referencePressureHpa = p,
                            calibratedAtMillis = t,
                            sourceKind = sk,
                            sourceDetail = detail,
                            filterVersion = fv,
                        )
                    } else {
                        CalibrationState.Uncalibrated
                    }
                }
                VALUE_OBJECT -> {
                    val p = prefs[Keys.PRESSURE]?.toDouble()
                    val t = prefs[Keys.AT] ?: 0L
                    if (p != null && p > 0.0) {
                        val mk = parseAglMethod(prefs[Keys.AGL_METHOD])
                        val gps = prefs[Keys.AGL_GPS_Q]?.takeIf { it.isNotBlank() }
                        val dem = prefs[Keys.AGL_DEM_Q]?.takeIf { it.isNotBlank() }
                        CalibrationState.ObjectBase(
                            zeroPressureHpa = p,
                            calibratedAtMillis = t,
                            methodKind = mk,
                            gpsQualitySummary = gps,
                            demQualitySummary = dem,
                        )
                    } else {
                        CalibrationState.Uncalibrated
                    }
                }
                else -> CalibrationState.Uncalibrated
            }
        }
        .distinctUntilChanged()

    override suspend fun setSeaLevel(
        referencePressureHpa: Double,
        calibratedAtMillis: Long,
        sourceKind: MslSourceKind,
        sourceDetail: String?,
        bumpFilterVersion: Boolean,
    ) {
        dataStore.edit { prefs ->
            val prevVer = prefs[Keys.MSL_FILTER_VER] ?: 0
            val newVer = if (bumpFilterVersion) prevVer + 1 else prevVer
            prefs[Keys.KIND] = VALUE_SEA
            prefs[Keys.PRESSURE] = referencePressureHpa.toFloat()
            prefs[Keys.AT] = calibratedAtMillis
            prefs[Keys.MSL_SOURCE] = sourceKind.name
            prefs[Keys.MSL_DETAIL] = sourceDetail.orEmpty()
            prefs[Keys.MSL_FILTER_VER] = newVer
        }
    }

    override suspend fun setObjectBase(
        zeroPressureHpa: Double,
        calibratedAtMillis: Long,
        methodKind: AglMethodKind,
        gpsQualitySummary: String?,
        demQualitySummary: String?,
    ) {
        dataStore.edit {
            it[Keys.KIND] = VALUE_OBJECT
            it[Keys.PRESSURE] = zeroPressureHpa.toFloat()
            it[Keys.AT] = calibratedAtMillis
            it[Keys.AGL_METHOD] = methodKind.name
            it[Keys.AGL_GPS_Q] = gpsQualitySummary.orEmpty()
            it[Keys.AGL_DEM_Q] = demQualitySummary.orEmpty()
        }
    }

    override suspend fun clear() {
        dataStore.edit {
            it.remove(Keys.KIND)
            it.remove(Keys.PRESSURE)
            it.remove(Keys.AT)
            it.remove(Keys.MSL_SOURCE)
            it.remove(Keys.MSL_DETAIL)
            it.remove(Keys.MSL_FILTER_VER)
            it.remove(Keys.AGL_METHOD)
            it.remove(Keys.AGL_GPS_Q)
            it.remove(Keys.AGL_DEM_Q)
        }
    }

    private object Keys {
        val KIND = stringPreferencesKey("calibration_kind")
        val PRESSURE = floatPreferencesKey("calibration_pressure_hpa")
        val AT = longPreferencesKey("calibration_at_millis")
        val MSL_SOURCE = stringPreferencesKey("calibration_msl_source")
        val MSL_DETAIL = stringPreferencesKey("calibration_msl_detail")
        val MSL_FILTER_VER = intPreferencesKey("calibration_msl_filter_version")
        val AGL_METHOD = stringPreferencesKey("calibration_agl_method")
        val AGL_GPS_Q = stringPreferencesKey("calibration_agl_gps_q")
        val AGL_DEM_Q = stringPreferencesKey("calibration_agl_dem_q")
    }

    private companion object {
        const val VALUE_NONE = "NONE"
        const val VALUE_SEA = "SEA_LEVEL"
        const val VALUE_OBJECT = "OBJECT_BASE"

        fun parseMslSource(s: String?): MslSourceKind =
            runCatching { if (s.isNullOrBlank()) MslSourceKind.MANUAL else MslSourceKind.valueOf(s) }
                .getOrDefault(MslSourceKind.MANUAL)

        fun parseAglMethod(s: String?): AglMethodKind =
            runCatching { if (s.isNullOrBlank()) AglMethodKind.MANUAL_HERE else AglMethodKind.valueOf(s) }
                .getOrDefault(AglMethodKind.MANUAL_HERE)
    }
}
