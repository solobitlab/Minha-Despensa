/*
 *   Copyright (c) 2026 Willian Santos
 *
 *   This work is licensed under the Creative Commons
 *   Attribution-NonCommercial 4.0 International License (CC BY-NC 4.0).
 *
 *   You are free to:
 *     - Share  — copy and redistribute the material in any medium or format
 *     - Adapt  — remix, transform, and build upon the material
 *
 *   Under the following terms:
 *     - Attribution    — You must give appropriate credit, provide a link to
 *                        the license, and indicate if changes were made.
 *     - NonCommercial  — You may not use the material for commercial purposes.
 *
 *   Owner rights:
 *     - Willian Santos retains all commercial rights.
 *    - The copyright holder may use, sell, sublicense, or relicense this
 *       work under different terms at any time.
 *
 *   Full license: https://creativecommons.org/licenses/by-nc/4.0/legalcode
 */

package com.bitlabbr.minhadespensa.data.local.migration

import com.bitlabbr.minhadespensa.core.domain.util.CoreConstants
import com.bitlabbr.minhadespensa.data.local.AppDatabase
import com.bitlabbr.minhadespensa.data.local.entity.CatalogProductEntity
import com.bitlabbr.minhadespensa.data.local.entity.PantryItemEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Upgrades to the current version must keep every row and field. Versions 4 and 7 were
 * published; 5, 6, 8 and 9 only existed during development.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PublishedVersionsUpgradeTest {

    @Test
    fun upgrade_from_version_4_keeps_every_row_and_field() = runTest { assertUpgradeKeepsData(4) }

    @Test
    fun upgrade_from_version_7_keeps_every_row_and_field() = runTest { assertUpgradeKeepsData(7) }

    @Test
    fun upgrade_from_version_5_keeps_every_row_and_field() = runTest { assertUpgradeKeepsData(5) }

    @Test
    fun upgrade_from_version_6_keeps_every_row_and_field() = runTest { assertUpgradeKeepsData(6) }

    @Test
    fun upgrade_from_version_8_keeps_every_row_and_field() = runTest { assertUpgradeKeepsData(8) }

    @Test
    fun upgrade_from_version_9_keeps_every_row_and_field() = runTest { assertUpgradeKeepsData(9) }

    @Test
    fun daos_read_and_write_after_upgrade_from_version_4() = runTest { assertDaosWorkAfterUpgrade(4) }

    @Test
    fun daos_read_and_write_after_upgrade_from_version_7() = runTest { assertDaosWorkAfterUpgrade(7) }

    private suspend fun upgrade(version: Int): Pair<File, AppDatabase> {
        val file = freshDatabaseFile("upgrade_from_$version.db")
        createDatabaseFromSchema(file, version, FIXTURES)
        val database = openAppDatabase(file)
        // Room runs the migrations and validates the schema on first access.
        database.catalogDao().getAllSnapshot()
        return file to database
    }

    private suspend fun assertUpgradeKeepsData(version: Int) {
        val (file, database) = upgrade(version)
        database.close()

        assertEquals(CURRENT_VERSION.toLong(), query(file, "PRAGMA user_version") { it.getLong(0) }.single())
        assertEquals(emptyList<String>(), query(file, "PRAGMA foreign_key_check") { it.getText(0) })

        val old = Schema(version)
        val current = Schema(CURRENT_VERSION)
        current.tables.forEach { table ->
            if (table == "product_categories" && table !in old.tables) {
                assertCategoriesWereSeeded(file)
            } else {
                assertEquals("$table after upgrade from $version", expectedRows(old, current, table), readTable(file, table))
            }
        }
    }

    private fun expectedRows(old: Schema, current: Schema, table: String): List<Row> {
        if (table !in old.tables) return emptyList()
        val oldColumns = old.columns(table)
        return FIXTURES.getValue(table).map { row ->
            current.columns(table).associateWith { column ->
                val value = row.getValue(column)
                val existed = column in oldColumns ||
                    (table == "pantry_movements" && column == "updatedAt" && "timestamp" in oldColumns)
                when {
                    !existed && table == "monthly_budgets" && column == "isDeleted" -> 0L
                    !existed -> null
                    value is ByteArray -> value.toList()
                    else -> value
                }
            }
        }
    }

    /** Before version 8 there were no categories: defaults plus the ones used by active products. */
    private fun assertCategoriesWereSeeded(file: File) {
        val defaults = CoreConstants.CatalogCategories.DEFAULT_CATEGORIES
            .map { listOf(it, 1L, 1000L, 0L) }
        val custom = listOf(
            listOf("Grãos", 0L, 1_700_000_000_001L, 0L),
            listOf("Lavanderia da Vó", 0L, 9_999_999_999_999L, 0L),
        ).filter { row -> defaults.none { it[0].toString().equals(row[0].toString(), ignoreCase = true) } }

        val actual = readTable(file, "product_categories")
            .map { listOf(it["name"], it["isDefault"], it["updatedAt"], it["isDeleted"]) }

        assertEquals((defaults + custom).sortedBy { it.toString() }, actual.sortedBy { it.toString() })
    }

    private suspend fun assertDaosWorkAfterUpgrade(version: Int) {
        val (_, database) = upgrade(version)
        try {
            val old = Schema(version)
            fun count(table: String) = if (table in old.tables) FIXTURES.getValue(table).size else 0

            assertEquals(count("catalog_products"), database.catalogDao().getAllSnapshot().size)
            assertEquals(count("pantry_items"), database.pantryDao().getAllSnapshot().size)
            assertEquals(count("price_entries"), database.priceDao().getAllSnapshot().size)
            assertEquals(count("shopping_lists"), database.shoppingListDao().getAllSnapshot().size)
            assertEquals(count("shopping_items"), database.shoppingItemDao().getAllSnapshot().size)
            assertEquals(count("product_media"), database.productMediaDao().getAllSnapshot().size)
            assertEquals(count("monthly_budgets"), database.budgetDao().getAllSnapshot().size)
            assertEquals(count("pantry_movements"), database.movementDao().getAllSnapshot().size)
            assertNotNull(database.categoryDao().findById("default_category_0"))
            assertEquals(0, database.pendingSyncDao().getPendingCount())

            val product = CatalogProductEntity(
                id = "new-product", ean = "7890000000999", name = "Café", category = "Grãos", brand = null,
                measureUnit = "UNIT", netWeight = 0.5, thumbnailUrl = null, updatedAt = 20L,
                isDeleted = false, manuallyAdded = true, notes = null,
            )
            val item = PantryItemEntity(
                id = "new-item", productId = product.id, quantity = 1.0, expirationDate = null,
                batchNumber = null, unitPriceInCents = 1500L, updatedAt = 20L, isDeleted = false,
            )
            database.catalogDao().insert(product)
            database.pantryDao().insertPantryItem(item)

            assertEquals(product, database.catalogDao().findSnapshotById(product.id))
            assertEquals(item, database.pantryDao().findPantryItemById(item.id))
        } finally {
            database.close()
        }
    }
}
