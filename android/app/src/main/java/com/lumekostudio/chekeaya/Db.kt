package com.lumekostudio.chekeaya

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper

data class Registro(val id: String, val nombre: String, val monto: Double, val ts: Long, val origen: String, val codigo: String)

/**
 * Historial de pagos en SQLite. El id es único: un aviso que llega por internet y por SMS se guarda una sola vez.
 * En el emisor, [pendiente] marca los pagos que todavía no llegaron al canal (cola de reenvío) y [sms] si ya se avisó por SMS.
 */
class Db private constructor(c: Context) : SQLiteOpenHelper(c, "yape.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE pagos (id TEXT PRIMARY KEY, nombre TEXT NOT NULL, monto REAL NOT NULL, ts INTEGER NOT NULL, origen TEXT NOT NULL, " +
            "codigo TEXT NOT NULL DEFAULT '', pendiente INTEGER NOT NULL DEFAULT 0, sms INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE INDEX idx_pagos_ts ON pagos(ts DESC)")
    }
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) db.execSQL("ALTER TABLE pagos ADD COLUMN codigo TEXT NOT NULL DEFAULT ''")
        if (o < 3) {
            db.execSQL("ALTER TABLE pagos ADD COLUMN pendiente INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE pagos ADD COLUMN sms INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** Guarda el pago. Devuelve false si ya estaba (mismo aviso repetido). */
    fun insertar(p: Pago, origen: String, pendiente: Boolean = false): Boolean {
        val v = ContentValues().apply {
            put("id", p.id); put("nombre", p.nombre); put("monto", p.monto)
            put("ts", p.ts); put("origen", origen); put("codigo", p.codigo); put("pendiente", if (pendiente) 1 else 0)
        }
        val ok = writableDatabase.insertWithOnConflict("pagos", null, v, SQLiteDatabase.CONFLICT_IGNORE) != -1L
        if (ok) Handler(Looper.getMainLooper()).post { alCambiar?.invoke() }
        return ok
    }

    // ---- cola de reenvío (emisor) ----
    fun pendientes(limite: Int = 500): List<Pago> {
        val out = ArrayList<Pago>()
        readableDatabase.rawQuery("SELECT id,nombre,monto,codigo,ts FROM pagos WHERE pendiente=1 AND origen='emisor' ORDER BY ts ASC LIMIT ?",
            arrayOf(limite.toString())).use { c ->
            while (c.moveToNext()) out.add(Pago(c.getString(0), c.getString(1), c.getDouble(2), c.getString(3), c.getLong(4)))
        }
        return out
    }
    fun cantidadPendientes(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM pagos WHERE pendiente=1 AND origen='emisor'", null).use { it.moveToFirst(); it.getInt(0) }
    fun marcarEnviado(id: String) {
        writableDatabase.execSQL("UPDATE pagos SET pendiente=0 WHERE id=?", arrayOf(id))
        Handler(Looper.getMainLooper()).post { alCambiar?.invoke() }          // para que la pantalla quite el "sin enviar"
    }
    fun marcarSms(id: String) { writableDatabase.execSQL("UPDATE pagos SET sms=1 WHERE id=?", arrayOf(id)) }
    fun fueSms(id: String): Boolean =
        readableDatabase.rawQuery("SELECT sms FROM pagos WHERE id=?", arrayOf(id)).use { it.moveToFirst() && it.getInt(0) == 1 }

    fun listar(desde: Long, limite: Int): List<Registro> {
        val out = ArrayList<Registro>()
        readableDatabase.rawQuery("SELECT id,nombre,monto,ts,origen,codigo FROM pagos WHERE ts>=? ORDER BY ts DESC LIMIT ?",
            arrayOf(desde.toString(), limite.toString())).use { c ->
            while (c.moveToNext()) out.add(Registro(c.getString(0), c.getString(1), c.getDouble(2), c.getLong(3), c.getString(4), c.getString(5)))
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
