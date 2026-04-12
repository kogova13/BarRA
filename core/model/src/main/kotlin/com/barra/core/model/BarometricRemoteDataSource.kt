package com.barra.core.model

/**
 * Remote barometric helpers (Ktor in `:network`). All pressures in hPa; elevation in meters.
 */
interface BarometricRemoteDataSource : AutoCloseable {
    override fun close() {
        // no-op unless a real network client is used
    }
    suspend fun fetchOpenMeteoPressureMslHpa(latitude: Double, longitude: Double): Result<Double>

    /** Nearest METAR station report; [icao] e.g. ENGM. Parses QNH from report when possible. */
    suspend fun fetchMetarPressureMslHpa(icao: String): Result<Double>

    /**
     * MET Norway compact forecast (sea level pressure) + Open-Meteo elevation as DEM proxy.
     */
    suspend fun fetchMetNoPressureAndDemElevationM(
        latitude: Double,
        longitude: Double,
    ): Result<Pair<Double, Double>>
}
