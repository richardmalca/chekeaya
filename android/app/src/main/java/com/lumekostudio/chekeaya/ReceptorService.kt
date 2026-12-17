package com.lumekostudio.chekeaya

import android.app.*
import android.content.*
import android.os.IBinder
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Corre en la tienda: escucha el canal de internet y habla. */
class ReceptorService : Service() {
    @Volatile private var activo = true
    @Volatile private var generacion = 0                  // cada arranque invalida a los hilos anteriores
    @Volatile private var conexion: HttpURLConnection? = null
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("rx", "Escuchando Yape", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "rx").setContentTitle("Escuchando pagos Yape")
            .setSmallIcon(android.R.drawable.ic_dialog_info).build())
        val g = ++generacion
        conexion?.disconnect()                            // corta la escucha anterior (otro código u otro servidor)
        thread {
            while (activo && g == generacion) {
                try {
                    // Si ya se recibió algo antes, se piden también los avisos que llegaron mientras no había conexión.
                    val desde = Prefs.p(this).getLong("ultimoTiempo", 0L).let { if (it > 0) "?since=$it" else "" }
                    val c = URL("${Prefs.servidor(this)}/${Prefs.topic(this)}/json$desde").openConnection() as HttpURLConnection
                    conexion = c
                    c.readTimeout = 0; c.connectTimeout = 10000
                    c.inputStream.bufferedReader().forEachLine { linea ->
                        val j = try { JSONObject(linea) } catch (e: Exception) { return@forEachLine }
                        if (j.optString("event") != "message") return@forEachLine
                        val t = j.optLong("time")
                        if (t > 0) Prefs.p(this).edit().putLong("ultimoTiempo", t).apply()
                        SmsReceiver.procesar(this, j.optString("message"))
                    }
                } catch (e: Exception) { }
                if (g != generacion) break
                Thread.sleep(5000) // reintenta
            }
        }
        return START_STICKY
    }
    override fun onDestroy() { activo = false }
}

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val sms = android.provider.Telephony.Sms.Intents.getMessagesFromIntent(i)
        procesar(c, sms.joinToString("") { it.messageBody ?: "" })
    }
    companion object {
        fun procesar(c: Context, linea: String) {
            if (Prefs.modo(c) != "receptor") return
            // YAPE|id|nombre|monto[|codigo[|ts]]
            val p = linea.trim().split("|")
            if (p.size < 4 || p[0] != "YAPE") return
            val monto = p[3].toDoubleOrNull() ?: return
            val codigo = p.getOrNull(4)?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) } ?: ""
            val ts = p.getOrNull(5)?.toLongOrNull() ?: System.currentTimeMillis()
            Voz.decir(c, Pago(p[1], p[2], monto, codigo, ts))
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.modo(c) == "receptor") c.startForegroundService(Intent(c, ReceptorService::class.java))
        else EmisorService.sincronizar(c)
    }
}
