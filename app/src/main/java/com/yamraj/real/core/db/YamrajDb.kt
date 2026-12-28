package com.yamraj.real.core.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class NoteEntity(
    val id: Long = 0,
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val colorTag: Long = 0xFF2563EBL,
    val updatedAt: Long = System.currentTimeMillis()
)

data class SavedThemeEntity(
    val id: Long = 0,
    val name: String,
    val json: String,
    val accentHex: String,
    val bgHex: String,
    val updatedAt: Long = System.currentTimeMillis()
)

class YamrajDb(context: Context) : SQLiteOpenHelper(context, "yamraj_real.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                color_tag INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_themes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                json TEXT NOT NULL,
                accent_hex TEXT NOT NULL,
                bg_hex TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Reserved for future schema migrations
    }

    fun getAllNotes(query: String = ""): List<NoteEntity> {
        val list = mutableListOf<NoteEntity>()
        val db = readableDatabase
        val cursor = if (query.isBlank()) {
            db.rawQuery("SELECT id, title, body, pinned, color_tag, updated_at FROM notes ORDER BY pinned DESC, updated_at DESC", null)
        } else {
            val like = "%${query.trim()}%"
            db.rawQuery(
                "SELECT id, title, body, pinned, color_tag, updated_at FROM notes WHERE title LIKE ? OR body LIKE ? ORDER BY pinned DESC, updated_at DESC",
                arrayOf(like, like)
            )
        }
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    NoteEntity(
                        id = c.getLong(0),
                        title = c.getString(1),
                        body = c.getString(2),
                        pinned = c.getInt(3) == 1,
                        colorTag = c.getLong(4),
                        updatedAt = c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    fun upsertNote(note: NoteEntity): Long {
        val cv = ContentValues().apply {
            put("title", note.title.trim())
            put("body", note.body)
            put("pinned", if (note.pinned) 1 else 0)
            put("color_tag", note.colorTag)
            put("updated_at", System.currentTimeMillis())
        }
        return if (note.id == 0L) {
            writableDatabase.insert("notes", null, cv)
        } else {
            writableDatabase.update("notes", cv, "id = ?", arrayOf(note.id.toString()))
            note.id
        }
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete("notes", "id = ?", arrayOf(id.toString()))
    }

    fun getAllThemes(): List<SavedThemeEntity> {
        val list = mutableListOf<SavedThemeEntity>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, name, json, accent_hex, bg_hex, updated_at FROM saved_themes ORDER BY updated_at DESC",
            null
        )
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    SavedThemeEntity(
                        id = c.getLong(0),
                        name = c.getString(1),
                        json = c.getString(2),
                        accentHex = c.getString(3),
                        bgHex = c.getString(4),
                        updatedAt = c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    fun insertTheme(name: String, json: String, accentHex: String, bgHex: String): Long {
        val cv = ContentValues().apply {
            put("name", name.trim().ifEmpty { "My Theme" })
            put("json", json)
            put("accent_hex", accentHex)
            put("bg_hex", bgHex)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.insert("saved_themes", null, cv)
    }

    fun deleteTheme(id: Long) {
        writableDatabase.delete("saved_themes", "id = ?", arrayOf(id.toString()))
    }
}
