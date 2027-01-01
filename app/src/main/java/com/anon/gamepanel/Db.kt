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
    val note: String = ""
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "panel.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE links(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                packageName TEXT,
                title TEXT,
                url TEXT,
                note TEXT
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {}

    fun getForPackage(pkg: String): List<GameLink> {
        val out = mutableListOf<GameLink>()
        val c = readableDatabase.rawQuery(
            "SELECT id,packageName,title,url,note FROM links WHERE packageName=? OR packageName='*' ORDER BY id DESC",
            arrayOf(pkg)
        )
        c.use {
            while (it.moveToNext()) {
                out.add(GameLink(it.getInt(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4) ?: ""))
            }
        }
        return out
    }

    fun getAll(): List<GameLink> {
        val out = mutableListOf<GameLink>()
        val c = readableDatabase.rawQuery("SELECT id,packageName,title,url,note FROM links ORDER BY packageName, id DESC", null)
        c.use {
            while (it.moveToNext()) {
                out.add(GameLink(it.getInt(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4) ?: ""))
            }
        }
        return out
    }

    fun insert(l: GameLink): Long {
        val v = ContentValues().apply {
            put("packageName", l.packageName); put("title", l.title)
            put("url", l.url); put("note", l.note)
        }
        return writableDatabase.insert("links", null, v)
    }

    fun update(l: GameLink) {
        val v = ContentValues().apply {
            put("packageName", l.packageName); put("title", l.title)
            put("url", l.url); put("note", l.note)
        }
        writableDatabase.update("links", v, "id=?", arrayOf(l.id.toString()))
    }

    fun delete(id: Int) {
        writableDatabase.delete("links", "id=?", arrayOf(id.toString()))
    }
}
