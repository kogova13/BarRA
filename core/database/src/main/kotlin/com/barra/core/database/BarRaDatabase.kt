package com.barra.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RawDataEntity::class,
        AggregatedDataEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class BarRaDatabase : RoomDatabase() {

    abstract fun rawDataDao(): RawDataDao
    abstract fun aggregatedDataDao(): AggregatedDataDao

    companion object {
        const val NAME = "barra.db"

        fun create(context: Context): BarRaDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BarRaDatabase::class.java,
                NAME,
            )
                .fallbackToDestructiveMigration()
                .build()
    }
}
