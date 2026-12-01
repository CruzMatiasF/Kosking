package com.kosking.app.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ProductoLocal::class], version = 1, exportSchema = false)
abstract class KoskingDatabase : RoomDatabase() {
    abstract fun productoLocalDao(): ProductoLocalDao

    companion object {
        @Volatile private var INSTANCE: KoskingDatabase? = null

        fun getInstance(context: Context): KoskingDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KoskingDatabase::class.java,
                    "kosking_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
