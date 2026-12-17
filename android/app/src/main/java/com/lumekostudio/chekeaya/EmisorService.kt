package com.lumekostudio.chekeaya

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Corre en el celular con Yape. Su notificación fija ("ChekeaYa está activo") le da a la app permiso del sistema para usar
 * la red en segundo plano (Xiaomi, Samsung y otras marcas la bloquean si no): así los pagos salen solos, sin abrir la app.
 */
class EmisorService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "ChekeaYa activo", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CANAL).setContentTitle("ChekeaYa está activo").setContentText("Enviando tus Yape a la tienda")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(abrir).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(ID, n)
        Enviador.enviarPendientes(this)                   // lo que haya quedado en cola sale ahora
        return START_STICKY
    }

    companion object {
        private const val CANAL = "emisor"; private const val ID = 2
        /** Lo enciende si este celular es Emisor y ya hay código; si no, lo apaga. Nunca lanza error. */
        fun sincronizar(c: Context) {
            try {
                val i = Intent(c, EmisorService::class.java)
                if (Prefs.modo(c) == "emisor" && Prefs.topic(c).length >= 8) c.startForegroundService(i) else c.stopService(i)
            } catch (_: Exception) { }                    // Android 12+ no deja arrancarlo desde segundo plano: se enciende al abrir la app
        }
    }
}
