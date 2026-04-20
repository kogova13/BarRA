package com.barra.network

import com.barra.core.model.BarometricRemoteDataSource
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Open-Meteo, MET Norway (User-Agent required), and AviationWeather METAR (ADDS-style JSON).
 */
class KtorBarometricRemoteDataSource(
    private val client: HttpClient = buildClient(),
) : BarometricRemoteDataSource {

    override fun close() {
        client.close()
    }

    override suspend fun fetchOpenMeteoPressureMslHpa(latitude: Double, longitude: Double): Result<Double> =
        runCatching {
            val url =
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$latitude&longitude=$longitude&current=pressure_msl"
            val dto = client.get(url).body<OpenMeteoForecastDto>()
            val p = dto.current?.pressureMsl
                ?: error("Open-Meteo: missing pressure_msl")
            p
        }

    override suspend fun fetchMetarPressureMslHpa(icao: String): Result<Double> =
        runCatching {
            val id = icao.trim().uppercase()
            require(id.length in 3..4) { "ICAO length" }
            val url = "https://aviationweather.gov/api/data/metar?ids=$id&format=json"
            val arr = client.get(url).body<JsonArray>()
            val first = arr.firstOrNull()?.jsonObject ?: error("METAR: empty")
            parseMetarSlpHpa(first) ?: error("METAR: could not parse QNH/SLP from report")
        }

    override suspend fun fetchMetNoPressureAndDemElevationM(
        latitude: Double,
        longitude: Double,
    ): Result<Pair<Double, Double>> =
        runCatching {
            val elevUrl =
                "https://api.open-meteo.com/v1/elevation?latitude=$latitude&longitude=$longitude"
            val elevDto = client.get(elevUrl).body<OpenMeteoElevationDto>()
            val dem = elevDto.elevation?.firstOrNull() ?: error("elevation missing")

            val metUrl =
                "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=$latitude&lon=$longitude"
            val root = client.get(metUrl) {
                header(HttpHeaders.UserAgent, "BarRa/0.1 (barometric calibration; Android)")
            }.body<JsonObject>()
            val p = parseMetNoPressureMsl(root) ?: error("MET.no: air_pressure_at_sea_level missing")

            p to dem
        }

    companion object {
        fun buildClient(): HttpClient = HttpClient(Android) {
            install(HttpTimeout) {
                requestTimeoutMillis = 25_000
                connectTimeoutMillis = 15_000
            }
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                    },
                )
            }
            defaultRequest {
                header("Accept", "application/json")
            }
        }
    }
}

@Serializable
private data class OpenMeteoForecastDto(val current: OpenMeteoCurrentDto? = null)

@Serializable
private data class OpenMeteoCurrentDto(
    @SerialName("pressure_msl") val pressureMsl: Double? = null,
)

@Serializable
private data class OpenMeteoElevationDto(val elevation: List<Double>? = null)

private fun parseMetarSlpHpa(obj: JsonObject): Double? {
    obj["altim"]?.jsonPrimitive?.doubleOrNull?.let { altim ->
        // AviationWeather `altim` may be either inHg (~28..32) or already hPa (~950..1050).
        return when {
            altim in 800.0..1200.0 -> altim
            altim in 20.0..40.0 -> altim * 33.8638866667
            else -> null
        }
    }
    val raw = obj["rawOb"]?.jsonPrimitive?.content ?: return null
    Regex("""\bQ(\d{4})\b""").find(raw)?.groupValues?.get(1)?.toDoubleOrNull()?.let { return it }
    Regex("""\bA(\d{4})\b""").find(raw)?.groupValues?.get(1)?.toDoubleOrNull()?.let { inches100 ->
        val inHg = inches100 / 100.0
        return inHg * 33.8638866667
    }
    return null
}

private fun parseMetNoPressureMsl(root: JsonObject): Double? {
    val props = root["properties"]?.jsonObject ?: return null
    val series = props["timeseries"]?.jsonArray ?: return null
    val first = series.firstOrNull() ?: return null
    val data = first.jsonObject["data"]?.jsonObject ?: return null
    val instant = data["instant"]?.jsonObject ?: return null
    val details = instant["details"]?.jsonObject ?: return null
    val p = details["air_pressure_at_sea_level"]?.jsonPrimitive?.doubleOrNull
    return p
}
