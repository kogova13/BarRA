package com.barra.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RawDataEntity::class,
        AggregatedDataEntity::class,
        BuildingEntity::class,
        BuildingMarkerEntity::class,
        BuildingTargetFloorEntity::class,
        RopeWorkSessionEntity::class,
        RopeSegmentEntity::class,
        DiagnosticLogEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class BarRaDatabase : RoomDatabase() {

    abstract fun rawDataDao(): RawDataDao
    abstract fun aggregatedDataDao(): AggregatedDataDao
    abstract fun ropeBuildingDao(): RopeBuildingDao
    abstract fun ropeWorkSessionDao(): RopeWorkSessionDao
    abstract fun diagnosticLogDao(): DiagnosticLogDao

    companion object {
        const val NAME = "barra.db"

        fun create(context: Context): BarRaDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BarRaDatabase::class.java,
                NAME,
            )
                .addMigrations(
                    BarRaMigrations.MIGRATION_1_2,
                    BarRaMigrations.MIGRATION_2_3,
                    BarRaMigrations.MIGRATION_3_4,
                    BarRaMigrations.MIGRATION_4_5,
                )
                .build()
    }
}
