package com.example.shoppinglist.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CatalogProduct::class, ShoppingItem::class, PriceObservation::class, FlyerPrice::class],
    version = 5,
    exportSchema = true,
)
@TypeConverters(StoreConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun catalogDao(): CatalogDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun priceObservationDao(): PriceObservationDao

    companion object {
        private const val DATABASE_NAME = "shopping_list.db"

        /** Adaugă cantitatea; articolele existente primesc cantitatea 1. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN quantity INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** Istoricul prețurilor scanate la raft. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `price_observations` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`titleKey` TEXT NOT NULL, " +
                        "`targetStore` TEXT NOT NULL, " +
                        "`price` REAL NOT NULL, " +
                        "`scannedAt` INTEGER NOT NULL)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE catalog_products ADD COLUMN validFrom INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE flyer_prices (
                    store TEXT NOT NULL, title TEXT NOT NULL, price REAL NOT NULL,
                    fromMillis INTEGER NOT NULL, untilMillis INTEGER NOT NULL,
                    PRIMARY KEY(store, title, untilMillis, price))""")
                db.execSQL("ALTER TABLE price_observations ADD COLUMN title TEXT")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }

        private fun buildDatabase(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
