package com.flight.traffic.data.local.sqlite

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class DatabaseHelper(
    context: Context,
    name: String? = "traffic.db",
) : SQLiteOpenHelper(context.applicationContext, name, null, VERSION) {
    private val assets = context.applicationContext.assets

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) = onUpgrade(db, 0, VERSION)

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        for (step in oldVersion + 1..newVersion) {
            val file = "sql/${step.toString().padStart(3, '0')}.sql"
            val sql = assets.open(file).bufferedReader().use { it.readText() }
            sql.split(';').filter { it.isNotBlank() }.forEach { db.execSQL(it.trim()) }
        }
    }

    private companion object { const val VERSION = 3 }
}
