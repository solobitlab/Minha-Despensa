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

import android.content.Context
import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import com.bitlabbr.minhadespensa.data.local.AppDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A row keyed by the column names of the current schema. */
typealias Row = Map<String, Any?>

private const val SCHEMA_DIR = "schemas/com.bitlabbr.minhadespensa.data.local.AppDatabase"
private const val TABLE_PLACEHOLDER = "\${TABLE_NAME}"

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

/** Room schema exported for one database version. */
class Schema(val version: Int) {
    private val database = JSONObject(File("$SCHEMA_DIR/$version.json").readText())
        .getJSONObject("database")

    private val entities = database.getJSONArray("entities").objects()
        .associateBy { it.getString("tableName") }

    val tables: Set<String> = entities.keys

    fun columns(table: String): List<String> =
        entities.getValue(table).getJSONArray("fields").objects().map { it.getString("columnName") }

    fun primaryKey(table: String): List<String> =
        entities.getValue(table).getJSONObject("primaryKey").getJSONArray("columnNames").strings()

    fun create(connection: SQLiteConnection) {
        entities.forEach { (table, entity) ->
            connection.execSQL(entity.getString("createSql").replace(TABLE_PLACEHOLDER, table))
            entity.optJSONArray("indices")?.objects()?.forEach { index ->
                connection.execSQL(index.getString("createSql").replace(TABLE_PLACEHOLDER, table))
            }
        }
        database.getJSONArray("setupQueries").strings().forEach { connection.execSQL(it) }
        connection.execSQL("PRAGMA user_version = $version")
    }
}

/** Column names that had a different name in old versions (current name -> old name). */
private fun oldColumnName(schema: Schema, table: String, column: String): String =
    if (table == "pantry_movements" && column == "updatedAt" && "timestamp" in schema.columns(table)) {
        "timestamp"
    } else {
        column
    }

private fun testContext(): Context = ApplicationProvider.getApplicationContext()

fun freshDatabaseFile(name: String): File {
    val file = testContext().getDatabasePath(name)
    file.parentFile?.mkdirs()
    listOf(file, File("${file.path}-wal"), File("${file.path}-shm")).forEach { it.delete() }
    return file
}

/** Creates a database file exactly as the app of [version] would, filled with [rows]. */
fun createDatabaseFromSchema(file: File, version: Int, rows: Map<String, List<Row>>) {
    val schema = Schema(version)
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        schema.create(connection)
        // Insertion order of the map respects foreign keys.
        rows.filterKeys { it in schema.tables }.forEach { (table, tableRows) ->
            tableRows.forEach { row -> insert(connection, schema, table, row) }
        }
    } finally {
        connection.close()
    }
}

private fun insert(connection: SQLiteConnection, schema: Schema, table: String, row: Row) {
    val existing = schema.columns(table)
    val values = row.entries
        .map { oldColumnName(schema, table, it.key) to it.value }
        .filter { it.first in existing }
    val names = values.joinToString { "`${it.first}`" }
    val marks = values.joinToString { "?" }
    val statement = connection.prepare("INSERT INTO `$table` ($names) VALUES ($marks)")
    try {
        values.forEachIndexed { index, (_, value) -> statement.bind(index + 1, value) }
        statement.step()
    } finally {
        statement.close()
    }
}

private fun SQLiteStatement.bind(index: Int, value: Any?) {
    when (value) {
        null -> bindNull(index)
        is String -> bindText(index, value)
        is Long -> bindLong(index, value)
        is Double -> bindDouble(index, value)
        is ByteArray -> bindBlob(index, value)
        else -> error("Unsupported value: $value")
    }
}

private fun SQLiteStatement.value(index: Int): Any? = when (getColumnType(index)) {
    1 -> getLong(index) // SQLITE_INTEGER
    2 -> getDouble(index) // SQLITE_FLOAT
    3 -> getText(index) // SQLITE_TEXT
    4 -> getBlob(index).toList() // SQLITE_BLOB, as list so equality compares content
    else -> null
}

/** Reads every row and column of [table], ordered by primary key. */
fun readTable(file: File, table: String, schema: Schema = Schema(CURRENT_VERSION)): List<Row> {
    val columns = schema.columns(table)
    val select = columns.joinToString { "`$it`" }
    val order = schema.primaryKey(table).joinToString { "`$it`" }
    return query(file, "SELECT $select FROM `$table` ORDER BY $order") { statement ->
        columns.indices.associate { columns[it] to statement.value(it) }
    }
}

fun <T> query(file: File, sql: String, map: (SQLiteStatement) -> T): List<T> {
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        val statement = connection.prepare(sql)
        try {
            val result = mutableListOf<T>()
            while (statement.step()) result.add(map(statement))
            return result
        } finally {
            statement.close()
        }
    } finally {
        connection.close()
    }
}

const val CURRENT_VERSION = 10

/** Opens the real Room database with all migrations and the same SQLite driver as the app. */
fun openAppDatabase(file: File): AppDatabase =
    Room.databaseBuilder<AppDatabase>(testContext(), file.absolutePath)
        .addMigrations(*ALL_MIGRATIONS)
        .setDriver(BundledSQLiteDriver())
        .build()
