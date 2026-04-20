package com.barra.feature.rope

import kotlin.math.floor

data class ProximityGateState(
    val gateOn: Boolean = false,
    val enterSinceMs: Long? = null,
    val exitSinceMs: Long? = null,
)

data class ToneCommand(
    val hz: Double,
    val volume: Float,
)

/**
 * Shared target/alarm math for RA and Rope building screens.
 * Keeps UI-independent logic in one place to reduce drift.
 */
object TargetGuidanceEngine {
    fun updateProximityGate(
        prev: ProximityGateState,
        inZone: Boolean,
        nowMs: Long,
        debounceMs: Long,
    ): ProximityGateState {
        if (inZone) {
            val enter = prev.enterSinceMs ?: nowMs
            val gate = prev.gateOn || (nowMs - enter >= debounceMs)
            return ProximityGateState(
                gateOn = gate,
                enterSinceMs = enter,
                exitSinceMs = null,
            )
        }
        if (!prev.gateOn) {
            return ProximityGateState(
                gateOn = false,
                enterSinceMs = null,
                exitSinceMs = null,
            )
        }
        val exit = prev.exitSinceMs ?: nowMs
        val gate = nowMs - exit < debounceMs
        return ProximityGateState(
            gateOn = gate,
            enterSinceMs = null,
            exitSinceMs = if (gate) exit else null,
        )
    }

    fun proximityTone(
        distanceM: Double,
        startM: Double,
        baseHz: Double,
        hzSpan: Double,
        baseVolume: Float,
        volumeSpan: Float,
    ): ToneCommand {
        val safeStart = startM.coerceAtLeast(0.05)
        val t = (1f - (distanceM / safeStart).toFloat()).coerceIn(0f, 1f)
        return ToneCommand(
            hz = baseHz + t * hzSpan,
            volume = (baseVolume + t * volumeSpan).coerceIn(0f, 1f),
        )
    }

    fun computeCrossedDistanceMarks(
        roundedDistanceM: Int,
        currentCursor: Int?,
        arrivalThresholdM: Float,
    ): Pair<List<Int>, Int?> {
        val crossed = mutableListOf<Int>()
        var cursor = currentCursor
        while (cursor != null && roundedDistanceM <= cursor && cursor.toDouble() > arrivalThresholdM + 0.01) {
            crossed += cursor
            cursor = when {
                cursor <= 1 -> null
                else -> floor(cursor / 2.0).toInt().coerceAtLeast(1)
            }
            if (cursor != null && crossed.lastOrNull() == cursor) {
                cursor = (cursor - 1).takeIf { it > 0 }
            }
        }
        return crossed to cursor
    }
}

