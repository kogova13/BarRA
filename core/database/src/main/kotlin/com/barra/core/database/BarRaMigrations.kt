package com.barra.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Инкрементальные миграции Room. После R1 не использовать `fallbackToDestructiveMigration` для пользовательских данных.
 */
object BarRaMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `buildings` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `hasZeroFloor` INTEGER NOT NULL,
                    `estHeightM` REAL,
                    `estFloorsCount` INTEGER,
                    `gpsLat` REAL,
                    `gpsLon` REAL,
                    `gpsAccuracyM` REAL,
                    `gpsTimestampMillis` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_buildings_updatedAtMillis` ON `buildings` (`updatedAtMillis`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_buildings_name` ON `buildings` (`name`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `building_markers` (
                    `id` TEXT NOT NULL,
                    `buildingId` TEXT NOT NULL,
                    `markerType` TEXT NOT NULL,
                    `floorNumber` INTEGER,
                    `label` TEXT,
                    `heightM` REAL NOT NULL,
                    `capturedAtMillis` INTEGER NOT NULL,
                    `pressureHpaSnapshot` REAL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`buildingId`) REFERENCES `buildings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_building_markers_buildingId` ON `building_markers` (`buildingId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_building_markers_buildingId_markerType` " +
                    "ON `building_markers` (`buildingId`, `markerType`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `building_target_floors` (
                    `buildingId` TEXT NOT NULL,
                    `floorNumber` INTEGER NOT NULL,
                    PRIMARY KEY(`buildingId`, `floorNumber`),
                    FOREIGN KEY(`buildingId`) REFERENCES `buildings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_building_target_floors_buildingId` " +
                    "ON `building_target_floors` (`buildingId`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `rope_work_sessions` (
                    `id` TEXT NOT NULL,
                    `buildingId` TEXT,
                    `startAtMillis` INTEGER NOT NULL,
                    `endAtMillis` INTEGER,
                    `durationSec` INTEGER,
                    `startMarkerType` TEXT NOT NULL,
                    `startFloorNumber` INTEGER,
                    `ropeLengthM` REAL,
                    `ropeReserveM` REAL,
                    `notes` TEXT,
                    `descentIndexInDay` INTEGER,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`buildingId`) REFERENCES `buildings`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_rope_work_sessions_buildingId` ON `rope_work_sessions` (`buildingId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_rope_work_sessions_startAtMillis` ON `rope_work_sessions` (`startAtMillis`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `rope_segments` (
                    `id` TEXT NOT NULL,
                    `sessionId` TEXT NOT NULL,
                    `startAtMillis` INTEGER NOT NULL,
                    `endAtMillis` INTEGER,
                    `durationSec` INTEGER,
                    `floorFrom` INTEGER,
                    `floorTo` INTEGER,
                    `comment` TEXT,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`sessionId`) REFERENCES `rope_work_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_rope_segments_sessionId` ON `rope_segments` (`sessionId`)",
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `buildings` ADD COLUMN `lastUsedAtMillis` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `buildings` ADD COLUMN `useCount` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `buildings` ADD COLUMN `address` TEXT")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `diagnostic_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `timestampMillis` INTEGER NOT NULL,
                    `priority` INTEGER NOT NULL,
                    `tag` TEXT,
                    `message` TEXT NOT NULL,
                    `throwable` TEXT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_diagnostic_logs_timestampMillis` ON `diagnostic_logs` (`timestampMillis`)",
            )
        }
    }
}
