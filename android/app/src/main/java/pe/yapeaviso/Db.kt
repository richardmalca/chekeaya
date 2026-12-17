package pe.yapeaviso

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper

data class Registro(val id: String, val nombre: String, val monto: Double, val ts: Long, val origen: String)

/** Historial de pagos en SQLite. El id es único: un aviso que llega por internet y por SMS se guarda una sola vez. */
class Db private constructor(c: Context) : SQLiteOpenHelper(c, "yape.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE pagos (id TEXT PRIMARY KEY, nombre TEXT NOT NULL, monto REAL NOT NULL, ts INTEGER NOT NULL, origen TEXT NOT NULL)")
        db.execSQL("CREATE INDEX idx_pagos_ts ON pagos(ts DESC)")
    }
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    fun insertar(p: Pago, origen: String) {
        val v = ContentValues().apply {
            put("id", p.id); put("nombre", p.nombre); put("monto", p.monto)
            put("ts", System.currentTimeMillis()); put("origen", origen)
        }
        val ok = writableDatabase.insertWithOnConflict("pagos", null, v, SQLiteDatabase.CONFLICT_IGNORE) != -1L
        if (ok) Handler(Looper.getMainLooper()).post { alCambiar?.invoke() }
    }

    fun listar(desde: Long, limite: Int): List<Registro> {
        val out = ArrayList<Registro>()
        readableDatabase.rawQuery("SELECT id,nombre,monto,ts,origen FROM pagos WHERE ts>=? ORDER BY ts DESC LIMIT ?",
            arrayOf(desde.toString(), limite.toString())).use { c ->
            while (c.moveToNext()) out.add(Registro(c.getString(0), c.getString(1), c.getDouble(2), c.getLong(3), c.getString(4)))
        }
        return out
    }

    /** Total en soles y cantidad de pagos desde [desde]. */
    fun total(desde: Long): Pair<Double, Int> =
        readableDatabase.rawQuery("SELECT COALESCE(SUM(monto),0), COUNT(*) FROM pagos WHERE ts>=?", arrayOf(desde.toString())).use {
            it.moveToFirst(); Pair(it.getDouble(0), it.getInt(1))
        }

    fun borrarTodo() { writableDatabase.delete("pagos", null, null); Handler(Looper.getMainLooper()).post { alCambiar?.invoke() } }

    companion object {
        @Volatile private var inst: Db? = null
        @Volatile var alCambiar: (() -> Unit)? = null
        fun get(c: Context): Db = inst ?: synchronized(this) { inst ?: Db(c.applicationContext).also { inst = it } }
    }
}
