package com.sayurku.app.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema migrations for [SayurDatabase].
 *
 * These are written by hand (rather than generated) so that upgrading an
 * existing installation never has to fall back to destroying user data.
 */
object SayurMigrations {

    /**
     * v1 -> v2
     *
     * `order_items` previously referenced `vegetable_items` with
     * `ON DELETE RESTRICT`. Deleting any vegetable that had ever been ordered
     * therefore failed with
     *
     *     FOREIGN KEY constraint failed (code 1811 SQLITE_CONSTRAINT_TRIGGER)
     *
     * The column becomes nullable and the action becomes `SET NULL`, so a
     * vegetable can be deleted while the order line keeps its own
     * `itemNameSnapshot` and price snapshots for display.
     *
     * SQLite cannot alter a foreign key in place, so the table is rebuilt.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `order_items_new` (
                    `id` TEXT NOT NULL,
                    `orderId` TEXT NOT NULL,
                    `itemId` TEXT,
                    `itemNameSnapshot` TEXT NOT NULL,
                    `photoUriSnapshot` TEXT,
                    `pricingMode` TEXT NOT NULL,
                    `quantity` INTEGER NOT NULL,
                    `unit` TEXT NOT NULL,
                    `bundleSizeSnapshot` INTEGER NOT NULL,
                    `baseUnitQuantity` INTEGER NOT NULL,
                    `appliedPrice` INTEGER NOT NULL,
                    `unitPriceSnapshot` INTEGER NOT NULL,
                    `bundlePriceSnapshot` INTEGER NOT NULL,
                    `subtotal` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`orderId`) REFERENCES `orders`(`id`)
                        ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`itemId`) REFERENCES `vegetable_items`(`id`)
                        ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                INSERT OR IGNORE INTO `order_items_new` (
                    `id`, `orderId`, `itemId`, `itemNameSnapshot`, `photoUriSnapshot`,
                    `pricingMode`, `quantity`, `unit`, `bundleSizeSnapshot`,
                    `baseUnitQuantity`, `appliedPrice`, `unitPriceSnapshot`,
                    `bundlePriceSnapshot`, `subtotal`
                )
                SELECT
                    `id`, `orderId`, `itemId`, `itemNameSnapshot`, `photoUriSnapshot`,
                    `pricingMode`, `quantity`, `unit`, `bundleSizeSnapshot`,
                    `baseUnitQuantity`, `appliedPrice`, `unitPriceSnapshot`,
                    `bundlePriceSnapshot`, `subtotal`
                FROM `order_items`
                """.trimIndent()
            )

            db.execSQL("DROP TABLE IF EXISTS `order_items`")
            db.execSQL("ALTER TABLE `order_items_new` RENAME TO `order_items`")

            // Recreate the indices Room expects for this table.
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_order_items_orderId` " +
                    "ON `order_items` (`orderId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_order_items_itemId` " +
                    "ON `order_items` (`itemId`)"
            )
        }
    }

    /** Every migration, in ascending order. */
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
