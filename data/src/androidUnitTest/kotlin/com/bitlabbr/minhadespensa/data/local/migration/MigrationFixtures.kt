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

/** Timestamp far in the future, as written by a device with a wrong clock. */
private const val HIGH_CLOCK = 9_999_999_999_999L

private fun product(
    id: String,
    ean: String?,
    name: String,
    category: String,
    brand: String?,
    updatedAt: Long,
    isDeleted: Long = 0L,
    notes: String? = null,
): Row = mapOf(
    "id" to id, "ean" to ean, "name" to name, "category" to category, "brand" to brand,
    "measureUnit" to "UNIT", "netWeight" to 1.5, "thumbnailUrl" to null,
    "updatedAt" to updatedAt, "isDeleted" to isDeleted, "manuallyAdded" to 1L,
    "notes" to notes, "imageHash" to "hash-$id",
)

/**
 * Fictitious data for all 11 tables, keyed by the current column names. Tables are listed
 * in an order that respects foreign keys; rows are sorted by primary key.
 */
val FIXTURES: Map<String, List<Row>> = linkedMapOf(
    "catalog_products" to listOf(
        product("p1", "7890000000011", "Feijão São João", "Grãos", "Fazenda", 1_700_000_000_001L, notes = "não amassar"),
        product("p2", null, "Sabão", "  Lavanderia da Vó  ", null, HIGH_CLOCK, notes = ""),
        product("p3", null, "", "", "", 0L),
        product("p4", "7890000000042", "Apagado", "Descartados", null, 1_700_000_000_004L, isDeleted = 1L),
    ),
    "shopping_lists" to listOf(
        mapOf(
            "id" to "l1", "name" to "Feira do mês", "list_type" to "PLANNED", "list_status" to "OPEN",
            "budget_in_cents" to 0L, "updated_at" to HIGH_CLOCK, "is_deleted" to 0L,
        ),
        mapOf(
            "id" to "l2", "name" to "", "list_type" to "QUICK", "list_status" to "COMPLETED",
            "budget_in_cents" to null, "updated_at" to 5L, "is_deleted" to 1L,
        ),
    ),
    "pantry_items" to listOf(
        mapOf(
            "id" to "i1", "productId" to "p1", "quantity" to 2.25, "expirationDate" to 1_800_000_000_000L,
            "batchNumber" to "Lote Ç-1", "unit_price_in_cents" to 899L, "updatedAt" to HIGH_CLOCK, "isDeleted" to 0L,
        ),
        mapOf(
            "id" to "i2", "productId" to "p2", "quantity" to 0.0, "expirationDate" to null,
            "batchNumber" to null, "unit_price_in_cents" to 0L, "updatedAt" to 1L, "isDeleted" to 1L,
        ),
    ),
    "price_entries" to listOf(
        mapOf(
            "id" to "r1", "productId" to "p1", "priceInCents" to 1299L, "storeName" to "Mercadão Central",
            "updatedAt" to 1_700_000_000_100L, "isDeleted" to 0L,
        ),
        mapOf(
            "id" to "r2", "productId" to "p1", "priceInCents" to 0L, "storeName" to null,
            "updatedAt" to HIGH_CLOCK, "isDeleted" to 1L,
        ),
    ),
    "shopping_items" to listOf(
        mapOf(
            "id" to "s1", "list_id" to "l1", "product_id" to "p1", "raw_text" to null, "quantity" to 3.0,
            "price_at_time" to 0L, "is_checked" to 1L, "updated_at" to HIGH_CLOCK, "is_deleted" to 0L,
        ),
        mapOf(
            "id" to "s2", "list_id" to "l1", "product_id" to null, "raw_text" to "pão francês", "quantity" to 0.5,
            "price_at_time" to null, "is_checked" to 0L, "updated_at" to 2L, "is_deleted" to 0L,
        ),
        mapOf(
            "id" to "s3", "list_id" to "l1", "product_id" to "p2", "raw_text" to "", "quantity" to 1.0,
            "price_at_time" to 450L, "is_checked" to 0L, "updated_at" to 3L, "is_deleted" to 1L,
        ),
        mapOf(
            "id" to "s4", "list_id" to "l2", "product_id" to "p4", "raw_text" to null, "quantity" to 1.0,
            "price_at_time" to null, "is_checked" to 0L, "updated_at" to 4L, "is_deleted" to 1L,
        ),
    ),
    "product_media" to listOf(
        mapOf("productId" to "p1", "blob" to byteArrayOf(0, 1, 2, 127, -1), "updatedAt" to HIGH_CLOCK),
        mapOf("productId" to "p2", "blob" to byteArrayOf(), "updatedAt" to 0L),
    ),
    "monthly_budgets" to listOf(
        mapOf("year" to 2025L, "month" to 12L, "budgetInCents" to 0L, "updatedAt" to 7L, "isDeleted" to 1L),
        mapOf("year" to 2026L, "month" to 1L, "budgetInCents" to 150_000L, "updatedAt" to HIGH_CLOCK, "isDeleted" to 0L),
    ),
    "pantry_movements" to listOf(
        mapOf(
            "id" to "m1", "pantry_item_id" to "i1", "productId" to "p1", "type" to "PURCHASE", "quantity" to 2.0,
            "unit_price_in_cents" to 899L, "total_price_in_cents" to 1798L, "updatedAt" to HIGH_CLOCK,
            "store_or_reason" to "Mercadão", "is_deleted" to 0L,
        ),
        mapOf(
            "id" to "m2", "pantry_item_id" to null, "productId" to "p2", "type" to "CONSUMPTION", "quantity" to 0.0,
            "unit_price_in_cents" to null, "total_price_in_cents" to 0L, "updatedAt" to 1_700_000_000_200L,
            "store_or_reason" to "", "is_deleted" to 1L,
        ),
    ),
    "product_categories" to listOf(
        mapOf("id" to "c1", "name" to "Higiene e Saúde", "isDefault" to 1L, "updatedAt" to 1000L, "isDeleted" to 0L),
        mapOf("id" to "c2", "name" to "", "isDefault" to 0L, "updatedAt" to HIGH_CLOCK, "isDeleted" to 1L),
    ),
    "pending_sync_entries" to listOf(
        mapOf(
            "id" to 3L, "entityType" to "PRODUCT", "entityId" to "p1", "operation" to "UPSERT",
            "payload" to """{"name":"Feijão São João"}""", "updatedAt" to HIGH_CLOCK, "retryCount" to 2L, "createdAt" to 10L,
        ),
        mapOf(
            "id" to 8L, "entityType" to "SHOPPING_LIST", "entityId" to "l2", "operation" to "DELETE",
            "payload" to null, "updatedAt" to 5L, "retryCount" to 0L, "createdAt" to 11L,
        ),
    ),
    "app_key_values" to listOf(
        mapOf("key" to "sync.cursor", "value" to "", "updatedAt" to 0L),
        mapOf("key" to "usuário", "value" to "João", "updatedAt" to HIGH_CLOCK),
    ),
)
