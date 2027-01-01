package com.anon.gamepanel

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class GameLink(
    val id: Int = 0,
    val packageName: String,
    val title: String,
    val url: String,
    val note: String = "",
    val category: String = "Прочее"
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "panel.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE links(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                packageName TEXT,
                title TEXT,
                url TEXT,
                note TEXT,
                category TEXT DEFAULT 'Прочее'
            )
        """.trimIndent())
        seedDefaults(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) {
            db.execSQL("ALTER TABLE links ADD COLUMN category TEXT DEFAULT 'Прочее'")
        }
    }

    private fun seedDefaults(db: SQLiteDatabase) {
        val defaults = listOf(
            GameLink(
                packageName = "com.supercell.brawlstars",
                title = "BSD MOD",
                url = "https://t.me/bsdatamines",
                note = "Мод-клиент и датамайны Brawl Stars",
                category = "Моды"
            )
        )
        defaults.forEach { l ->
            val v = ContentValues().apply {
                put("packageName", l.packageName)
                put("title", l.title)
                put("url", l.url)
                put("note", l.note)
                put("category", l.category)
            }
            db.insert("links", null, v)
        }
    }

    fun getForPackage(pkg: String): List<GameLink> {
        val out = mutableListOf<GameLink>()
        val c = readableDatabase.rawQuery(
            "SELECT id,packageName,title,url,note,category FROM links WHERE packageName=? OR packageName='*' ORDER BY category, id DESC",
            arrayOf(pkg)
        )
        c.use {
            while (it.moveToNext()) {
                out.add(GameLink(it.getInt(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4) ?: "", it.getString(5) ?: "Прочее"))
            }
        }
        return out
    }

    fun getAll(): List<GameLink> {
        val out = mutableListOf<GameLink>()
        val c = readableDatabase.rawQuery(
            "SELECT id,packageName,title,url,note,category FROM links ORDER BY packageName, category, id DESC",
            null
        )
        c.use {
            while (it.moveToNext()) {
                out.add(GameLink(it.getInt(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4) ?: "", it.getString(5) ?: "Прочее"))
            }
        }
        return out
    }

    fun insert(l: GameLink): Long {
        val v = ContentValues().apply {
            put("packageName", l.packageName)
            put("title", l.title)
            put("url", l.url)
            put("note", l.note)
            put("category", l.category)
        }
        return writableDatabase.insert("links", null, v)
    }

    fun update(l: GameLink) {
        val v = ContentValues().apply {
            put("packageName", l.packageName)
            put("title", l.title)
            put("url", l.url)
            put("note", l.note)
            put("category", l.category)
        }
        writableDatabase.update("links", v, "id=?", arrayOf(l.id.toString()))
    }

    fun delete(id: Int) {
        writableDatabase.delete("links", "id=?", arrayOf(id.toString()))
    }
}
