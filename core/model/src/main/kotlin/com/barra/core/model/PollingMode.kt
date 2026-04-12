package com.barra.core.model

/**
 * Sensor polling profile. Low ~ weather / trends; high ~ altimeter / rope.
 * Exact Hz is chosen in sensor layer.
 */
enum class PollingMode {
    LOW,
    HIGH,
}
