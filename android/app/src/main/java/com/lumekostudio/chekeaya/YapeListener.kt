package com.lumekostudio.chekeaya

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
        fun s(k: String) = ex.getCharSequence(k)?.toString() ?: ""
        val titulo = s("android.title")
        val texto = s("android.bigText").ifBlank { s("android.text") }
        // Por si Yape pone el código de seguridad en otra parte de la notificación
        val lineas = ex.getCharSequenceArray("android.textLines")?.joinToString(" ") ?: ""
        val extra = listOf(s("android.text"), s("android.subText"), s("android.summaryText"), s("android.infoText"), lineas)
            .filter { it.isNotBlank() }.joinToString(" ")

        val pago = Parser.parse(titulo, texto, sbn.postTime, extra)
        if (pago == null) { Diag.registrar(this, titulo, texto, extra, "no es un pago recibido"); return }
        // Yape puede actualizar o republicar la misma notificación en pocos segundos: eso no se repite.
        if (Duplicados.repetido(pago)) { Diag.registrar(this, titulo, texto, extra, "repetida, no se envió"); return }
        Db.get(this).insertar(pago, "emisor")
        Diag.registrar(this, titulo, texto, extra, "enviada · " + (if (pago.codigo.isEmpty()) "sin código" else "código ${pago.codigo}"))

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
