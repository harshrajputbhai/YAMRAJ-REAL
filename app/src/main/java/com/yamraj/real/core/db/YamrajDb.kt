package com.yamraj.real.core.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.yamraj.real.core.design.ThemeConfig
import org.json.JSONObject

data class NoteRecord(
    val id: Long,
    val title: String,
    val body: String,
    val tag: String,
    val colorArgb: Int,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class SavedThemeRecord(
    val id: Long,
    val name: String,
    val jsonPayload: String,
    val accentArgb: Int,
    val bgArgb: Int,
    val isDark: Boolean,
    val updatedAt: Long
)

data class VaultItemRecord(
    val id: Long,
    val title: String,
    val category: String,
    val ciphertextB64: String,
    val ivB64: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class MotionAssetRecord(
    val id: Long,
    val name: String,
    val format: String,
    val filePath: String,
    val summary: String,
    val sizeBytes: Long,
    val createdAt: Long
)

class YamrajDb private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Strictly non-destructive upgrade: keeps ALL existing Phase 4 notes, themes & vault rows
        createTables(db)
        ensureColumn(db, TABLE_NOTES, "tag", "TEXT NOT NULL DEFAULT 'General'")
        ensureColumn(db, TABLE_NOTES, "color_argb", "INTEGER NOT NULL DEFAULT ${0xFF22C55E.toInt()}")
        ensureColumn(db, TABLE_NOTES, "is_pinned", "INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, TABLE_NOTES, "created_at", "INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, TABLE_NOTES, "updated_at", "INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, TABLE_THEMES, "accent_argb", "INTEGER NOT NULL DEFAULT ${0xFF22C55E.toInt()}")
        ensureColumn(db, TABLE_THEMES, "bg_argb", "INTEGER NOT NULL DEFAULT ${0xFF000000.toInt()}")
        ensureColumn(db, TABLE_THEMES, "is_dark", "INTEGER NOT NULL DEFAULT 1")
        ensureColumn(db, TABLE_THEMES, "updated_at", "INTEGER NOT NULL DEFAULT 0")
    }

    private fun createTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_NOTES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                tag TEXT NOT NULL DEFAULT 'General',
                color_argb INTEGER NOT NULL DEFAULT ${0xFF22C55E.toInt()},
                is_pinned INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_THEMES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                json_payload TEXT NOT NULL,
                accent_argb INTEGER NOT NULL,
                bg_argb INTEGER NOT NULL,
                is_dark INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_VAULT (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                category TEXT NOT NULL DEFAULT 'Secret',
                ciphertext_b64 TEXT NOT NULL,
                iv_b64 TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ASSETS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                format TEXT NOT NULL,
                file_path TEXT NOT NULL,
                summary TEXT NOT NULL,
                size_bytes INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun ensureColumn(db: SQLiteDatabase, table: String, column: String, definition: String) {
        val exists = db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            var found = false
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0 && cursor.getString(nameIdx) == column) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) {
            runCatching { db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition") }
        }
    }

    // ----------------------------- NOTES CRUD -----------------------------

    fun getAllNotes(searchQuery: String = "", pinnedOnly: Boolean = false): List<NoteRecord> {
        val db = readableDatabase
        val q = searchQuery.trim()
        val pinFilter = if (pinnedOnly) "is_pinned = 1" else "1 = 1"
        val cursor = if (q.isEmpty()) {
            db.rawQuery(
                "SELECT id, title, body, tag, color_argb, is_pinned, created_at, updated_at FROM $TABLE_NOTES WHERE $pinFilter ORDER BY is_pinned DESC, updated_at DESC",
                null
            )
        } else {
            val like = "%$q%"
            db.rawQuery(
                "SELECT id, title, body, tag, color_argb, is_pinned, created_at, updated_at FROM $TABLE_NOTES WHERE $pinFilter AND (title LIKE ? OR body LIKE ? OR tag LIKE ?) ORDER BY is_pinned DESC, updated_at DESC",
                arrayOf(like, like, like)
            )
        }
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        NoteRecord(
                            id = c.getLong(0),
                            title = c.getString(1),
                            body = c.getString(2),
                            tag = c.getString(3),
                            colorArgb = c.getInt(4),
                            isPinned = c.getInt(5) == 1,
                            createdAt = c.getLong(6),
                            updatedAt = c.getLong(7)
                        )
                    )
                }
            }
        }
    }

    fun upsertNote(
        id: Long?,
        title: String,
        body: String,
        tag: String,
        colorArgb: Int,
        isPinned: Boolean
    ): Long {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("title", title.trim().take(120).ifEmpty { "Untitled" })
            put("body", body.trimEnd())
            put("tag", tag.trim().take(24).ifEmpty { "General" })
            put("color_argb", colorArgb)
            put("is_pinned", if (isPinned) 1 else 0)
            put("updated_at", now)
        }
        return if (id == null || id <= 0L) {
            cv.put("created_at", now)
            writableDatabase.insert(TABLE_NOTES, null, cv)
        } else {
            writableDatabase.update(TABLE_NOTES, cv, "id = ?", arrayOf(id.toString()))
            id
        }
    }

    fun toggleNotePin(id: Long, pinned: Boolean) {
        val cv = ContentValues().apply {
            put("is_pinned", if (pinned) 1 else 0)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_NOTES, cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete(TABLE_NOTES, "id = ?", arrayOf(id.toString()))
    }

    fun countNotes(): Int {
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_NOTES", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    // -------------------------- SAVED THEMES CRUD -------------------------

    fun getAllThemes(): List<SavedThemeRecord> {
        return readableDatabase.rawQuery(
            "SELECT id, name, json_payload, accent_argb, bg_argb, is_dark, updated_at FROM $TABLE_THEMES ORDER BY updated_at DESC",
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        SavedThemeRecord(
                            id = c.getLong(0),
                            name = c.getString(1),
                            jsonPayload = c.getString(2),
                            accentArgb = c.getInt(3),
                            bgArgb = c.getInt(4),
                            isDark = c.getInt(5) == 1,
                            updatedAt = c.getLong(6)
                        )
                    )
                }
            }
        }
    }

    fun saveTheme(name: String, config: ThemeConfig): Long {
        val cleanName = name.trim().take(40).ifEmpty { config.name }
        val updated = config.copy(name = cleanName).sanitized()
        val cv = ContentValues().apply {
            put("name", cleanName)
            put("json_payload", updated.toJson(includeLocalPaths = false).toString())
            put("accent_argb", updated.accentColor)
            put("bg_argb", ThemeConfig.enforceOpaque(updated.bgColor))
            put("is_dark", if (updated.isDark) 1 else 0)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.insert(TABLE_THEMES, null, cv)
    }

    fun renameTheme(id: Long, newName: String) {
        val clean = newName.trim().take(40).ifEmpty { return }
        val existing = getAllThemes().firstOrNull { it.id == id } ?: return
        val updatedJson = runCatching {
            JSONObject(existing.jsonPayload).put("name", clean).toString()
        }.getOrDefault(existing.jsonPayload)
        val cv = ContentValues().apply {
            put("name", clean)
            put("json_payload", updatedJson)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_THEMES, cv, "id = ?", arrayOf(id.toString()))
    }

    fun duplicateTheme(id: Long): Long? {
        val existing = getAllThemes().firstOrNull { it.id == id } ?: return null
        val config = runCatching {
            ThemeConfig.fromJson(JSONObject(existing.jsonPayload))
        }.getOrNull() ?: return null
        return saveTheme("${existing.name.take(33)} Copy", config)
    }

    fun deleteTheme(id: Long) {
        writableDatabase.delete(TABLE_THEMES, "id = ?", arrayOf(id.toString()))
    }

    // ----------------------------- VAULT CRUD -----------------------------

    fun getAllVaultItems(searchQuery: String = ""): List<VaultItemRecord> {
        val q = searchQuery.trim()
        val cursor = if (q.isEmpty()) {
            readableDatabase.rawQuery(
                "SELECT id, title, category, ciphertext_b64, iv_b64, created_at, updated_at FROM $TABLE_VAULT ORDER BY updated_at DESC",
                null
            )
        } else {
            val like = "%$q%"
            readableDatabase.rawQuery(
                "SELECT id, title, category, ciphertext_b64, iv_b64, created_at, updated_at FROM $TABLE_VAULT WHERE title LIKE ? OR category LIKE ? ORDER BY updated_at DESC",
                arrayOf(like, like)
            )
        }
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        VaultItemRecord(
                            id = c.getLong(0),
                            title = c.getString(1),
                            category = c.getString(2),
                            ciphertextB64 = c.getString(3),
                            ivB64 = c.getString(4),
                            createdAt = c.getLong(5),
                            updatedAt = c.getLong(6)
                        )
                    )
                }
            }
        }
    }

    fun upsertVaultItem(
        id: Long?,
        title: String,
        category: String,
        ciphertextB64: String,
        ivB64: String
    ): Long {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("title", title.trim().take(80).ifEmpty { "Secret Entry" })
            put("category", category.trim().take(24).ifEmpty { "Secret" })
            put("ciphertext_b64", ciphertextB64)
            put("iv_b64", ivB64)
            put("updated_at", now)
        }
        return if (id == null || id <= 0L) {
            cv.put("created_at", now)
            writableDatabase.insert(TABLE_VAULT, null, cv)
        } else {
            writableDatabase.update(TABLE_VAULT, cv, "id = ?", arrayOf(id.toString()))
            id
        }
    }

    fun deleteVaultItem(id: Long) {
        writableDatabase.delete(TABLE_VAULT, "id = ?", arrayOf(id.toString()))
    }

    fun wipeAllVaultItems() {
        writableDatabase.delete(TABLE_VAULT, null, null)
    }

    fun countVaultItems(): Int {
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_VAULT", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    // -------------------------- MOTION ASSETS CRUD ------------------------

    fun getAllMotionAssets(): List<MotionAssetRecord> {
        return readableDatabase.rawQuery(
            "SELECT id, name, format, file_path, summary, size_bytes, created_at FROM $TABLE_ASSETS ORDER BY created_at DESC",
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        MotionAssetRecord(
                            id = c.getLong(0),
                            name = c.getString(1),
                            format = c.getString(2),
                            filePath = c.getString(3),
                            summary = c.getString(4),
                            sizeBytes = c.getLong(5),
                            createdAt = c.getLong(6)
                        )
                    )
                }
            }
        }
    }

    fun insertMotionAsset(name: String, format: String, filePath: String, summary: String, sizeBytes: Long): Long {
        val cv = ContentValues().apply {
            put("name", name.take(40))
            put("format", format.take(10))
            put("file_path", filePath)
            put("summary", summary.take(140))
            put("size_bytes", sizeBytes)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insert(TABLE_ASSETS, null, cv)
    }

    fun deleteMotionAsset(id: Long) {
        writableDatabase.delete(TABLE_ASSETS, "id = ?", arrayOf(id.toString()))
    }

    companion object {
        private const val DB_NAME = "yamraj_real_local.db"
        private const val DB_VERSION = 3
        private const val TABLE_NOTES = "notes"
        private const val TABLE_THEMES = "saved_themes"
        private const val TABLE_VAULT = "vault_items"
        private const val TABLE_ASSETS = "motion_assets"

        @Volatile
        private var INSTANCE: YamrajDb? = null

        fun getInstance(context: Context): YamrajDb {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: YamrajDb(context).also { INSTANCE = it }
            }
        }
    }
}
