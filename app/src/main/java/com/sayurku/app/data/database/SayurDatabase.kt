package com.sayurku.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.sayurku.app.data.dao.OrderDao
import com.sayurku.app.data.dao.StockMovementDao
import com.sayurku.app.data.dao.VegetableDao
import com.sayurku.app.data.entity.OrderEntity
import com.sayurku.app.data.entity.OrderItemEntity
import com.sayurku.app.data.entity.StockMovementEntity
import com.sayurku.app.data.entity.VegetableItemEntity

@Database(
    entities = [
        VegetableItemEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        StockMovementEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(SayurConverters::class)
abstract class SayurDatabase : RoomDatabase() {
    abstract fun vegetableDao(): VegetableDao
    abstract fun orderDao(): OrderDao
    abstract fun stockMovementDao(): StockMovementDao

    companion object {
        const val DATABASE_NAME = "sayurku.db"
        const val SCHEMA_VERSION = 1

        @Volatile
        private var INSTANCE: SayurDatabase? = null

        fun getInstance(context: Context): SayurDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SayurDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
