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

data class VaultInsertRow(
    val title: String,
    val category: String,
    val ciphertextB64: String,
    val ivB64: String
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

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        runCatching { db.enableWriteAheadLogging() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        createTablesAndIndexes(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.beginTransaction()
        try {
            createTablesAndIndexes(db)
            ensureColumn(db, TABLE_NOTES, "tag", "TEXT NOT NULL DEFAULT 'General'")
            ensureColumn(db, TABLE_NOTES, "color_argb", "INTEGER NOT NULL DEFAULT ${0xFF22C55E.toInt()}")
            ensureColumn(db, TABLE_NOTES, "is_pinned", "INTEGER NOT NULL DEFAULT 0")
            ensureColumn(db, TABLE_NOTES, "created_at", "INTEGER NOT NULL DEFAULT 0")
            ensureColumn(db, TABLE_NOTES, "updated_at", "INTEGER NOT NULL DEFAULT 0")
            ensureColumn(db, TABLE_THEMES, "accent_argb", "INTEGER NOT NULL DEFAULT ${0xFF22C55E.toInt()}")
            ensureColumn(db, TABLE_THEMES, "bg_argb", "INTEGER NOT NULL DEFAULT ${0xFF000000.toInt()}")
            ensureColumn(db, TABLE_THEMES, "is_dark", "INTEGER NOT NULL DEFAULT 1")
            ensureColumn(db, TABLE_THEMES, "updated_at", "INTEGER NOT NULL DEFAULT 0")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun createTablesAndIndexes(db: SQLiteDatabase) {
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
                category TEXT NOT NULL DEFAULT 'Sealed',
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
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_notes_pin_upd ON $TABLE_NOTES(is_pinned DESC, updated_at DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_vault_upd ON $TABLE_VAULT(updated_at DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_themes_upd ON $TABLE_THEMES(updated_at DESC)")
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
        if (!exists) runCatching { db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition") }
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
            val escaped = escapeLike(q)
            val like = "%$escaped%"
            db.rawQuery(
                "SELECT id, title, body, tag, color_argb, is_pinned, created_at, updated_at FROM $TABLE_NOTES WHERE $pinFilter AND (title LIKE ? ESCAPE '\\' OR body LIKE ? ESCAPE '\\' OR tag LIKE ? ESCAPE '\\') ORDER BY is_pinned DESC, updated_at DESC",
                arrayOf(like, like, like)
            )
        }
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        NoteRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4), c.getInt(5) == 1, c.getLong(6), c.getLong(7))
                    )
                }
            }
        }
    }

    fun upsertNote(id: Long?, title: String, body: String, tag: String, colorArgb: Int, isPinned: Boolean): Long {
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

    fun countNotes(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_NOTES", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }

    // -------------------------- SAVED THEMES CRUD -------------------------

    fun getAllThemes(): List<SavedThemeRecord> {
        return readableDatabase.rawQuery(
            "SELECT id, name, json_payload, accent_argb, bg_argb, is_dark, updated_at FROM $TABLE_THEMES ORDER BY updated_at DESC",
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(SavedThemeRecord(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3), c.getInt(4), c.getInt(5) == 1, c.getLong(6)))
                }
            }
        }
    }

    fun getThemeById(id: Long): SavedThemeRecord? {
        return readableDatabase.rawQuery(
            "SELECT id, name, json_payload, accent_argb, bg_argb, is_dark, updated_at FROM $TABLE_THEMES WHERE id = ? LIMIT 1",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                SavedThemeRecord(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3), c.getInt(4), c.getInt(5) == 1, c.getLong(6))
            } else null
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
        val existing = getThemeById(id) ?: return
        val updatedJson = runCatching { JSONObject(existing.jsonPayload).put("name", clean).toString() }.getOrDefault(existing.jsonPayload)
        val cv = ContentValues().apply {
            put("name", clean)
            put("json_payload", updatedJson)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_THEMES, cv, "id = ?", arrayOf(id.toString()))
    }

    fun duplicateTheme(id: Long): Long? {
        val existing = getThemeById(id) ?: return null
        val config = runCatching { ThemeConfig.fromJson(JSONObject(existing.jsonPayload)) }.getOrNull() ?: return null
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
            val escaped = escapeLike(q)
            val like = "%$escaped%"
            readableDatabase.rawQuery(
                "SELECT id, title, category, ciphertext_b64, iv_b64, created_at, updated_at FROM $TABLE_VAULT WHERE title LIKE ? ESCAPE '\\' OR category LIKE ? ESCAPE '\\' ORDER BY updated_at DESC",
                arrayOf(like, like)
            )
        }
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(VaultItemRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5), c.getLong(6)))
                }
            }
        }
    }

    fun upsertVaultItem(id: Long?, title: String, category: String, ciphertextB64: String, ivB64: String): Long {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("title", title.trim().take(80).ifEmpty { MASKED_VAULT_TITLE })
            put("category", category.trim().take(24).ifEmpty { MASKED_VAULT_CATEGORY })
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

    /**
     * Atomic Replace-All transaction (P0-05 Data-Loss Fix):
     * All rows MUST already be encrypted successfully in memory BEFORE calling this method!
     */
    fun replaceAllVaultItemsTransactional(rows: List<VaultInsertRow>) {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete(TABLE_VAULT, null, null)
            rows.forEachIndexed { idx, row ->
                val cv = ContentValues().apply {
                    put("title", row.title.trim().take(80).ifEmpty { MASKED_VAULT_TITLE })
                    put("category", row.category.trim().take(24).ifEmpty { MASKED_VAULT_CATEGORY })
                    put("ciphertext_b64", row.ciphertextB64)
                    put("iv_b64", row.ivB64)
                    put("created_at", now + idx)
                    put("updated_at", now + idx)
                }
                db.insertOrThrow(TABLE_VAULT, null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteVaultItem(id: Long) {
        writableDatabase.delete(TABLE_VAULT, "id = ?", arrayOf(id.toString()))
    }

    fun wipeAllVaultItems() {
        writableDatabase.delete(TABLE_VAULT, null, null)
    }

    fun countVaultItems(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_VAULT", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }

    // -------------------------- MOTION ASSETS CRUD ------------------------

    fun getAllMotionAssets(): List<MotionAssetRecord> {
        return readableDatabase.rawQuery(
            "SELECT id, name, format, file_path, summary, size_bytes, created_at FROM $TABLE_ASSETS ORDER BY created_at DESC",
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(MotionAssetRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5), c.getLong(6)))
                }
            }
        }
    }

    fun getMotionAssetById(id: Long): MotionAssetRecord? {
        if (id <= 0L) return null
        return readableDatabase.rawQuery(
            "SELECT id, name, format, file_path, summary, size_bytes, created_at FROM $TABLE_ASSETS WHERE id = ? LIMIT 1",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                MotionAssetRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5), c.getLong(6))
            } else null
        }
    }

    fun upsertMotionAssetByPath(name: String, format: String, filePath: String, summary: String, sizeBytes: Long): Long {
        val existingId = readableDatabase.rawQuery(
            "SELECT id FROM $TABLE_ASSETS WHERE file_path = ? LIMIT 1",
            arrayOf(filePath)
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }

        val cv = ContentValues().apply {
            put("name", name.take(40))
            put("format", format.take(10))
            put("file_path", filePath)
            put("summary", summary.take(140))
            put("size_bytes", sizeBytes)
            put("created_at", System.currentTimeMillis())
        }
        return if (existingId > 0L) {
            writableDatabase.update(TABLE_ASSETS, cv, "id = ?", arrayOf(existingId.toString()))
            existingId
        } else {
            writableDatabase.insert(TABLE_ASSETS, null, cv)
        }
    }

    fun insertMotionAsset(name: String, format: String, filePath: String, summary: String, sizeBytes: Long): Long {
        return upsertMotionAssetByPath(name, format, filePath, summary, sizeBytes)
    }

    fun deleteMotionAsset(id: Long) {
        writableDatabase.delete(TABLE_ASSETS, "id = ?", arrayOf(id.toString()))
    }

    companion object {
        const val MASKED_VAULT_TITLE = "Encrypted Entry"
        const val MASKED_VAULT_CATEGORY = "Sealed"

        private const val DB_NAME = "yamraj_real_local.db"
        private const val DB_VERSION = 4
        private const val TABLE_NOTES = "notes"
        private const val TABLE_THEMES = "saved_themes"
        private const val TABLE_VAULT = "vault_items"
        private const val TABLE_ASSETS = "motion_assets"

        fun escapeLike(raw: String): String {
            return raw.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
        }

        @Volatile
        private var INSTANCE: YamrajDb? = null

        fun getInstance(context: Context): YamrajDb {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: YamrajDb(context).also { INSTANCE = it }
            }
        }
    }
}
