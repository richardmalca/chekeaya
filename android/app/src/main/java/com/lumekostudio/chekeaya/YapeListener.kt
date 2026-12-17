package com.lumekostudio.chekeaya

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Corre en el celular con Yape: lee la notificación, la guarda y la manda a la cola de reenvío. */
class YapeListener : NotificationListenerService() {
    private val ui = Handler(Looper.getMainLooper())
    private var red: ConnectivityManager.NetworkCallback? = null
    private val reintento = object : Runnable {
        override fun run() { if (Db.get(this@YapeListener).cantidadPendientes() > 0) Enviador.enviarPendientes(this@YapeListener); ui.postDelayed(this, 60_000) }
    }

    override fun onListenerConnected() {
        EmisorService.sincronizar(this)                              // notificación fija: mantiene la red disponible en segundo plano
        Enviador.enviarPendientes(this)                              // por si quedaron pagos sin enviar
        // El aviso de "volvió el internet" es un extra: si falla, el lector NO debe caerse (queda el reintento cada minuto).
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            red = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { Enviador.enviarPendientes(this@YapeListener) }   // volvió el internet
            }.also { cm.registerDefaultNetworkCallback(it) }
        } catch (e: Exception) { red = null }
        ui.removeCallbacks(reintento); ui.postDelayed(reintento, 60_000)
    }

    override fun onListenerDisconnected() {
        ui.removeCallbacks(reintento)
        try { red?.let { (getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it) } } catch (_: Exception) {}
        red = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!(sbn.packageName.contains("yape", true) || sbn.packageName.contains("bcp", true))) return
        if (Prefs.modo(this) != "emisor") {                                          // que quede rastro en Diagnóstico
            val e = sbn.notification.extras
            Diag.registrar(this, e.getCharSequence("android.title")?.toString() ?: "", e.getCharSequence("android.text")?.toString() ?: "", "", "ignorada: este celular está en modo Receptor")
            return
        }
        val ahora = System.currentTimeMillis()
        if (ahora - sbn.postTime > 10 * 60 * 1000L) return                           // aviso viejo: no se reenvía

        val ex = sbn.notification.extras
        fun s(k: String) = ex.getCharSequence(k)?.toString() ?: ""
        val titulo = s("android.title")
        val texto = s("android.bigText").ifBlank { s("android.text") }
        val lineas = ex.getCharSequenceArray("android.textLines")?.joinToString(" ") ?: ""
        val extra = listOf(s("android.text"), s("android.subText"), s("android.summaryText"), s("android.infoText"), lineas)
            .filter { it.isNotBlank() }.joinToString(" ")

        // Hora real del pago, si Yape la pone en la notificación; si no, cuando llegó.
        val w = sbn.notification.`when`
        val ts = if (w > 0 && w <= ahora + 60_000 && w >= ahora - 7 * 86_400_000L) w else sbn.postTime

        val pago = Parser.parse(titulo, texto, ts, extra)
        if (pago == null) { Diag.registrar(this, titulo, texto, extra, "no es un pago recibido"); return }
        if (Duplicados.repetido(pago)) { Diag.registrar(this, titulo, texto, extra, "repetida, no se envió"); return }
        Db.get(this).insertar(pago, "emisor", pendiente = true)
        Diag.registrar(this, titulo, texto, extra, "en cola · " + (if (pago.codigo.isEmpty()) "sin código" else "código ${pago.codigo}"))
        Enviador.enviarPendientes(this)
    }
}
