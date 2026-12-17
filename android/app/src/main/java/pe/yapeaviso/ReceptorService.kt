package pe.yapeaviso

import android.app.*
import android.content.*
import android.os.IBinder
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Corre en la tienda: escucha el canal de internet y habla. */
class ReceptorService : Service() {
    @Volatile private var activo = true
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("rx", "Escuchando Yape", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "rx").setContentTitle("Escuchando pagos Yape")
            .setSmallIcon(android.R.drawable.ic_dialog_info).build())
        thread {
            while (activo) {
                try {
                    val c = URL("https://ntfy.sh/${Prefs.topic(this)}/raw").openConnection() as HttpURLConnection
                    c.readTimeout = 0; c.connectTimeout = 10000
                    c.inputStream.bufferedReader().forEachLine { SmsReceiver.procesar(this, it) }
                } catch (e: Exception) { }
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
    }
}
