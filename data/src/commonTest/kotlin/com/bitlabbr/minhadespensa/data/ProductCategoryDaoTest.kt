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

package com.bitlabbr.minhadespensa.data

import com.bitlabbr.minhadespensa.data.local.AppDatabase
import com.bitlabbr.minhadespensa.data.local.BaseTest
import com.bitlabbr.minhadespensa.data.local.createInMemoryDatabase
import com.bitlabbr.minhadespensa.data.local.entity.ProductCategoryEntity
import com.bitlabbr.minhadespensa.data.local.getTestDatabaseBuilder
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ProductCategoryDaoTest : BaseTest() {

    private lateinit var db: AppDatabase

    @BeforeTest
    fun setup() {
        db = createInMemoryDatabase(getTestDatabaseBuilder())
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun `updateIfNewer should NOT reactivate a deleted category with the same timestamp`() = runTest {
        insertCategory(isDeleted = true)

        val rows = update(updatedAt = T, isDeleted = false)

        assertEquals(0, rows)
        assertCategory(isDeleted = true, updatedAt = T)
    }

    @Test
    fun `updateIfNewer should delete an active category when deletion has the same timestamp`() = runTest {
        insertCategory(isDeleted = false)

        val rows = update(updatedAt = T, isDeleted = true)

        assertEquals(1, rows)
        assertCategory(isDeleted = true, updatedAt = T)
    }

    @Test
    fun `updateIfNewer should reactivate a deleted category only with a newer timestamp`() = runTest {
        insertCategory(isDeleted = true)

        assertEquals(0, update(updatedAt = T - 1, isDeleted = false))
        assertCategory(isDeleted = true, updatedAt = T)

        assertEquals(1, update(updatedAt = T + 1, isDeleted = false))
        assertCategory(isDeleted = false, updatedAt = T + 1)
    }

    private suspend fun insertCategory(isDeleted: Boolean) {
        db.categoryDao().insertOrUpdate(
            ProductCategoryEntity(
                id = ID,
                name = NAME,
                isDefault = false,
                updatedAt = T,
                isDeleted = isDeleted,
            ),
        )
    }

    private suspend fun update(updatedAt: Long, isDeleted: Boolean): Int =
        db.categoryDao().updateIfNewer(ID, NAME, false, updatedAt, isDeleted)

    private suspend fun assertCategory(isDeleted: Boolean, updatedAt: Long) {
        val stored = db.categoryDao().findById(ID)
        assertEquals(isDeleted, stored?.isDeleted)
        assertEquals(updatedAt, stored?.updatedAt)
    }

    private companion object {
        const val ID = "00000000-0000-0000-0000-000000000701"
        const val NAME = "Congelados"
        const val T = 1_700_000_000_000L
    }
}
