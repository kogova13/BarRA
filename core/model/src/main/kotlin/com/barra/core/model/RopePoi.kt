package com.barra.core.model

enum class RopePoiKind {
    FLOOR,
    ANCHOR,
    CALIBRATION_POINT,
}

data class RopePoi(
    val id: String,
    val kind: RopePoiKind,
    val label: String,
    val heightM: Double,
    val floorKey: String? = null,
    val pointIndex: Int? = null,
)

fun RopeBuildingProfile.toPoiList(): List<RopePoi> {
    val out = mutableListOf<RopePoi>()
    floorHeights.forEach { (k, v) ->
        out += RopePoi(
            id = "floor:$k",
            kind = RopePoiKind.FLOOR,
            label = "Floor $k",
            heightM = v,
            floorKey = k,
        )
    }
    anchorM?.let {
        out += RopePoi(
            id = "anchor",
            kind = RopePoiKind.ANCHOR,
            label = "Anchor",
            heightM = it,
        )
    }
    points.forEachIndexed { idx, p ->
        if (p != null) {
            out += RopePoi(
                id = "p${idx + 1}",
                kind = RopePoiKind.CALIBRATION_POINT,
                label = "P${idx + 1}",
                heightM = p,
                pointIndex = idx,
            )
        }
    }
    return out.sortedByDescending { it.heightM }
}

fun RopeBuildingProfile.upsertPoi(poi: RopePoi): RopeBuildingProfile {
    return when (poi.kind) {
        RopePoiKind.FLOOR -> {
            val key = poi.floorKey ?: return this
            copy(
                floorHeights = floorHeights + (key to poi.heightM),
                hasZeroFloor = hasZeroFloor || key == "0",
            )
        }
        RopePoiKind.ANCHOR -> copy(anchorM = poi.heightM)
        RopePoiKind.CALIBRATION_POINT -> {
            val idx = poi.pointIndex ?: return this
            if (idx !in 0..2) return this
            val arr = points.toMutableList()
            while (arr.size < 3) arr.add(null)
            arr[idx] = poi.heightM
            copy(points = arr.take(3))
        }
    }
}

fun RopeBuildingProfile.deletePoi(poiId: String): RopeBuildingProfile {
    return when {
        poiId.startsWith("floor:") -> {
            val key = poiId.removePrefix("floor:")
            copy(floorHeights = floorHeights - key)
        }
        poiId == "anchor" -> copy(anchorM = null)
        poiId.startsWith("p") -> {
            val idx = poiId.removePrefix("p").toIntOrNull()?.minus(1) ?: return this
            if (idx !in 0..2) return this
            val arr = points.toMutableList()
            while (arr.size < 3) arr.add(null)
            arr[idx] = null
            copy(points = arr.take(3))
        }
        else -> this
    }
}

