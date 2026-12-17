package com.lumekostudio.chekeaya

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Un pago recibido.
 * [codigo] es el código de seguridad que Yape también muestra al que pagó (sirve para verificar el pago).
 * [ts] es cuándo llegó el pago, en milisegundos.
 */
data class Pago(
    val id: String, val nombre: String, val monto: Double,
    val codigo: String = "", val ts: Long = System.currentTimeMillis()
)

object Prefs {
    fun p(c: Context) = c.getSharedPreferences("yape", Context.MODE_PRIVATE)
    fun topic(c: Context) = p(c).getString("topic", "") ?: ""
    fun telTienda(c: Context) = p(c).getString("tel", "") ?: ""
    /** Emisor por defecto: así el lector funciona desde el primer momento, sin tener que tocar nada. */
    fun modo(c: Context) = (p(c).getString("modo", "") ?: "").ifEmpty { "emisor" }
    /** Servidor ntfy donde viajan los avisos. Vacío = el público. */
    fun servidor(c: Context) = (p(c).getString("servidor", "") ?: "").ifBlank { Servidor.PREDETERMINADO }
}

/** Lo que dice el encabezado de Pagos. Sin código no hay nada que activar, así que nunca dice "Activo". */
object Cabeceras {
    data class Cabecera(val texto: String, val ok: Boolean, val pideCodigo: Boolean)

    fun de(modo: String, hayCodigo: Boolean, lectorActivo: Boolean, receptorActivo: Boolean): Cabecera = when {
        !hayCodigo -> Cabecera("Falta el código", false, true)
        modo == "emisor" -> if (lectorActivo) Cabecera("Activo", true, false) else Cabecera("Sin activar", false, false)
        else -> if (receptorActivo) Cabecera("Activo", true, false) else Cabecera("Sin activar", false, false)
    }

    fun mensajeDeCodigo(modo: String) =
        if (modo == "emisor") "Genera un código y pégalo en el receptor" else "Pega el código que generó el emisor"
}

object Servidor {
    const val PREDETERMINADO = "https://ntfy.sh"

    /** Quita espacios y la "/" final. Devuelve "" si está vacío (se usa el predeterminado) y null si no empieza con https://. */
    fun normalizar(s: String): String? {
        val t = s.trim().trimEnd('/')
        if (t.isEmpty()) return ""
        return if (Regex("""^https://[^\s/]+(/\S*)?$""").matches(t)) t else null
    }
}

object Parser {
    private val montoRx = Regex("""S/\.?\s?(\d[\d.,]*\d|\d)""")
    private val codigoRx = Regex("""c[óo]d(?:igo|\.)?\s+de\s+seguridad\s*(?:es)?\s*:?\s*(\d{2,8})""", RegexOption.IGNORE_CASE)
    private val nombreRx = listOf(
        Regex("""^(.+?)\s+te\s+(?:envi|yape|hizo|mand)""", RegexOption.IGNORE_CASE),
        Regex("""de\s+([^.]+?)(?:\s+por|\s+S/|$)""", RegexOption.IGNORE_CASE))

    /** "1,250.50", "1.250,50", "0.1" y "3,40" se convierten bien a número. */
    internal fun numero(s: String): Double? {
        val c = s.lastIndexOf(','); val p = s.lastIndexOf('.')
        val t = when {
            c >= 0 && p >= 0 -> if (c > p) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            c >= 0 -> if (s.length - c - 1 <= 2) s.replace(',', '.') else s.replace(",", "")
            else -> s
        }
        return t.toDoubleOrNull()
    }

    /**
     * Devuelve null si la notificación no es un pago recibido.
     * Formato real de Yape: «Confirmación de Pago» / «Jaime Mal* te envió un pago por S/.0.1. El cód. de seguridad es 578».
     */
    fun parse(titulo: String, texto: String, ts: Long = System.currentTimeMillis(), extra: String = ""): Pago? {
        val todo = "$titulo $texto $extra"
        if (!todo.contains("yape", true) && !todo.contains("te envi", true)) return null
        if (todo.contains("yapeaste", true) || todo.contains("enviaste", true)) return null
        val monto = numero(montoRx.find(todo)?.groupValues?.get(1) ?: return null) ?: return null
        val nombre = nombreRx.firstNotNullOfOrNull { it.find(texto)?.groupValues?.get(1)?.trim() } ?: "alguien"
        val codigo = (codigoRx.find(texto) ?: codigoRx.find(extra))?.groupValues?.get(1) ?: ""
        // Cada pago tiene su propio id (según cuándo llegó). Los avisos repetidos se filtran aparte con [Duplicados].
        val id = "y" + ts.toString(36) + Integer.toHexString("$nombre|$monto|$codigo".hashCode()).takeLast(3)
        return Pago(id, nombre.take(40), monto, codigo, ts)
    }
}

/**
 * Yape a veces actualiza o vuelve a publicar la MISMA notificación en un par de segundos.
 * Solo eso se considera repetido: dos pagos iguales (misma persona, mismo monto) con más tiempo de por medio
 * son dos pagos distintos y los dos se avisan.
 */
object Duplicados {
    private const val VENTANA_MS = 8_000L
    private val vistos = HashMap<String, Long>()

    @Synchronized fun repetido(p: Pago, ahora: Long = p.ts): Boolean {
        vistos.entries.removeAll { ahora - it.value > VENTANA_MS }
        val k = "${p.nombre}|${p.monto}|${p.codigo}"
        val antes = vistos[k]; vistos[k] = ahora
        return antes != null && ahora - antes <= VENTANA_MS
    }
    @Synchronized internal fun limpiar() = vistos.clear()
}

/** Guarda en el celular las últimas notificaciones de Yape tal como llegaron, para ver qué texto manda Yape. */
object Diag {
    private const val CLAVE = "diag"; private const val SEP = "\u0001"

    fun registrar(c: Context, titulo: String, texto: String, extra: String, resultado: String) {
        val hora = java.text.SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(java.util.Date())
        val linea = "$hora · $resultado\n$titulo\n$texto" + (if (extra.isNotBlank() && extra != texto) "\n[+] $extra" else "")
        Prefs.p(c).edit().putString(CLAVE, (listOf(linea) + ultimas(c)).take(5).joinToString(SEP)).apply()
    }
    fun ultimas(c: Context): List<String> = (Prefs.p(c).getString(CLAVE, "") ?: "").split(SEP).filter { it.isNotBlank() }
    fun borrar(c: Context) = Prefs.p(c).edit().remove(CLAVE).apply()
}

/** Frases habladas. Son funciones puras para poder probarlas. */
object Frases {
    fun soles(monto: Double): String {
        val cent = Math.round(monto * 100).toInt(); val s = cent / 100; val c = cent % 100
        return when {
            s == 0 -> "$c céntimos"
            c == 0 -> if (s == 1) "1 sol" else "$s soles"
            else -> (if (s == 1) "1 sol" else "$s soles") + " con $c céntimos"
        }
    }

    fun limpio(n: String) = n.replace("*", "").replace(Regex("\\s+"), " ").trim()

    fun pago(p: Pago): String {
        val cod = if (p.codigo.isNotEmpty()) ". Código de seguridad ${p.codigo.toCharArray().joinToString(" ")}" else ""
        return "Recibiste un yape de ${limpio(p.nombre)} de ${soles(p.monto)}$cod"
    }

    /** Cuando llegan muchos de golpe se dice un solo resumen en vez de leerlos todos. */
    fun resumen(pagos: List<Pago>, recuperados: Boolean): String {
        val total = pagos.sumOf { it.monto }
        return (if (recuperados) "Se recuperaron ${pagos.size} yapes" else "Llegaron ${pagos.size} yapes") + " por un total de ${soles(total)}"
    }
}

object Voz {
    private var tts: TextToSpeech? = null
    private var listo = false
    private val cola = ArrayDeque<String>()
    private val vistos = LinkedHashSet<String>()
    private val ui = Handler(Looper.getMainLooper())
    private val lote = ArrayList<Pago>()
    private var ultimaLlegada = 0L
    private var contexto: Context? = null

    private const val RECIENTE_MS = 2 * 60_000L          // más viejo que esto: llegó tarde (se recuperó)
    private const val RACHA_MS = 4_000L                  // pagos con menos tiempo que esto entre sí forman una racha
    private const val SILENCIO_MS = 2_500L               // se espera este silencio antes de resumir una racha
    private const val UMBRAL_RESUMEN = 4                 // desde cuántos pagos se dice un resumen

    fun frase(p: Pago) = Frases.pago(p)

    @Synchronized fun decir(ctx: Context, p: Pago) {
        if (!vistos.add(p.id)) return                    // evita repetir (internet + SMS)
        if (vistos.size > 300) vistos.remove(vistos.first())
        if (!p.id.startsWith("prueba")) Db.get(ctx).insertar(p, "receptor")
        contexto = ctx.applicationContext
        val ahora = System.currentTimeMillis()
        val atrasado = ahora - p.ts > RECIENTE_MS
        // El primero de una racha suena al instante. Los que siguen enseguida (o los que llegaron tarde) se juntan.
        if (!atrasado && lote.isEmpty() && ahora - ultimaLlegada > RACHA_MS) { ultimaLlegada = ahora; hablar(frase(p)); return }
        lote.add(p); ultimaLlegada = ahora
        ui.removeCallbacks(vaciar); ui.postDelayed(vaciar, SILENCIO_MS)
    }

    private val vaciar = Runnable {
        val pagos = synchronized(this) { val l = ArrayList(lote); lote.clear(); l }
        if (pagos.isEmpty()) return@Runnable
        val ahora = System.currentTimeMillis()
        if (pagos.size >= UMBRAL_RESUMEN) hablar(Frases.resumen(pagos, recuperados = pagos.all { ahora - it.ts > RECIENTE_MS }))
        else pagos.forEach { hablar(frase(it)) }
    }

    private fun hablar(f: String) {
        val ctx = contexto ?: return
        if (tts == null) {
            tts = TextToSpeech(ctx) { st ->
                if (st == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("es", "PE"); listo = true
                    while (cola.isNotEmpty()) tts?.speak(cola.removeFirst(), TextToSpeech.QUEUE_ADD, null, null)
                }
            }
        }
        if (listo) tts?.speak(f, TextToSpeech.QUEUE_ADD, null, null) else cola.add(f)
    }
}
