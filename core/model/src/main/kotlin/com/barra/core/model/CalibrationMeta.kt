package com.barra.core.model

/** How MSL / QNH reference was chosen (dialog sources). */
enum class MslSourceKind {
    MANUAL,
    OPEN_METEO,
    METAR,
}

/** How object-base (AGL) zero was established. */
enum class AglMethodKind {
    MANUAL_HERE,
    DEM_MET_NO,
}
