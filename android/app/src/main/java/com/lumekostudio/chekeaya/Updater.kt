package com.lumekostudio.chekeaya

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Busca versiones nuevas en los Releases de GitHub y las instala desde la propia app. */
object Updater {
    private const val REPO = "richardmalca/chekeaya"
    const val ACCION = "com.lumekostudio.chekeaya.INSTALAR_RESULTADO"

    data class Version(val nombre: String, val url: String, val bytes: Long, val sha256: String?)

    fun actual(c: Context): String = c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"

    internal fun partes(v: String): List<Int> =
        v.trim().trimStart('v', 'V').substringBefore('-').split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    /** true si [remota] es mayor que [actual] (1.10.0 es mayor que 1.9.0). */
    internal fun esMayor(remota: String, actual: String): Boolean {
        val a = partes(remota); val b = partes(actual)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Bloqueante: llamar desde un hilo. Devuelve la versión nueva, o null si ya estás al día. */
    fun buscar(c: Context): Version? {
        val con = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        con.setRequestProperty("Accept", "application/vnd.github+json"); con.setRequestProperty("User-Agent", "ChekeaYa")
        con.connectTimeout = 8000; con.readTimeout = 8000
        if (con.responseCode == 404) return null                    // todavía no hay ningún Release
        val j = JSONObject(con.inputStream.bufferedReader().readText())
        val tag = j.getString("tag_name")
        if (!esMayor(tag, actual(c))) return null
        val assets = j.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.getString("name").endsWith(".apk", true))
                return Version(tag.trimStart('v', 'V'), a.getString("browser_download_url"), a.optLong("size"),
                    a.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
        }
        return null
    }

    /** Avisa a la pantalla si Android no pudo instalar (cancelado por el usuario, firma distinta…). */
    @Volatile var alResultado: ((String) -> Unit)? = null

    fun descargar(c: Context, v: Version, cancelado: () -> Boolean = { false }, progreso: (Int) -> Unit): File {
        val destino = File(c.cacheDir, "actualizacion.apk"); destino.delete()
        val con = URL(v.url).openConnection() as HttpURLConnection
        con.setRequestProperty("User-Agent", "ChekeaYa"); con.connectTimeout = 10000; con.readTimeout = 20000
        val total = if (con.contentLengthLong > 0) con.contentLengthLong else v.bytes
        val md = MessageDigest.getInstance("SHA-256")
        con.inputStream.use { i ->
            destino.outputStream().use { o ->
                val buf = ByteArray(32 * 1024); var leidos = 0L; var n: Int; var ultimo = -1
                while (i.read(buf).also { n = it } >= 0) {
                    if (cancelado()) { destino.delete(); throw IOException("cancelado") }
                    o.write(buf, 0, n); md.update(buf, 0, n); leidos += n
                    if (total > 0) { val p = (leidos * 100 / total).toInt().coerceAtMost(100); if (p != ultimo) { ultimo = p; progreso(p) } }
                }
            }
        }
        if (v.sha256 != null && !md.digest().joinToString("") { "%02x".format(it) }.equals(v.sha256, true)) {
            destino.delete(); throw IOException("El archivo descargado no coincide con el original")
        }
        return destino
    }

    fun puedeInstalar(c: Context) = Build.VERSION.SDK_INT < 26 || c.packageManager.canRequestPackageInstalls()

    fun pedirPermiso(c: Context) = c.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Entrega el APK al instalador de Android. Android pide confirmar; la firma debe ser la de la app instalada. */
    fun instalar(c: Context, apk: File) {
        val pi = c.packageManager.packageInstaller
        val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        pi.openSession(id).use { s ->
            apk.inputStream().use { i -> s.openWrite("chekeaya.apk", 0, apk.length()).use { o -> i.copyTo(o); s.fsync(o) } }
            val intent = Intent(c, InstalarReceiver::class.java).setAction(ACCION)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(c, id, intent, flags).intentSender)
        }
    }
}

class InstalarReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(c: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> {}                       // Android reinicia la app solo
            else -> {
                val msg = if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_FAILURE_ABORTED) "Cancelaste la instalación."
                          else i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Android no pudo instalarla."
                val aviso = Updater.alResultado
                if (aviso != null) aviso(msg) else Toast.makeText(c, "No se pudo actualizar: $msg", Toast.LENGTH_LONG).show()
            }
        }
    }
}
