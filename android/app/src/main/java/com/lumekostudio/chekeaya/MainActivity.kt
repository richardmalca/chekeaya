package com.lumekostudio.chekeaya

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.PathInterpolator
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/** Ícono dibujado a mano (trazo uniforme, sin emojis ni glifos). tipo: 0 pagos, 1 canal, 2 ajustes. */
class Icono(c: Context, private val tipo: Int, private val fondo: Int) : View(c) {
    var color = 0xFF000000.toInt(); set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; strokeCap = Paint.Cap.ROUND }
    override fun onDraw(cv: Canvas) {
        cv.scale(width / 24f, height / 24f)
        p.color = color; p.style = Paint.Style.STROKE
        when (tipo) {
            0 -> { // lista
                for (y in floatArrayOf(6f, 12f, 18f)) { cv.drawLine(9f, y, 20f, y, p); p.style = Paint.Style.FILL; cv.drawCircle(4.5f, y, 1.1f, p); p.style = Paint.Style.STROKE }
            }
            1 -> { // señal / canal
                p.style = Paint.Style.FILL; cv.drawCircle(12f, 12f, 1.9f, p); p.style = Paint.Style.STROKE
                for (r in floatArrayOf(5.5f, 9.5f)) {
                    val o = RectF(12f - r, 12f - r, 12f + r, 12f + r)
                    cv.drawArc(o, -45f, 90f, false, p); cv.drawArc(o, 135f, 90f, false, p)
                }
            }
            else -> { // controles
                cv.drawLine(3f, 7f, 21f, 7f, p); cv.drawLine(3f, 17f, 21f, 17f, p)
                for ((x, y) in listOf(8f to 7f, 16f to 17f)) {
                    p.style = Paint.Style.FILL; p.color = fondo; cv.drawCircle(x, y, 2.6f, p)
                    p.style = Paint.Style.STROKE; p.color = color; cv.drawCircle(x, y, 2.6f, p)
                }
            }
        }
    }
}

class Accion(val nombre: String, val soloConTexto: Boolean = false, val alTocar: (View) -> Unit)

/** Trazos SVG de 24x24: son los mismos dibujos de la vista previa y de la web. */
object Trazos {
    const val CAMPANA = "M6 9a6 6 0 0 1 12 0c0 5 2 6.5 2 6.5H4S6 14 6 9Z M10 19a2 2 0 0 0 4 0"
    const val MENSAJE = "M5 5h14a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1h-8l-4 3.5V16H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1Z"
    const val ESCUDO = "M12 3l7 3v5.5c0 4.2-2.9 7.6-7 9.5-4.1-1.9-7-5.3-7-9.5V6l7-3Z M9 12l2.2 2.2L15.5 10"
    const val CELULAR = "M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z M11 18h2"
    const val ALTAVOZ = "M4 10v4h3.5L12 18V6L7.5 10H4Z M15.5 9a4 4 0 0 1 0 6 M18 6.5a7.5 7.5 0 0 1 0 11"
    const val LLAVE = "M8.5 11.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7Z M11 15l8-8 M16 10l2.5 2.5"
    const val GLOBO = "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Z M3 12h18 M12 3c2.5 2.7 3.5 5.7 3.5 9s-1 6.3-3.5 9c-2.5-2.7-3.5-5.7-3.5-9s1-6.3 3.5-9Z"
    const val TELEFONO = "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2Z"
    const val REGENERAR = "M20 11a8 8 0 0 0-14.5-4M4 5v4h4M4 13a8 8 0 0 0 14.5 4M20 19v-4h-4"
    const val COPIAR = "M9 9h10v11H9Z M5 15V4h10"
    const val ENVIAR = "M4 12l16-8-6 16-3-7-7-1Z"
    const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
    const val ALERTA = "M12 4l9 16H3L12 4Z M12 10v4 M12 17.2v.1"
    const val ONDA = "M3 12h2l2-6 4 12 3-9 2 3h5"
    const val MAS = "M12 5v14M5 12h14"
    const val SOL = "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8Z M12 2v2 M12 20v2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M2 12h2 M20 12h2 M4.9 19.1l1.4-1.4 M17.7 6.3l1.4-1.4"
    const val LUNA = "M20 14.5A8 8 0 0 1 9.5 4 8 8 0 1 0 20 14.5Z"
    const val PAPELERA = "M4 7h16 M9 7V4h6v3 M6 7l1 13h10l1-13 M10 11v6 M14 11v6"
    const val DOC = "M5 4h14v16H5Z M9 9h6 M9 13h6 M9 17h3"
}

/** Ícono a partir de un trazo SVG de 24x24, con trazo redondeado y grosor uniforme. */
class IconoSvg(c: Context, trazo: String, private var color: Int, ancho: Float = 1.8f) : View(c) {
    private val ruta: Path = androidx.core.graphics.PathParser.createPathFromPathData(trazo)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ancho; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    fun pintar(c: Int) { color = c; invalidate() }
    override fun onDraw(cv: Canvas) { cv.scale(width / 24f, height / 24f); p.color = color; cv.drawPath(ruta, p) }
}

/** Barra de progreso con degradado. Determinada (0..1, con animación suave) o indeterminada (franja que recorre). */
class ProgresoBarra(c: Context, private val pista: Int) : View(c) {
    private var mostrado = 0f
    private var indet = false
    private var fase = 0f
    private var anim: android.animation.ValueAnimator? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun poner(v: Float) {
        indet = false
        val t = v.coerceIn(0f, 1f); anim?.cancel()
        anim = android.animation.ValueAnimator.ofFloat(mostrado, t).apply {
            duration = 220; addUpdateListener { mostrado = it.animatedValue as Float; invalidate() }; start()
        }
    }
    fun indeterminada() {
        indet = true; anim?.cancel()
        anim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100; repeatCount = android.animation.ValueAnimator.INFINITE; interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { fase = it.animatedValue as Float; invalidate() }; start()
        }
    }
    override fun onDetachedFromWindow() { anim?.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = h / 2
        val caja = android.graphics.RectF(0f, 0f, w, h)
        p.shader = null; p.color = pista; cv.drawRoundRect(caja, r, r, p)
        p.shader = android.graphics.LinearGradient(0f, 0f, w, 0f, 0xFF8B3DFF.toInt(), 0xFF4F7CFF.toInt(), android.graphics.Shader.TileMode.CLAMP)
        if (indet) {
            val largo = w * 0.35f; val x = (fase * (w + largo)) - largo
            cv.save(); cv.clipPath(Path().apply { addRoundRect(caja, r, r, Path.Direction.CW) })
            cv.drawRoundRect(android.graphics.RectF(x, 0f, x + largo, h), r, r, p); cv.restore()
        } else if (mostrado > 0f) {
            cv.drawRoundRect(android.graphics.RectF(0f, 0f, maxOf(w * mostrado, h), h), r, r, p)
        }
    }
}

class MainActivity : Activity() {
    private var PAPEL = 0; private var INK = 0; private var MUTED = 0; private var HINT = 0
    private var LINE = 0; private var SEG = 0; private var SEGSEL = 0; private var ACENTO = 0
    private var OK = 0; private var FALTA = 0; private var BTN_FONDO = 0; private var BTN_TEXTO = 0
    private var oscuro = false
    private var CARD = 0

    private val INTER by lazy { Typeface.createFromAsset(assets, "fonts/Inter.ttf") }
    private val SALIDA = PathInterpolator(0.23f, 1f, 0.32f, 1f)

    private var modo = "emisor"
    private var rango = 0
    private var tab = 0

    private lateinit var topicField: EditText
    private lateinit var telField: EditText
    private lateinit var servidorField: EditText
    private lateinit var heroLabel: TextView
    private lateinit var heroMonto: TextView
    private lateinit var heroDetalle: TextView
    private lateinit var heroEstado: TextView
    private lateinit var lista: LinearLayout
    private lateinit var bannerCodigo: LinearLayout
    private lateinit var bannerCodigoTxt: TextView
    private lateinit var bannerCodigoBtn: TextView
    private lateinit var bannerUpd: LinearLayout
    private lateinit var bannerTxt: TextView
    private lateinit var bannerBtn: TextView
    private var updEstado: TextView? = null
    private var updBoton: TextView? = null
    private var diagTxt: TextView? = null
    private var nueva: Updater.Version? = null
    private var descargando = false
    private var ultimaBusqueda = 0L
    private val tictac = object : Runnable { override fun run() { if (tab == 0) cargar(); lista.postDelayed(this, 30_000) } }
    private lateinit var telBox: View
    private lateinit var contenedorEstado: LinearLayout
    private val paginas = ArrayList<View>()
    private val navIconos = ArrayList<Icono>()
    private val navTextos = ArrayList<TextView>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun fondo(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun animar() = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

    private fun peso(t: TextView, w: Int) {
        t.typeface = INTER
        if (Build.VERSION.SDK_INT >= 26) t.fontVariationSettings = "'wght' $w"
        t.fontFeatureSettings = "tnum"
    }
    private fun txt(s: String, size: Float, color: Int, w: Int = 400) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); peso(this, w)
    }
    private fun lp(top: Int = 0, h: Int = WRAP_CONTENT) = LinearLayout.LayoutParams(MATCH_PARENT, h).apply { topMargin = dp(top) }
    private fun linea() = View(this).apply { setBackgroundColor(LINE); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 2) }

    private fun presionable(v: View) {
        v.setOnTouchListener { x, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.97f).scaleY(0.97f).setDuration(100).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    x.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(SALIDA).start()
            }
            false
        }
    }

    private fun aplicarPaleta() {
        oscuro = when (Prefs.p(this).getString("tema", "sistema")) {
            "claro" -> false; "oscuro" -> true
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        if (oscuro) {
            PAPEL = 0xFF0E0E10.toInt(); INK = 0xFFF2F1EE.toInt(); MUTED = 0xFFA3A0AB.toInt(); HINT = 0xFF8C8995.toInt()
            LINE = 0xFF2A2A31.toInt(); SEG = 0xFF1C1C21.toInt(); SEGSEL = 0xFF34343C.toInt(); ACENTO = 0xFFC9A0EE.toInt()
            OK = 0xFF4CC38F.toInt(); FALTA = 0xFFE87D63.toInt(); BTN_FONDO = 0xFFF2F1EE.toInt(); BTN_TEXTO = 0xFF0E0E10.toInt(); CARD = 0xFF1B1B20.toInt()
        } else {
            PAPEL = 0xFFF5F3EE.toInt(); INK = 0xFF1A1820.toInt(); MUTED = 0xFF67636F.toInt(); HINT = 0xFF8B8794.toInt()
            LINE = 0xFFE2DED5.toInt(); SEG = 0xFFEAE6DD.toInt(); SEGSEL = 0xFFFFFFFF.toInt(); ACENTO = 0xFF6B2D8C.toInt()
            OK = 0xFF2F7D5B.toInt(); FALTA = 0xFFB4492F.toInt(); BTN_FONDO = 0xFF1A1820.toInt(); BTN_TEXTO = 0xFFFFFFFF.toInt(); CARD = 0xFFFFFFFF.toInt()
        }
        window.statusBarColor = PAPEL; window.navigationBarColor = PAPEL
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            if (oscuro) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    private fun pagina(): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(28), dp(24), dp(28)) }
        val sv = ScrollView(this).apply { setBackgroundColor(PAPEL); isFillViewport = true; addView(col) }
        return sv to col
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        aplicarPaleta()
        modo = Prefs.modo(this).ifEmpty { "emisor" }

        val (svPagos, colPagos) = pagina(); construirPagos(colPagos)
        val (svCanal, colCanal) = pagina(); construirCanal(colCanal)
        val (svAjustes, colAjustes) = pagina(); construirAjustes(colAjustes)
        paginas.addAll(listOf(svPagos, svCanal, svAjustes))

        val contenido = FrameLayout(this)
        paginas.forEach { contenido.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); it.visibility = View.GONE }

        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(PAPEL) }
        raiz.addView(contenido, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        raiz.addView(linea())
        raiz.addView(construirNav(), LinearLayout.LayoutParams(MATCH_PARENT, dp(64)))
        setContentView(raiz)

        tab = if (Prefs.p(this).getBoolean("reabrir", false)) Prefs.p(this).getInt("tab", 0) else 0
        Prefs.p(this).edit().putBoolean("reabrir", false).apply()
        seleccionar(tab, animado = false)
        cargar(); refrescarEstado(); refrescarCanal()

        if (animar()) for (i in 0 until colPagos.childCount) colPagos.getChildAt(i).apply {
            alpha = 0f; translationY = dp(10).toFloat()
            animate().alpha(1f).translationY(0f).setStartDelay(i * 40L).setDuration(300).setInterpolator(SALIDA).start()
        }
    }

    // ---------- Navegación inferior ----------
    private fun construirNav(): LinearLayout {
        val nav = LinearLayout(this).apply { setBackgroundColor(PAPEL) }
        val nombres = listOf("Pagos", "Canal", "Ajustes")
        nombres.forEachIndexed { i, n ->
            val item = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setOnClickListener { seleccionar(i) } }
            val ic = Icono(this, i, PAPEL); navIconos.add(ic)
            val t = txt(n, 11f, MUTED, 500); navTextos.add(t)
            item.addView(ic, LinearLayout.LayoutParams(dp(24), dp(24)))
            item.addView(t, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(4) })
            presionable(item)
            nav.addView(item, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        }
        return nav
    }

    private fun seleccionar(i: Int, animado: Boolean = true) {
        if (::topicField.isInitialized && tab == 1 && i != 1) guardar(silencioso = true)
        val anterior = tab; tab = i
        navIconos.forEachIndexed { k, ic -> ic.color = if (k == i) INK else MUTED }
        navTextos.forEachIndexed { k, t -> t.setTextColor(if (k == i) INK else MUTED); peso(t, if (k == i) 600 else 500) }
        paginas.forEachIndexed { k, p ->
            if (k == i) {
                p.visibility = View.VISIBLE
                if (animado && animar() && k != anterior) {
                    p.alpha = 0f; p.translationY = dp(8).toFloat()
                    p.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(SALIDA).start()
                } else { p.alpha = 1f; p.translationY = 0f }
            } else { p.animate().cancel(); p.visibility = View.GONE }
        }
        if (i == 0) { cargar(); refrescarEstado() }
        if (i == 1) refrescarCanal()
        if (i == 2) refrescarDiag()
    }

    // ---------- Pestaña Pagos ----------
    private fun construirPagos(col: LinearLayout) {
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(txt("ChekeaYa", 19f, INK, 600).apply { letterSpacing = -0.02f }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        heroEstado = txt("", 13f, MUTED, 600)
        top.addView(heroEstado)
        col.addView(top)

        // Aviso cuando todavía no hay código: es el primer paso para que algo funcione
        bannerCodigo = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE; setPadding(dp(14), dp(14), dp(14), dp(14))
            background = fondoMal()
        }
        bannerCodigoTxt = txt("", 15f, INK, 500)
        bannerCodigoBtn = txt("Generar", 14f, 0xFFFFFFFF.toInt(), 600).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), dp(10), dp(16), dp(10)); background = fondoPrimario(12)
            setOnClickListener { accionDeCodigo() }; presionable(this)
        }
        bannerCodigo.addView(tileMal(Trazos.LLAVE), LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(12) })
        bannerCodigo.addView(bannerCodigoTxt, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }); bannerCodigo.addView(bannerCodigoBtn)
        col.addView(bannerCodigo, lp(top = 20))

        bannerUpd = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE; setPadding(dp(14), dp(14), dp(14), dp(14))
            background = fondoAcento()
        }
        bannerTxt = txt("", 15f, INK, 500)
        bannerBtn = txt("Actualizar", 14f, 0xFFFFFFFF.toInt(), 600).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), dp(10), dp(16), dp(10)); background = fondoPrimario(12)
            setOnClickListener { actualizarApp() }; presionable(this)
        }
        bannerUpd.addView(tileAcento(Trazos.REGENERAR), LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(12) })
        bannerUpd.addView(bannerTxt, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }); bannerUpd.addView(bannerBtn)
        col.addView(bannerUpd, lp(top = 20))

        val totalCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(26), dp(4), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(ACENTO and 0x00FFFFFF, (ACENTO and 0x00FFFFFF) or 0x26000000, ACENTO and 0x00FFFFFF))
        }
        heroLabel = txt("", 13f, MUTED, 600).apply { letterSpacing = 0.06f }
        totalCard.addView(heroLabel, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = dp(16) })
        heroMonto = txt("", 64f, INK, 600).apply { includeFontPadding = false; letterSpacing = -0.045f; fontFeatureSettings = "tnum" }
        totalCard.addView(heroMonto, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(8); leftMargin = dp(16) })
        heroDetalle = txt("", 14f, MUTED)
        totalCard.addView(heroDetalle, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(12); leftMargin = dp(16); bottomMargin = dp(10) })
        col.addView(totalCard, lp(top = 14))

        col.addView(segmentado(listOf("Hoy", "7 días", "Todo"), rango) { rango = it; cargar() }, lp(top = 22))
        lista = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(lista, lp(top = 10))
    }

    private fun inicioHoy(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun fecha(ts: Long): String {
        val hoy = inicioHoy(); val hora = SimpleDateFormat("HH:mm", Locale("es", "PE")).format(Date(ts))
        return when {
            ts >= hoy -> "Hoy $hora"
            ts >= hoy - 86_400_000L -> "Ayer $hora"
            else -> SimpleDateFormat("d MMM", Locale("es", "PE")).format(Date(ts)) + " $hora"
        }
    }

    /** "hace 1 minuto", "hace 3 horas", y pasadas unas horas: "Hoy 09:30", "Ayer 18:02", "12 dic 14:10". */
    private fun cuando(ts: Long): String {
        val d = System.currentTimeMillis() - ts
        val min = maxOf(d / 60_000, 1)
        return when {
            d < 45_000 -> "hace unos segundos"
            d < 3_600_000L -> "hace $min ${if (min == 1L) "minuto" else "minutos"}"
            d < 6 * 3_600_000L -> { val h = d / 3_600_000; "hace $h ${if (h == 1L) "hora" else "horas"}" }
            else -> fecha(ts)
        }
    }

    private fun soles(m: Double): CharSequence =
        SpannableString("S/ " + String.format(Locale.US, "%.2f", m)).apply {
            setSpan(RelativeSizeSpan(0.45f), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(MUTED), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)          // "S/" en segundo plano
            val punto = length - 3
            setSpan(RelativeSizeSpan(0.62f), punto, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)    // los céntimos pesan menos
            setSpan(ForegroundColorSpan(MUTED), punto, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

    private var ultimoRangoAnimado = -1

    private fun etiquetaDia(ts: Long): String {
        val hoy = inicioHoy()
        return when {
            ts >= hoy -> "Hoy"
            ts >= hoy - 86_400_000L -> "Ayer"
            else -> SimpleDateFormat("d 'de' MMMM", Locale("es", "PE")).format(Date(ts))
        }
    }

    /** Círculo con las iniciales del cliente, en un tono suave del acento. */
    private fun avatar(nombre: String): FrameLayout {
        val ini = nombre.split(" ").filter { it.isNotBlank() }.take(2).map { it.first().uppercaseChar() }.joinToString("").ifEmpty { "?" }
        return FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor((ACENTO and 0x00FFFFFF) or 0x2E000000) }
            addView(txt(ini, 14f, ACENTO, 600), FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        }
    }

    private fun cargar() {
        if (!::lista.isInitialized) return
        val desde = when (rango) { 0 -> inicioHoy(); 1 -> System.currentTimeMillis() - 7 * 86_400_000L; else -> 0L }
        val db = Db.get(this)
        val (total, n) = db.total(desde)
        val pagos = db.listar(desde, 100)
        heroLabel.text = arrayOf("Hoy", "Últimos 7 días", "Total")[rango]
        heroMonto.setTextColor(if (n > 0) INK else HINT)
        heroMonto.text = soles(total)
        heroDetalle.text = if (n == 0) ""
        else "$n ${if (n == 1) "pago" else "pagos"}  ·  último ${cuando(pagos.first().ts).lowercase()}"
        lista.removeAllViews()
        val animarEntrada = animar() && ultimoRangoAnimado != rango
        ultimoRangoAnimado = rango
        var diaPrevio = ""
        pagos.forEachIndexed { i, r ->
            val dia = etiquetaDia(r.ts)
            if (dia != diaPrevio) {
                diaPrevio = dia
                lista.addView(txt(dia, 12f, MUTED, 600).apply { letterSpacing = 0.04f }, lp(top = if (i == 0) 8 else 24))
            }
            val f = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(13), 0, dp(13)) }
            f.addView(avatar(r.nombre), LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(14) })
            val izq = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            izq.addView(txt(r.nombre, 16f, INK, 500))
            izq.addView(txt(cuando(r.ts) + (if (r.codigo.isNotEmpty()) "  ·  código ${r.codigo}" else ""), 13f, MUTED), lp(top = 2))
            f.addView(izq, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            f.addView(txt("S/ " + String.format(Locale.US, "%.2f", r.monto), 17f, INK, 600).apply { fontFeatureSettings = "tnum" })
            lista.addView(f)
            if (pagos.getOrNull(i + 1)?.let { etiquetaDia(it.ts) == dia } == true) lista.addView(linea())   // línea fina solo entre filas del mismo día
            if (animarEntrada) {
                f.alpha = 0f; f.translationY = dp(8).toFloat()
                f.animate().alpha(1f).translationY(0f).setStartDelay(minOf(i, 8) * 30L).setDuration(260).setInterpolator(SALIDA).start()
            }
        }
    }

    private fun refrescarEstado() {
        if (!::heroEstado.isInitialized) return
        val c = Cabeceras.de(modo, Prefs.topic(this).length >= 8, listenerActivo(), Prefs.modo(this) == "receptor")
        heroEstado.text = "● ${c.texto}"
        heroEstado.setTextColor(if (c.ok) OK else FALTA)
        heroEstado.setOnClickListener(null); heroEstado.isClickable = false
        val sinEnviar = if (modo == "emisor") Db.get(this).cantidadPendientes() else 0
        if (sinEnviar > 0) {                                   // hay Yape guardados que todavía no llegaron al canal
            heroEstado.text = "● $sinEnviar sin enviar"; heroEstado.setTextColor(FALTA)
            heroEstado.setOnClickListener { Enviador.enviarPendientes(this); snack("Enviando…") }
            presionable(heroEstado)
        }
        bannerCodigo.visibility = if (c.pideCodigo) View.VISIBLE else View.GONE
        bannerCodigoTxt.text = Cabeceras.mensajeDeCodigo(modo)
        bannerCodigoBtn.text = if (modo == "emisor") "Generar" else "Ir a Canal"
    }

    // ---------- Pestaña Canal ----------
    private fun construirCanal(c: LinearLayout) {
        c.addView(txt("Canal", 28f, INK, 600).apply { letterSpacing = -0.03f })

        contenedorEstado = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(contenedorEstado, lp(top = 18))

        c.addView(txt("Modo de este celular", 12f, MUTED, 500), lp(top = 24))
        c.addView(segmentado(listOf("Emisor", "Receptor"), if (modo == "emisor") 0 else 1, listOf(Trazos.CELULAR, Trazos.ALTAVOZ)) {
            modo = if (it == 0) "emisor" else "receptor"; refrescarCanal(); refrescarEstado()
        }, lp(top = 8))

        topicField = EditText(this)
        c.addView(campoCodigo(), lp(top = 22))
        telField = EditText(this).apply { inputType = InputType.TYPE_CLASS_PHONE }
        telBox = campoIcono("Teléfono de la tienda (SMS de respaldo)", telField, Prefs.telTienda(this), "+51 999 888 777", Trazos.TELEFONO)
        c.addView(telBox, lp(top = 18))

        servidorField = EditText(this).apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
        c.addView(campoIcono("Servidor de avisos", servidorField, Prefs.p(this).getString("servidor", "") ?: "", Servidor.PREDETERMINADO, Trazos.GLOBO), lp(top = 18))
    }

    /** Arma la tarjeta de estado y las dos tarjetas de permisos según el modo y lo que ya esté activado. */
    private fun refrescarCanal() {
        if (!::contenedorEstado.isInitialized) return
        telBox.visibility = if (modo == "emisor") View.VISIBLE else View.GONE
        contenedorEstado.removeAllViews()
        val emisor = modo == "emisor"
        val hayCodigo = Prefs.topic(this).length >= 8
        val smsOk = permiso(if (emisor) Manifest.permission.SEND_SMS else Manifest.permission.RECEIVE_SMS)
        val principalOk = if (emisor) listenerActivo() else Prefs.modo(this) == "receptor"
        val todo = hayCodigo && principalOk && smsOk

        contenedorEstado.addView(hero(hayCodigo, todo, emisor))
        val izq = if (emisor) tarjetaEstado(Trazos.CAMPANA, "Notificaciones", principalOk) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                  else tarjetaEstado(Trazos.ONDA, "Escuchando", principalOk) { activar() }
        val der = tarjetaEstado(Trazos.MENSAJE, "SMS", smsOk) {
            requestPermissions(if (emisor) arrayOf(Manifest.permission.SEND_SMS) else arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val fila = LinearLayout(this)
        fila.addView(izq, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        fila.addView(der, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { leftMargin = dp(6) })
        contenedorEstado.addView(fila, lp(top = 12))
    }

    // ---------- Piezas visuales: degradados e íconos ----------
    private fun degradado(c1: Int, c2: Int, radio: Int, borde: Int? = null, orient: GradientDrawable.Orientation = GradientDrawable.Orientation.TL_BR) =
        GradientDrawable(orient, intArrayOf(c1, c2)).apply { cornerRadius = dp(radio).toFloat(); if (borde != null) setStroke(dp(1), borde) }

    private fun fondoOk() = degradado(0x384CC38F, 0x0D4CC38F, 20, 0x594CC38F)
    private fun fondoMal() = degradado(0x3DE87D63, 0x0FE87D63, 20, 0x61E87D63)
    private fun fondoAcento() = degradado(0x3D8B3DFF, 0x1700E0C6, 20, 0x59C9A0EE)
    private fun fondoPrimario(r: Int) = degradado(0xFF8B3DFF.toInt(), 0xFF4F7CFF.toInt(), r, null, GradientDrawable.Orientation.LEFT_RIGHT)

    private fun icono(trazo: String, color: Int, tam: Int = 22, ancho: Float = 1.8f) =
        IconoSvg(this, trazo, color, ancho).also { it.layoutParams = LinearLayout.LayoutParams(dp(tam), dp(tam)) }

    private fun tile(trazo: String, c1: Int, c2: Int): FrameLayout = FrameLayout(this).apply {
        background = degradado(c1, c2, 13)
        addView(IconoSvg(this@MainActivity, trazo, 0xFFFFFFFF.toInt(), 1.8f), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
    }
    private fun tileOk(t: String) = tile(t, 0xFF5BD6A3.toInt(), 0xFF2E9E72.toInt())
    private fun tileMal(t: String) = tile(t, 0xFFF6A58B.toInt(), 0xFFD2583A.toInt())
    private fun tileAcento(t: String) = tile(t, 0xFFA86BE8.toInt(), 0xFF5B2BC4.toInt())

    private fun pastilla(texto: String, trazo: String, primaria: Boolean = false, alTocar: () -> Unit): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), 0, dp(14), 0)
        background = if (primaria) fondoPrimario(12) else fondo(SEG, 12)
        val col = if (primaria) 0xFFFFFFFF.toInt() else INK
        addView(icono(trazo, col, 18, 2f)); addView(txt(texto, 13f, col, 600).apply { setPadding(dp(7), 0, 0, 0) })
        setOnClickListener { alTocar() }; presionable(this)
        layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, dp(38))
    }

    private fun hero(hayCodigo: Boolean, todo: Boolean, emisor: Boolean): LinearLayout {
        val h = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16)); background = if (todo) fondoOk() else fondoMal() }
        val (t, titulo, sub) = when {
            !hayCodigo -> Triple(tileMal(Trazos.LLAVE), "Falta el código", if (emisor) "Genera uno para empezar" else "Pega el del emisor")
            todo -> Triple(tileOk(Trazos.ESCUDO), "Todo listo", if (emisor) "Emisor activo" else "Receptor activo")
            else -> Triple(tileMal(Trazos.ALERTA), "Falta un paso", if (emisor) "Activa los permisos" else "Activa el receptor")
        }
        h.addView(t)
        val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tx.addView(txt(titulo, 17f, INK, 600)); tx.addView(txt(sub, 13f, MUTED), lp(top = 2))
        h.addView(tx, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { leftMargin = dp(14) })
        when {
            !hayCodigo -> h.addView(pastilla("Generar", Trazos.MAS, primaria = true) { generarCodigo() })
            todo && emisor -> h.addView(pastilla("Probar", Trazos.ENVIAR) { probar() })
            !todo && !emisor -> h.addView(pastilla("Activar", Trazos.CHECK, primaria = true) { activar() })
        }
        return h
    }

    private fun tarjetaEstado(trazo: String, titulo: String, ok: Boolean, alTocar: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
        background = if (ok) fondoOk() else fondoMal()
        addView(if (ok) tileOk(trazo) else tileMal(trazo))
        addView(txt(titulo, 13f, MUTED, 500), lp(top = 12))
        val fila = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL }
        val col = if (ok) OK else FALTA
        if (ok) fila.addView(icono(Trazos.CHECK, col, 16, 2.4f))
        fila.addView(txt(if (ok) "Listo" else "Activar", 16f, col, 600).apply { if (ok) setPadding(dp(6), 0, 0, 0) })
        addView(fila, lp(top = 2))
        if (!ok) { setOnClickListener { alTocar() }; presionable(this) }
    }

    private fun campoIcono(etiqueta: String, e: EditText, valor: String, hint: String, trazo: String): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(txt(etiqueta, 12f, MUTED, 500))
        val fila = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), 0, dp(14), 0); background = fondo(SEG, 16) }
        fila.addView(icono(trazo, MUTED, 20))
        e.apply {
            setText(valor); this.hint = hint; setHintTextColor(HINT); setTextColor(INK); textSize = 16f; peso(this, 400)
            background = null; setSingleLine(); setPadding(dp(12), dp(15), 0, dp(15)); highlightColor = (ACENTO and 0x00FFFFFF) or 0x44000000
        }
        fila.addView(e, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        box.addView(fila, lp(top = 8))
        return box
    }

    // ---------- Pestaña Ajustes ----------
    /** Fila en tarjeta con ícono a la izquierda, título (y detalle opcional) y algo a la derecha. */
    private fun filaTarjeta(ico: View, titulo: String, color: Int = INK, detalle: TextView? = null, derecha: View? = null, alTocar: (() -> Unit)? = null): LinearLayout {
        val f = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(14), dp(16), dp(14)); background = fondo(SEG, 18) }
        f.addView(ico, LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(14) })
        val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tx.addView(txt(titulo, 15f, color, 600)); detalle?.let { tx.addView(it, lp(top = 2)) }
        f.addView(tx, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        derecha?.let { f.addView(it) }
        if (alTocar != null) { f.setOnClickListener { alTocar() }; presionable(f) }
        return f
    }

    private fun construirAjustes(c: LinearLayout) {
        c.addView(txt("Ajustes", 28f, INK, 600).apply { letterSpacing = -0.03f })

        c.addView(txt("Apariencia", 12f, MUTED, 500), lp(top = 24))
        val idx = when (Prefs.p(this).getString("tema", "sistema")) { "claro" -> 1; "oscuro" -> 2; else -> 0 }
        c.addView(segmentado(listOf("Sistema", "Claro", "Oscuro"), idx, listOf(Trazos.CELULAR, Trazos.SOL, Trazos.LUNA)) {
            Prefs.p(this).edit().putString("tema", arrayOf("sistema", "claro", "oscuro")[it]).putBoolean("reabrir", true).putInt("tab", 2).apply()
            guardar(silencioso = true); recreate()
        }, lp(top = 8))

        c.addView(txt("Historial", 12f, MUTED, 500), lp(top = 26))
        c.addView(filaTarjeta(tileMal(Trazos.PAPELERA), "Borrar historial de pagos", FALTA) {
            modal("¿Borrar el historial?", "Se eliminarán todos los pagos guardados en este celular. No se puede deshacer.", "Borrar", peligro = true) {
                Db.get(this).borrarTodo(); Diag.borrar(this); refrescarDiag(); snack("Historial borrado")
            }
        }, lp(top = 8))

        c.addView(txt("Actualizaciones", 12f, MUTED, 500), lp(top = 26))
        updEstado = txt("Instalada", 13f, MUTED, 500)
        c.addView(filaTarjeta(tileAcento(Trazos.ESCUDO), "Versión ${Updater.actual(this)}", detalle = updEstado), lp(top = 8))
        updBoton = txt("Buscar actualizaciones", 15f, 0xFFFFFFFF.toInt(), 600).apply {
            gravity = Gravity.CENTER; background = fondoPrimario(14); setOnClickListener { if (nueva != null) actualizarApp() else buscarActualizacion(true) }
        }.also { presionable(it); c.addView(it, lp(top = 10, h = dp(48))) }

        c.addView(txt("Diagnóstico", 12f, MUTED, 500), lp(top = 26))
        diagTxt = txt("", 13f, MUTED).apply { setTextIsSelectable(true) }
        c.addView(filaTarjeta(tileAcento(Trazos.DOC), "Última notificación de Yape", detalle = diagTxt), lp(top = 8))
        c.addView(filaTarjeta(tileAcento(Trazos.COPIAR), "Copiar las últimas notificaciones", ACENTO) { copiarDiagnostico() }, lp(top = 10))
    }

    // ---------- Controles ----------
    private fun segmentado(etiquetas: List<String>, inicial: Int, iconos: List<String>? = null, alCambiar: (Int) -> Unit): FrameLayout {
        val alto = if (iconos != null) 44 else 40
        val c = FrameLayout(this).apply { background = fondo(SEG, if (iconos != null) 16 else 14); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        val ind = View(this).apply { background = fondo(SEGSEL, if (iconos != null) 12 else 10) }
        c.addView(ind, FrameLayout.LayoutParams(dp(60), dp(alto)))
        val fila = LinearLayout(this)
        val txts = ArrayList<TextView>(); val icos = ArrayList<IconoSvg?>()
        var sel = inicial
        fun pintar(animado: Boolean) {
            txts.forEachIndexed { i, t -> val col = if (i == sel) INK else MUTED; t.setTextColor(col); icos[i]?.pintar(col) }
            c.post {
                val w = (c.width - dp(8)) / etiquetas.size
                ind.layoutParams = FrameLayout.LayoutParams(w, dp(alto))
                val x = (w * sel).toFloat()
                if (animado && animar()) ind.animate().translationX(x).setDuration(220).setInterpolator(SALIDA).start()
                else ind.translationX = x
            }
        }
        etiquetas.forEachIndexed { i, e ->
            val tab = LinearLayout(this).apply { gravity = Gravity.CENTER; presionable(this) }
            val ic = iconos?.getOrNull(i)?.let { IconoSvg(this@MainActivity, it, MUTED, 1.8f) }
            if (ic != null) tab.addView(ic, LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) })
            val t = txt(e, 14f, MUTED, 500); tab.addView(t)
            txts.add(t); icos.add(ic)
            fila.addView(tab, LinearLayout.LayoutParams(0, dp(alto), 1f))
            tab.setOnClickListener { if (sel != i) { sel = i; pintar(true); alCambiar(i) } }
        }
        c.addView(fila, FrameLayout.LayoutParams(MATCH_PARENT, dp(alto)))
        pintar(false)
        return c
    }

    private fun campo(etiqueta: String, e: EditText, valor: String, hint: String, acciones: List<Accion> = emptyList()): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(txt(etiqueta, 12f, MUTED, 500))
        val fila = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        e.apply {
            letterSpacing = 0.02f; setText(valor); this.hint = hint; setHintTextColor(HINT); setTextColor(INK); textSize = 17f; peso(this, 400)
            background = null; setSingleLine(); setPadding(0, dp(8), 0, dp(10)); highlightColor = (ACENTO and 0x00FFFFFF) or 0x44000000
        }
        fila.addView(e, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val vistas = acciones.map { a ->
            txt(a.nombre, 14f, ACENTO, 600).apply { setPadding(dp(14), dp(8), 0, dp(8)); presionable(this); setOnClickListener { a.alTocar(this) } }
                .also { fila.addView(it) }
        }
        fun ajustar() = acciones.forEachIndexed { i, a -> vistas[i].visibility = if (a.soloConTexto && e.text.isNullOrBlank()) View.GONE else View.VISIBLE }
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = ajustar()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        ajustar()
        box.addView(fila); box.addView(linea())
        return box
    }

    /** El código arriba, en una tarjeta con degradado; debajo, Generar/Regenerar y Copiar, con íconos. */
    private fun campoCodigo(): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(txt("Código del canal", 12f, MUTED, 500))
        val e = topicField
        e.apply {
            setText(Prefs.topic(this@MainActivity)); hint = "yape-xxxx-xxxx-xxxx"; setHintTextColor(HINT); setTextColor(INK)
            peso(this, 600); letterSpacing = 0.03f; background = null; setSingleLine(); setPadding(0, 0, 0, 0)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            highlightColor = (ACENTO and 0x00FFFFFF) or 0x44000000
            if (Build.VERSION.SDK_INT >= 26) setAutoSizeTextTypeUniformWithConfiguration(13, 22, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            else textSize = 18f
        }
        val bloque = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16)); background = fondoAcento() }
        bloque.addView(tileAcento(Trazos.LLAVE))
        bloque.addView(e, LinearLayout.LayoutParams(0, dp(36), 1f).apply { leftMargin = dp(14) })
        box.addView(bloque, lp(top = 8))

        fun boton(t: String, trazo: String, primaria: Boolean): Pair<LinearLayout, TextView> {
            val col = if (primaria) 0xFFFFFFFF.toInt() else INK
            val tv = txt(t, 15f, col, 600).apply { setPadding(dp(8), 0, 0, 0) }
            val b = LinearLayout(this).apply {
                gravity = Gravity.CENTER; presionable(this)
                background = if (primaria) fondoPrimario(14) else fondo(SEG, 14)
                addView(icono(trazo, col, 18, 2f)); addView(tv)
            }
            return b to tv
        }
        val (generar, generarTxt) = boton("Generar", Trazos.REGENERAR, true)
        val (copiar, copiarTxt) = boton("Copiar", Trazos.COPIAR, false)
        val fila = LinearLayout(this)
        fila.addView(generar, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) })
        fila.addView(copiar, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(6) })
        box.addView(fila, lp(top = 10))

        generar.setOnClickListener { pedirGenerar() }
        copiar.setOnClickListener { copiarCodigo(copiarTxt) }
        fun ajustar() {
            val vacio = e.text.isNullOrBlank(); copiar.alpha = if (vacio) 0.4f else 1f; copiar.isEnabled = !vacio
            generarTxt.text = if (vacio) "Generar" else "Regenerar"
        }
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = ajustar()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        ajustar()
        return box
    }

    /** Código bonito y legible: yape-k7m2-9xq4-hn3p (12 caracteres al azar, generador seguro). */
    private fun nuevoCodigo(): String {
        val abc = "abcdefghjkmnpqrstuvwxyz23456789"; val r = java.security.SecureRandom()
        return "yape-" + (1..3).joinToString("-") { (1..4).map { abc[r.nextInt(abc.length)] }.joinToString("") }
    }

    private fun copiarCodigo(boton: TextView) {
        val codigo = topicField.text.toString().trim(); if (codigo.isEmpty()) return
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Código del canal", codigo))
        boton.text = "Copiado"; boton.setTextColor(OK)
        boton.postDelayed({ boton.text = "Copiar"; boton.setTextColor(INK) }, 1600)
    }

    // ---------- Lógica ----------
    private fun permiso(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun listenerActivo() =
        (Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: "").contains(packageName)

    private fun guardar(silencioso: Boolean = false): Boolean {
        if (!::topicField.isInitialized) return false
        val t = topicField.text.toString().trim()
        if (t.length < 8) {
            if (!silencioso) snack("El código debe tener 8 o más letras o números")
            return false
        }
        val servidor = Servidor.normalizar(servidorField.text.toString())
        if (servidor == null) {
            if (!silencioso) snack("El servidor debe empezar con https://")
            return false
        }
        val antes = Prefs.servidor(this) + "|" + Prefs.topic(this)
        Prefs.p(this).edit().putString("topic", t).putString("tel", telField.text.toString().trim())
            .putString("servidor", servidor).putString("modo", modo).apply()
        // Si cambió el código o el servidor, el receptor deja de escuchar el canal anterior y escucha el nuevo.
        if (antes != Prefs.servidor(this) + "|" + Prefs.topic(this)) Prefs.p(this).edit().remove("ultimoTiempo").apply()
        EmisorService.sincronizar(this)
        if (antes != Prefs.servidor(this) + "|" + Prefs.topic(this) && modo == "receptor")
            try { startForegroundService(Intent(this, ReceptorService::class.java)) } catch (_: Exception) {}
        return true
    }

    private fun activar() {
        if (!guardar()) return
        if (modo == "emisor") {
            activarEmisorAuto()
        } else {
            requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS), 2)
            startForegroundService(Intent(this, ReceptorService::class.java))
            Voz.decir(this, Pago("prueba" + System.nanoTime(), "Juan Pérez", 3.40))
        }
        refrescarEstado(); refrescarCanal()
    }

    private fun probar() {
        if (!guardar()) return
        val msg = "YAPE|prueba${System.currentTimeMillis().toString(36)}|Juan Pérez|3.40"
        val t = Prefs.topic(this)
        thread {
            val ok = try {
                val c = URL("${Prefs.servidor(this)}/$t").openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 6000; c.readTimeout = 6000
                c.outputStream.use { it.write(msg.toByteArray()) }; c.responseCode in 200..299
            } catch (e: Exception) { false }
            runOnUiThread { snack(if (ok) "Prueba enviada" else "Sin internet: no se pudo enviar") }
        }
    }

    /** Banner de Pagos: emisor genera el código; receptor va a donde se pega. */
    private fun accionDeCodigo() {
        if (modo == "emisor") generarCodigo()
        seleccionar(1)
    }

    /** Si ya hay código, regenerarlo deja de funcionar el anterior en todos los receptores: se pide confirmar. */
    private fun pedirGenerar() {
        if (topicField.text.isNullOrBlank()) generarCodigo()
        else modal("¿Regenerar el código?", "El código actual dejará de funcionar. Tendrás que pegar el nuevo en el receptor.", "Regenerar", peligro = true) { generarCodigo() }
    }

    private fun generarCodigo() {
        val codigo = nuevoCodigo(); topicField.setText(codigo)
        if (animar()) { topicField.alpha = 0f; topicField.translationY = dp(6).toFloat(); topicField.animate().alpha(1f).translationY(0f).setDuration(260).setInterpolator(SALIDA).start() }
        guardar(silencioso = true)
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Código del canal", codigo))
        snack("Código generado y copiado: pégalo en el receptor")
        refrescarEstado(); refrescarCanal()
        if (modo == "emisor") activarEmisorAuto()
    }

    /** El emisor se activa solo. Lo único que Android no deja hacer por la app es encender "Acceso a notificaciones". */
    private fun activarEmisorAuto() {
        if (!guardar()) return
        if (listenerActivo()) {
            val faltan = listOf(Manifest.permission.SEND_SMS, Manifest.permission.POST_NOTIFICATIONS).filter { !permiso(it) }
            if (faltan.isNotEmpty()) requestPermissions(faltan.toTypedArray(), 1)
            snack("Emisor activo"); refrescarEstado(); return
        }
        modal("Un paso más para activar el emisor", "Activa ChekeaYa en “Acceso a notificaciones” para que pueda leer tus Yape.", "Abrir ajustes", cancelar = "Ahora no") {
            if (!permiso(Manifest.permission.SEND_SMS)) requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 1)
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    // ---------- Ventanas y avisos propios (no usan el diseño nativo de Android) ----------
    private var snackView: TextView? = null
    private val snackOculta = Runnable { snackView?.animate()?.alpha(0f)?.translationY(dp(10).toFloat())?.setDuration(180)?.start() }

    /** Aviso corto flotante, con el diseño de la app. */
    private fun snack(texto: String) {
        val v = snackView ?: txt("", 14f, BTN_TEXTO, 500).apply {
            background = fondo(BTN_FONDO, 14); setPadding(dp(20), dp(14), dp(20), dp(14)); alpha = 0f; elevation = dp(8).toFloat()
            gravity = Gravity.CENTER; maxWidth = (resources.displayMetrics.widthPixels * 0.88f).toInt()
            addContentView(this, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(92) })
        }.also { snackView = it }
        v.text = texto; v.removeCallbacks(snackOculta)
        v.translationY = dp(10).toFloat(); v.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(SALIDA).start()
        v.postDelayed(snackOculta, 2800)
    }

    /** Ventana de confirmación con el diseño de la app. [peligro] pinta el botón principal en rojo. */
    private fun modal(titulo: String, mensaje: String, confirmar: String, cancelar: String? = "Cancelar", peligro: Boolean = false, alConfirmar: () -> Unit) {
        val dlg = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.window?.apply { setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setDimAmount(0f); setWindowAnimations(0); setLayout(MATCH_PARENT, MATCH_PARENT) }
        dlg.setCancelable(false)
        val raiz = FrameLayout(this)
        val scrim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        raiz.addView(scrim, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val tarjeta = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = fondo(CARD, 24); setPadding(dp(24), dp(26), dp(24), dp(20)); elevation = dp(12).toFloat()
        }
        tarjeta.addView(txt(titulo, 20f, INK, 600).apply { letterSpacing = -0.02f })
        tarjeta.addView(txt(mensaje, 15f, MUTED).apply { setLineSpacing(0f, 1.15f) }, lp(top = 10))
        val fila = LinearLayout(this)
        fun boton(t: String, fondoColor: Int, textoColor: Int) = txt(t, 15f, textoColor, 600).apply { gravity = Gravity.CENTER; background = fondo(fondoColor, 14); presionable(this) }
        var cerrando = false
        fun cerrar(despues: (() -> Unit)?) {
            if (cerrando) return; cerrando = true
            val fin = { dlg.dismiss(); despues?.invoke(); Unit }
            if (!animar()) { fin(); return }
            scrim.animate().alpha(0f).setDuration(150).start()
            tarjeta.animate().alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(150).setInterpolator(SALIDA).withEndAction { fin() }.start()   // salir es más rápido que entrar
        }
        if (cancelar != null) fila.addView(boton(cancelar, if (oscuro) LINE else SEG, INK).apply { setOnClickListener { cerrar(null) } },
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(6) })
        fila.addView(boton(confirmar, if (peligro) FALTA else BTN_FONDO, if (peligro) 0xFFFFFFFF.toInt() else BTN_TEXTO).apply { setOnClickListener { cerrar(alConfirmar) } },
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = if (cancelar != null) dp(6) else 0 })
        tarjeta.addView(fila, lp(top = 24))
        raiz.addView(tarjeta, FrameLayout.LayoutParams(minOf((resources.displayMetrics.widthPixels * 0.88f).toInt(), dp(380)), WRAP_CONTENT, Gravity.CENTER))

        scrim.setOnClickListener { cerrar(null) }
        dlg.setOnKeyListener { _, k, e -> if (k == android.view.KeyEvent.KEYCODE_BACK && e.action == android.view.KeyEvent.ACTION_UP) { cerrar(null); true } else false }
        dlg.setContentView(raiz); dlg.show()
        if (animar()) {
            tarjeta.alpha = 0f; tarjeta.scaleX = 0.96f; tarjeta.scaleY = 0.96f; tarjeta.translationY = dp(8).toFloat()
            scrim.animate().alpha(0.55f).setDuration(200).start()
            tarjeta.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(260).setInterpolator(SALIDA).start()
        } else scrim.alpha = 0.55f
    }

    // ---------- Diagnóstico: el texto real que manda Yape ----------
    private fun refrescarDiag() { diagTxt?.text = Diag.ultimas(this).firstOrNull() ?: "—" }

    private fun copiarDiagnostico() {
        val todo = Diag.ultimas(this).joinToString("\n\n")
        if (todo.isEmpty()) { snack("Todavía no llegó ninguna notificación de Yape"); return }
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Notificaciones de Yape", todo))
        snack("Copiado")
    }

    // ---------- Actualizaciones (Releases de GitHub) ----------
    private fun buscarActualizacion(manual: Boolean) {
        ultimaBusqueda = System.currentTimeMillis()
        if (manual) updEstado?.text = "Buscando…"
        thread {
            val resultado = try { Result.success(Updater.buscar(this)) } catch (e: Exception) { Result.failure(e) }
            runOnUiThread {
                resultado.onFailure { if (manual) updEstado?.text = "Sin conexión" }
                resultado.onSuccess { nueva = it; pintarActualizacion(manual) }
            }
        }
    }

    private fun pintarActualizacion(manual: Boolean) {
        val v = nueva
        if (v != null) {
            bannerUpd.visibility = View.VISIBLE; bannerTxt.text = "Versión ${v.nombre} disponible"
            updEstado?.text = "Hay una nueva versión"; updBoton?.text = "Actualizar a ${v.nombre}"
        } else {
            bannerUpd.visibility = View.GONE; updBoton?.text = "Buscar actualizaciones"
            if (manual) updEstado?.text = "Estás al día"
        }
    }

    private fun mb(bytes: Long) = String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

    /** Frases claras para los errores más comunes en vez del texto técnico. */
    private fun mensajeDeError(e: Exception) = when {
        e is java.net.UnknownHostException || e is java.net.SocketTimeoutException || e is java.net.ConnectException -> "No hay conexión. Revisa tu internet e inténtalo de nuevo."
        e.message?.contains("no coincide") == true -> "El archivo descargado no coincide con el original. Inténtalo otra vez."
        else -> e.message?.takeIf { it.isNotBlank() } ?: "Ocurrió un problema inesperado."
    }

    /** Panel de actualización: descarga con progreso real, instalación y errores con reintento. */
    private fun actualizarApp() {
        val v = nueva ?: return
        if (descargando) return
        if (!Updater.puedeInstalar(this)) {
            modal("Falta un permiso", "Android necesita tu permiso para que ChekeaYa instale su propia actualización. Actívalo y vuelve a tocar Actualizar.", "Abrir ajustes", cancelar = "Ahora no") { Updater.pedirPermiso(this) }
            return
        }
        val dlg = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.window?.apply { setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setDimAmount(0f); setWindowAnimations(0); setLayout(MATCH_PARENT, MATCH_PARENT) }
        dlg.setCancelable(false)
        val raiz = FrameLayout(this)
        val scrim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        raiz.addView(scrim, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val tarjeta = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = fondo(CARD, 24); setPadding(dp(24), dp(26), dp(24), dp(22)); elevation = dp(12).toFloat() }
        val icono = FrameLayout(this)
        val titulo = txt("Actualizando a ${v.nombre}", 20f, INK, 600).apply { letterSpacing = -0.02f }
        val sub = txt("Descargando…", 15f, MUTED)
        val pct = txt("0%", 46f, INK, 600).apply { includeFontPadding = false; letterSpacing = -0.03f; fontFeatureSettings = "tnum" }
        val barra = ProgresoBarra(this, if (oscuro) LINE else SEG)
        val detalle = txt(if (v.bytes > 0) "0.0 de ${mb(v.bytes)}" else "", 13f, MUTED).apply { fontFeatureSettings = "tnum" }
        val fila = LinearLayout(this)
        fun boton(t: String, primario: Boolean) = txt(t, 15f, if (primario) 0xFFFFFFFF.toInt() else INK, 600).apply {
            gravity = Gravity.CENTER; background = if (primario) fondoPrimario(14) else fondo(if (oscuro) LINE else SEG, 14); presionable(this)
        }
        val cancelar = boton("Cancelar", false)
        val reintentar = boton("Reintentar", true).apply { visibility = View.GONE }
        fila.addView(cancelar, LinearLayout.LayoutParams(0, dp(52), 1f)); fila.addView(reintentar, LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(10) })

        fun pintarIcono(mal: Boolean) { icono.removeAllViews(); icono.addView(if (mal) tileMal(Trazos.ALERTA) else tileAcento(Trazos.REGENERAR)) }
        pintarIcono(false)
        tarjeta.addView(icono, LinearLayout.LayoutParams(dp(42), dp(42)))
        tarjeta.addView(titulo, lp(top = 16)); tarjeta.addView(sub, lp(top = 4))
        tarjeta.addView(pct, lp(top = 22)); tarjeta.addView(barra, lp(top = 14, h = dp(8))); tarjeta.addView(detalle, lp(top = 10))
        tarjeta.addView(fila, lp(top = 24))
        raiz.addView(tarjeta, FrameLayout.LayoutParams(minOf((resources.displayMetrics.widthPixels * 0.88f).toInt(), dp(380)), WRAP_CONTENT, Gravity.CENTER))

        var cancelado = false
        var cerrando = false
        fun cerrar() {
            if (cerrando) return; cerrando = true; Updater.alResultado = null
            val fin = { if (dlg.isShowing) dlg.dismiss(); Unit }
            if (!animar()) { fin(); return }
            scrim.animate().alpha(0f).setDuration(150).start()
            tarjeta.animate().alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(150).setInterpolator(SALIDA).withEndAction { fin() }.start()
        }
        fun mostrarError(msg: String) {
            if (cerrando) return
            pintarIcono(true); titulo.text = "No se pudo actualizar"; sub.text = msg
            pct.visibility = View.GONE; barra.visibility = View.GONE; detalle.visibility = View.GONE
            cancelar.text = "Cerrar"; reintentar.visibility = View.VISIBLE
        }
        fun iniciar() {
            descargando = true; cancelado = false
            pintarIcono(false); titulo.text = "Actualizando a ${v.nombre}"; sub.text = "Descargando…"
            pct.visibility = View.VISIBLE; barra.visibility = View.VISIBLE; detalle.visibility = View.VISIBLE
            pct.text = "0%"; barra.poner(0f); cancelar.text = "Cancelar"; cancelar.visibility = View.VISIBLE; reintentar.visibility = View.GONE
            Updater.alResultado = { msg -> runOnUiThread { descargando = false; mostrarError(msg) } }
            thread {
                try {
                    val apk = Updater.descargar(this, v, { cancelado }) { p ->
                        runOnUiThread {
                            pct.text = "$p%"; barra.poner(p / 100f)
                            if (v.bytes > 0) detalle.text = "${mb(v.bytes * p / 100)} de ${mb(v.bytes)}"
                            if (p >= 100) sub.text = "Verificando…"
                        }
                    }
                    runOnUiThread { pct.text = "Listo"; barra.indeterminada(); sub.text = "Instalando…"; detalle.text = "Confirma en la ventana de Android"; cancelar.visibility = View.GONE }
                    Updater.instalar(this, apk)
                } catch (e: Exception) {
                    descargando = false
                    runOnUiThread { if (cancelado) cerrar() else mostrarError(mensajeDeError(e)) }
                }
            }
        }
        cancelar.setOnClickListener { if (reintentar.visibility == View.VISIBLE) cerrar() else { cancelado = true; cerrar() } }
        reintentar.setOnClickListener { iniciar() }
        dlg.setOnKeyListener { _, k, e -> if (k == android.view.KeyEvent.KEYCODE_BACK && e.action == android.view.KeyEvent.ACTION_UP) { cancelar.performClick(); true } else false }
        dlg.setOnDismissListener { Updater.alResultado = null; if (cancelado) descargando = false }
        dlg.setContentView(raiz); dlg.show()
        if (animar()) {
            tarjeta.alpha = 0f; tarjeta.scaleX = 0.96f; tarjeta.scaleY = 0.96f; tarjeta.translationY = dp(8).toFloat()
            scrim.animate().alpha(0.55f).setDuration(200).start()
            tarjeta.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(260).setInterpolator(SALIDA).start()
        } else scrim.alpha = 0.55f
        iniciar()
    }

    override fun onResume() {
        super.onResume()
        Db.alCambiar = { cargar(); refrescarEstado() }
        // Sin este permiso Android oculta la notificación fija del emisor (el servicio corre igual, pero conviene verla).
        if (Build.VERSION.SDK_INT >= 33 && !permiso(Manifest.permission.POST_NOTIFICATIONS) && !Prefs.p(this).getBoolean("pidioNotif", false)) {
            Prefs.p(this).edit().putBoolean("pidioNotif", true).apply()
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3)
        }
        EmisorService.sincronizar(this)                  // el emisor corre siempre (envía solo, aun sin abrir la app)
        if (Prefs.modo(this) == "emisor") Enviador.enviarPendientes(this)
        cargar(); refrescarEstado(); refrescarCanal()
        lista.removeCallbacks(tictac); lista.postDelayed(tictac, 30_000)       // "hace 1 minuto" se mantiene al día
        if (System.currentTimeMillis() - ultimaBusqueda > 30 * 60_000L) buscarActualizacion(false)
    }
    override fun onPause() { super.onPause(); Db.alCambiar = null; lista.removeCallbacks(tictac); guardar(silencioso = true) }
}





