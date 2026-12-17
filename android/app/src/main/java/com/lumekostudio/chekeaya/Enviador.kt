package com.lumekostudio.chekeaya

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Cola de reenvío del emisor. Cada pago se guarda como pendiente y se envía de a uno, con una pausa,
 * para no saturar el servidor cuando llegan muchos juntos (por ejemplo, al recuperar la conexión).
 * Si no hay internet queda pendiente y se reintenta; además se avisa por SMS una sola vez por pago.
 */
object Enviador {
    private val hilo = Executors.newSingleThreadExecutor()
    @Volatile private var enCurso = false
    private const val PAUSA_MS = 250L
    private const val SMS_POR_TANDA = 10
    private const val PAUSA_SMS_MS = 1_500L

    fun mensaje(p: Pago) = listOf("YAPE", p.id, p.nombre.replace("|", " "), "%.2f".format(Locale.US, p.monto), p.codigo, p.ts).joinToString("|")

    /** Código HTTP, o -1 si no hubo conexión. */
    private fun publicar(c: Context, msg: String): Int = try {
        val con = URL("${Prefs.servidor(c)}/${Prefs.topic(c)}").openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 6000; con.readTimeout = 6000
        con.outputStream.use { it.write(msg.toByteArray()) }
        val codigo = con.responseCode; con.disconnect(); codigo
    } catch (e: Exception) { -1 }

    private fun sms(c: Context, msg: String): Boolean {
        val tel = Prefs.telTienda(c)
        if (tel.isBlank() || c.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false
        return try { @Suppress("DEPRECATION") SmsManager.getDefault().sendTextMessage(tel, null, msg, null, null); true } catch (e: Exception) { false }
    }

    /** Envía todo lo pendiente. Se puede llamar muchas veces: si ya hay una tanda en curso no hace nada. */
    fun enviarPendientes(c: Context) {
        val app = c.applicationContext
        if (enCurso || Prefs.topic(app).isBlank()) return        // sin código no hay a dónde enviar: los pagos quedan en la cola
        enCurso = true
        hilo.execute {
            try {
                val db = Db.get(app)
                var internet = true
                tanda@ while (true) {
                    val lista = db.pendientes()
                    if (lista.isEmpty()) break
                    var progreso = false; var smsEnviados = 0
                    for (p in lista) {
                        if (internet) {
                            val r = publicar(app, mensaje(p))
                            if (r in 200..299) { db.marcarEnviado(p.id); progreso = true; Thread.sleep(PAUSA_MS); continue }
                            if (r == 429) { Thread.sleep(5_000); break@tanda }   // demasiados envíos seguidos: se reintenta más tarde, sin SMS
                            internet = false                                     // sin conexión: se deja de intentar por internet en esta tanda
                        }
                        if (!db.fueSms(p.id) && smsEnviados < SMS_POR_TANDA && sms(app, mensaje(p))) {
                            db.marcarSms(p.id); smsEnviados++; Thread.sleep(PAUSA_SMS_MS)
                        }
                    }
                    if (!progreso) break
                }
            } finally { enCurso = false }
        }
    }
}
