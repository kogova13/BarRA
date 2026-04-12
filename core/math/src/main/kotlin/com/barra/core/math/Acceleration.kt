package com.barra.core.math

import kotlin.math.sqrt

/** Euclidean norm of acceleration (m/s²), including gravity. */
fun accelerationMagnitudeMps2(x: Double, y: Double, z: Double): Double =
    sqrt(x * x + y * y + z * z)
