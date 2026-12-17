package pe.yapeaviso

import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telephony.SmsManager
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Corre en el celular con Yape: lee la notificación y la reenvía. */
class YapeListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (Prefs.modo(this) != "emisor") return
        if (!(sbn.packageName.contains("yape", true) || sbn.packageName.contains("bcp", true))) return
        if (System.currentTimeMillis() - sbn.postTime > 10 * 60 * 1000L) return     // aviso viejo: no se reenvía

        val ex = sbn.notification.extras
        val titulo = ex.getCharSequence("android.title")?.toString() ?: ""
        val texto = (ex.getCharSequence("android.bigText") ?: ex.getCharSequence("android.text"))?.toString() ?: ""
        val pago = Parser.parse(titulo, texto, sbn.postTime) ?: return

        // Yape puede actualizar o republicar la misma notificación: si ya se guardó, no se vuelve a enviar.
        if (!Db.get(this).insertar(pago, "emisor")) return

        val msg = listOf("YAPE", pago.id, pago.nombre.replace("|", " "), "%.2f".format(java.util.Locale.US, pago.monto), pago.codigo, pago.ts)
            .joinToString("|")
        thread {
            val ok = try {
                val c = URL("${Prefs.servidor(this)}/${Prefs.topic(this)}").openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true
                c.connectTimeout = 6000; c.readTimeout = 6000
                c.outputStream.use { it.write(msg.toByteArray()) }
                c.responseCode in 200..299
            } catch (e: Exception) { false }
            if (!ok) { // sin internet: respaldo por SMS
                val tel = Prefs.telTienda(this)
                if (tel.isNotBlank() &&
                    checkSelfPermission(android.Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED)
                    SmsManager.getDefault().sendTextMessage(tel, null, msg, null, null)
            }
        }
    }
}
