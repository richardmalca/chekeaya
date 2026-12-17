package pe.yapeaviso

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

data class Pago(val id: String, val nombre: String, val monto: Double)

object Prefs {
    fun p(c: Context) = c.getSharedPreferences("yape", Context.MODE_PRIVATE)
    fun topic(c: Context) = p(c).getString("topic", "") ?: ""
    fun telTienda(c: Context) = p(c).getString("tel", "") ?: ""
    fun modo(c: Context) = p(c).getString("modo", "") ?: ""
    fun guardarUltimo(c: Context, pg: Pago) =
        p(c).edit().putString("ultimo", "${pg.nombre}|${pg.monto}|${System.currentTimeMillis()}").apply()
    fun ultimo(c: Context): Triple<String, Double, Long>? {
        val x = (p(c).getString("ultimo", null) ?: return null).split("|")
        if (x.size != 3) return null
        return Triple(x[0], x[1].toDoubleOrNull() ?: return null, x[2].toLongOrNull() ?: return null)
    }
}

object Parser {
    private val montoRx = Regex("""S/\.?\s?(\d+(?:[.,]\d{1,2})?)""")
    private val nombreRx = listOf(
        Regex("""^(.+?)\s+te\s+(?:envi|yape|hizo)""", RegexOption.IGNORE_CASE),
        Regex("""de\s+([^.]+?)(?:\s+por|\s+S/|$)""", RegexOption.IGNORE_CASE))
    /** Devuelve null si la notificación no es un pago recibido. */
    fun parse(titulo: String, texto: String): Pago? {
        val todo = "$titulo $texto"
        if (!todo.contains("yape", true) && !todo.contains("te envi", true)) return null
        if (todo.contains("yapeaste", true) || todo.contains("enviaste", true)) return null
        val m = montoRx.find(todo) ?: return null
        val monto = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val nombre = nombreRx.firstNotNullOfOrNull { it.find(texto)?.groupValues?.get(1)?.trim() } ?: "alguien"
        return Pago(System.currentTimeMillis().toString(36), nombre.take(40), monto)
    }
}

object Voz {
    private var tts: TextToSpeech? = null
    private var listo = false
    private val cola = ArrayDeque<String>()
    private val vistos = LinkedHashSet<String>()

    fun frase(p: Pago): String {
        val cent = Math.round(p.monto * 100).toInt()
        val s = cent / 100; val c = cent % 100
        val m = when {
            s == 0 -> "$c céntimos"
            c == 0 -> if (s == 1) "1 sol" else "$s soles"
            else -> (if (s == 1) "1 sol" else "$s soles") + " con $c céntimos"
        }
        return "Recibiste un yape de ${p.nombre} de $m"
    }

    @Synchronized fun decir(ctx: Context, p: Pago) {
        if (!vistos.add(p.id)) return          // evita repetir (internet + SMS)
        if (!p.id.startsWith("prueba")) Db.get(ctx).insertar(p, "receptor")
        if (vistos.size > 50) vistos.remove(vistos.first())
        val f = frase(p)
        if (tts == null) {
            tts = TextToSpeech(ctx.applicationContext) { st ->
                if (st == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("es", "PE"); listo = true
                    while (cola.isNotEmpty()) tts?.speak(cola.removeFirst(), TextToSpeech.QUEUE_ADD, null, null)
                }
            }
        }
        if (listo) tts?.speak(f, TextToSpeech.QUEUE_ADD, null, null) else cola.add(f)
    }
}
