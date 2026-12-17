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
    private lateinit var pruebaBtn: TextView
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
    private lateinit var botonCanal: TextView
    private lateinit var estadoCanal: LinearLayout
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
        heroEstado = txt("", 13f, MUTED, 500)
        top.addView(heroEstado)
        col.addView(top)

        // Aviso cuando todavía no hay código: es el primer paso para que algo funcione
        bannerCodigo = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE; setPadding(dp(18), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply { setColor((FALTA and 0x00FFFFFF) or 0x26000000); cornerRadius = dp(16).toFloat() }
        }
        bannerCodigoTxt = txt("", 15f, INK, 500)
        bannerCodigoBtn = txt("Generar", 14f, BTN_TEXTO, 600).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), dp(10), dp(16), dp(10)); background = fondo(BTN_FONDO, 12)
            setOnClickListener { accionDeCodigo() }; presionable(this)
        }
        bannerCodigo.addView(bannerCodigoTxt, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); bannerCodigo.addView(bannerCodigoBtn)
        col.addView(bannerCodigo, lp(top = 20))

        bannerUpd = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE; setPadding(dp(18), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply { setColor((ACENTO and 0x00FFFFFF) or 0x2E000000); cornerRadius = dp(16).toFloat() }
        }
        bannerTxt = txt("", 15f, INK, 500)
        bannerBtn = txt("Actualizar", 14f, BTN_TEXTO, 600).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), dp(10), dp(16), dp(10)); background = fondo(BTN_FONDO, 12)
            setOnClickListener { actualizarApp() }; presionable(this)
        }
        bannerUpd.addView(bannerTxt, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); bannerUpd.addView(bannerBtn)
        col.addView(bannerUpd, lp(top = 20))

        heroLabel = txt("", 14f, MUTED, 500)
        col.addView(heroLabel, lp(top = 30))
        heroMonto = txt("", 58f, INK, 600).apply { includeFontPadding = false; letterSpacing = -0.04f }
        col.addView(heroMonto, lp(top = 6))
        heroDetalle = txt("", 14f, MUTED)
        col.addView(heroDetalle, lp(top = 8))

        col.addView(segmentado(listOf("Hoy", "7 días", "Todo"), rango) { rango = it; cargar() }, lp(top = 28))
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
            setSpan(RelativeSizeSpan(0.5f), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
        for (r in pagos) {
            val f = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(14), 0, dp(14)) }
            val izq = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            izq.addView(txt(r.nombre, 16f, INK, 500))
            izq.addView(txt(cuando(r.ts) + (if (r.codigo.isNotEmpty()) "  ·  código ${r.codigo}" else ""), 13f, MUTED), lp(top = 2))
            f.addView(izq, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            f.addView(txt("S/ " + String.format(Locale.US, "%.2f", r.monto), 17f, INK, 600))
            lista.addView(f); lista.addView(linea())
        }
    }

    private fun refrescarEstado() {
        if (!::heroEstado.isInitialized) return
        val c = Cabeceras.de(modo, Prefs.topic(this).length >= 8, listenerActivo(), Prefs.modo(this) == "receptor")
        heroEstado.text = "● ${c.texto}"
        heroEstado.setTextColor(if (c.ok) OK else FALTA)
        bannerCodigo.visibility = if (c.pideCodigo) View.VISIBLE else View.GONE
        bannerCodigoTxt.text = Cabeceras.mensajeDeCodigo(modo)
        bannerCodigoBtn.text = if (modo == "emisor") "Generar" else "Ir a Canal"
    }

    // ---------- Pestaña Canal ----------
    private fun construirCanal(c: LinearLayout) {
        c.addView(txt("Canal", 28f, INK, 600).apply { letterSpacing = -0.03f })

        c.addView(txt("Modo de este celular", 12f, MUTED, 500), lp(top = 22))
        c.addView(segmentado(listOf("Emisor", "Receptor"), if (modo == "emisor") 0 else 1) {
            modo = if (it == 0) "emisor" else "receptor"; refrescarCanal(); refrescarEstado()
        }, lp(top = 8))

        topicField = EditText(this)
        c.addView(campoCodigo(), lp(top = 22))
        telField = EditText(this).apply { inputType = InputType.TYPE_CLASS_PHONE }
        telBox = campo("Teléfono de la tienda (SMS de respaldo)", telField, Prefs.telTienda(this), "+51 999 888 777")
        c.addView(telBox, lp(top = 14))

        estadoCanal = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(estadoCanal, lp(top = 8))

        botonCanal = TextView(this).apply {
            textSize = 16f; setTextColor(BTN_TEXTO); gravity = Gravity.CENTER; peso(this, 600)
            background = fondo(BTN_FONDO, 16); setOnClickListener { activar() }
        }
        presionable(botonCanal); c.addView(botonCanal, lp(top = 18, h = dp(56)))
        pruebaBtn = txt("Enviar aviso de prueba", 14f, ACENTO, 600).apply { gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(8)); setOnClickListener { probar() } }
        presionable(pruebaBtn); c.addView(pruebaBtn, lp())

        servidorField = EditText(this).apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
        c.addView(campo("Servidor de avisos", servidorField, Prefs.p(this).getString("servidor", "") ?: "", Servidor.PREDETERMINADO), lp(top = 22))
    }

    private fun refrescarCanal() {
        if (!::estadoCanal.isInitialized) return
        telBox.visibility = if (modo == "emisor") View.VISIBLE else View.GONE
        botonCanal.text = if (modo == "emisor") "Activar emisor" else "Activar receptor"
        pruebaBtn.visibility = if (modo == "emisor") View.VISIBLE else View.GONE      // el receptor solo recibe
        estadoCanal.removeAllViews()
        fun fila(n: String, ok: Boolean, tap: () -> Unit) {
            val f = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(15), 0, dp(15)); setOnClickListener { tap() } }
            f.addView(txt(n, 15f, INK), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            f.addView(txt(if (ok) "Listo" else "Activar", 14f, if (ok) OK else FALTA, 600))
            presionable(f); estadoCanal.addView(f); estadoCanal.addView(linea())
        }
        if (modo == "emisor") {
            fila("Acceso a notificaciones", listenerActivo()) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            fila("Permiso de SMS", permiso(Manifest.permission.SEND_SMS)) { requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 1) }
        } else {
            fila("Escuchando por internet", Prefs.modo(this) == "receptor") { activar() }
            fila("Permiso de SMS", permiso(Manifest.permission.RECEIVE_SMS)) { requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS), 2) }
        }
    }

    // ---------- Pestaña Ajustes ----------
    private fun construirAjustes(c: LinearLayout) {
        c.addView(txt("Ajustes", 28f, INK, 600).apply { letterSpacing = -0.03f })

        c.addView(txt("Apariencia", 12f, MUTED, 500), lp(top = 26))
        val idx = when (Prefs.p(this).getString("tema", "sistema")) { "claro" -> 1; "oscuro" -> 2; else -> 0 }
        c.addView(segmentado(listOf("Sistema", "Claro", "Oscuro"), idx) {
            Prefs.p(this).edit().putString("tema", arrayOf("sistema", "claro", "oscuro")[it]).putBoolean("reabrir", true).putInt("tab", 2).apply()
            guardar(silencioso = true); recreate()
        }, lp(top = 8))

        c.addView(txt("Historial", 12f, MUTED, 500), lp(top = 30))
        val borrar = txt("Borrar historial de pagos", 15f, FALTA, 600).apply { setPadding(0, dp(16), 0, dp(16)) }
        borrar.setOnClickListener {
            modal("¿Borrar el historial?", "Se eliminarán todos los pagos guardados en este celular. No se puede deshacer.", "Borrar", peligro = true) {
                Db.get(this).borrarTodo(); Diag.borrar(this); refrescarDiag(); snack("Historial borrado")
            }
        }
        presionable(borrar); c.addView(linea().apply { layoutParams = lp(top = 12, h = 2) }); c.addView(borrar, lp()); c.addView(linea())

        c.addView(txt("Actualizaciones", 12f, MUTED, 500), lp(top = 30))
        val filaV = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(16), 0, dp(16)) }
        filaV.addView(txt("Versión ${Updater.actual(this)}", 15f, INK), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        updEstado = txt("", 14f, MUTED, 500).also { filaV.addView(it) }
        c.addView(linea().apply { layoutParams = lp(top = 12, h = 2) }); c.addView(filaV); c.addView(linea())
        updBoton = txt("Buscar actualizaciones", 15f, ACENTO, 600).apply {
            setPadding(0, dp(16), 0, dp(16)); setOnClickListener { if (nueva != null) actualizarApp() else buscarActualizacion(true) }
        }.also { presionable(it); c.addView(it); c.addView(linea()) }

        c.addView(txt("Diagnóstico", 12f, MUTED, 500), lp(top = 30))
        diagTxt = txt("", 13f, MUTED).apply { setPadding(0, dp(14), 0, dp(14)); setTextIsSelectable(true) }
        c.addView(linea().apply { layoutParams = lp(top = 12, h = 2) }); c.addView(diagTxt); c.addView(linea())
        val copiarDiag = txt("Copiar las últimas notificaciones de Yape", 15f, ACENTO, 600).apply {
            setPadding(0, dp(16), 0, dp(16)); setOnClickListener { copiarDiagnostico() }
        }
        presionable(copiarDiag); c.addView(copiarDiag); c.addView(linea())

    }

    // ---------- Controles ----------
    private fun segmentado(etiquetas: List<String>, inicial: Int, alCambiar: (Int) -> Unit): FrameLayout {
        val c = FrameLayout(this).apply { background = fondo(SEG, 14); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        val ind = View(this).apply { background = fondo(SEGSEL, 10) }
        c.addView(ind, FrameLayout.LayoutParams(dp(60), dp(40)))
        val fila = LinearLayout(this)
        val tvs = etiquetas.map { txt(it, 14f, MUTED, 500).apply { gravity = Gravity.CENTER; presionable(this) } }
        var sel = inicial
        fun pintar(animado: Boolean) {
            tvs.forEachIndexed { i, t -> t.setTextColor(if (i == sel) INK else MUTED) }
            c.post {
                val w = (c.width - dp(8)) / etiquetas.size
                ind.layoutParams = FrameLayout.LayoutParams(w, dp(40))
                val x = (w * sel).toFloat()
                if (animado && animar()) ind.animate().translationX(x).setDuration(220).setInterpolator(SALIDA).start()
                else ind.translationX = x
            }
        }
        tvs.forEachIndexed { i, t ->
            fila.addView(t, LinearLayout.LayoutParams(0, dp(40), 1f))
            t.setOnClickListener { if (sel != i) { sel = i; pintar(true); alCambiar(i) } }
        }
        c.addView(fila, FrameLayout.LayoutParams(MATCH_PARENT, dp(40)))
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

    /** El código arriba, grande, en su propio bloque; debajo, dos botones iguales. */
    private fun campoCodigo(): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(txt("Código del canal", 12f, MUTED, 500))
        val e = topicField
        e.apply {
            setText(Prefs.topic(this@MainActivity)); hint = "yape-xxxx-xxxx-xxxx"; setHintTextColor(HINT); setTextColor(INK)
            peso(this, 500); letterSpacing = 0.03f; background = null; setSingleLine(); setPadding(0, 0, 0, 0)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            highlightColor = (ACENTO and 0x00FFFFFF) or 0x44000000
            if (Build.VERSION.SDK_INT >= 26) setAutoSizeTextTypeUniformWithConfiguration(13, 26, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            else textSize = 20f
        }
        val bloque = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18))
            background = GradientDrawable().apply { setColor(SEG); cornerRadius = dp(18).toFloat(); setStroke(2, LINE) }
        }
        bloque.addView(e, LinearLayout.LayoutParams(MATCH_PARENT, dp(36)))
        box.addView(bloque, lp(top = 8))

        fun boton(t: String, color: Int) = txt(t, 15f, color, 600).apply { gravity = Gravity.CENTER; background = fondo(SEG, 14); presionable(this) }
        val generar = boton("Generar", ACENTO); val copiar = boton("Copiar", INK)
        val fila = LinearLayout(this)
        fila.addView(generar, LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) })
        fila.addView(copiar, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(6) })
        box.addView(fila, lp(top = 10))

        generar.setOnClickListener { pedirGenerar() }
        copiar.setOnClickListener { copiarCodigo(copiar) }
        fun ajustar() { val vacio = e.text.isNullOrBlank(); copiar.alpha = if (vacio) 0.4f else 1f; copiar.isEnabled = !vacio; generar.text = if (vacio) "Generar" else "Regenerar" }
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
            if (!permiso(Manifest.permission.SEND_SMS)) requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 1)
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
            updEstado?.text = ""; updBoton?.text = "Actualizar a ${v.nombre}"
        } else {
            bannerUpd.visibility = View.GONE; updBoton?.text = "Buscar actualizaciones"
            if (manual) updEstado?.text = "Estás al día"
        }
    }

    private fun actualizarApp() {
        val v = nueva ?: return
        if (descargando) return
        if (!Updater.puedeInstalar(this)) {
            snack("Permite instalar desde ChekeaYa y vuelve a tocar Actualizar")
            Updater.pedirPermiso(this); return
        }
        descargando = true; bannerBtn.alpha = 0.4f; bannerBtn.isEnabled = false
        thread {
            try {
                val apk = Updater.descargar(this, v) { p -> runOnUiThread { bannerTxt.text = "Descargando $p%" } }
                runOnUiThread { bannerTxt.text = "Instalando…" }
                Updater.instalar(this, apk)
            } catch (e: Exception) {
                runOnUiThread { snack("No se pudo actualizar: ${e.message}") }
            } finally {
                descargando = false
                runOnUiThread { bannerBtn.alpha = 1f; bannerBtn.isEnabled = true; nueva?.let { bannerTxt.text = "Versión ${it.nombre} disponible" } }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Db.alCambiar = { cargar() }
        cargar(); refrescarEstado(); refrescarCanal()
        lista.removeCallbacks(tictac); lista.postDelayed(tictac, 30_000)       // "hace 1 minuto" se mantiene al día
        if (System.currentTimeMillis() - ultimaBusqueda > 30 * 60_000L) buscarActualizacion(false)
    }
    override fun onPause() { super.onPause(); Db.alCambiar = null; lista.removeCallbacks(tictac); guardar(silencioso = true) }
}





