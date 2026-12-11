package dev.nexus.library.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.ComponentActivity
import androidx.core.graphics.createBitmap
import androidx.lifecycle.lifecycleScope
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.widget.widgetDeps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Galería de depuración: muestra cada widget de Nexus en varios tamaños, como en un escritorio, para revisar
 * errores y diseño sin colocarlos a mano. Requiere `adb shell appwidget grantbind --package dev.nexus.library.debug`.
 * Extras opcionales: "only" (parte del nombre del widget), "seed" (llena la biblioteca con juegos inventados),
 * "sizes" ("385x211,185x211") y "bg" (color de fondo liso, p. ej. "#000000", sin títulos: para recortar las
 * capturas que sirven de vista previa en el selector de widgets).
 */
class WidgetGalleryActivity : ComponentActivity() {

    private lateinit var host: AppWidgetHost
    private val ids = mutableListOf<Int>()

    // Tamaños de un Pixel 9 Pro (dp): 2x2, 4x2 y 4x3. Uno debajo de otro; usar "only" para ver un widget y
    // "sizes" (p. ej. "185x211,385x211") para elegir otros.
    private val sizes by lazy {
        intent.getStringExtra("sizes")?.split(',')?.mapNotNull { part ->
            part.trim().split('x').takeIf { it.size == 2 }?.let { (w, h) -> w.toInt() to h.toInt() }
        }?.takeIf { it.isNotEmpty() } ?: listOf(185 to 211, 385 to 211, 385 to 320)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("seed", false)) {
            lifecycleScope.launch {
                withContext(Dispatchers.IO) { seed() }
                showGallery()
            }
        } else {
            showGallery()
        }
    }

    private fun showGallery() {
        host = AppWidgetHost(this, HOST_ID)
        host.deleteHost() // limpia ids de una ejecución anterior
        val awm = AppWidgetManager.getInstance(this)
        val only = intent.getStringExtra("only")
        val plain = intent.getStringExtra("bg")?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(if (plain != null) 160 else 36), dp(12), dp(24))
        }
        val providers = awm.getInstalledProvidersForPackage(packageName, null)
            .filter { only == null || it.provider.className.contains(only, ignoreCase = true) }
            .sortedBy { it.provider.className }
        for (info in providers) {
            if (plain == null) column.addView(TextView(this).apply {
                text = info.provider.shortClassName.substringAfterLast('.')
                setTextColor(Color.WHITE)
                textSize = 12f
                setPadding(dp(4), dp(10), 0, dp(4))
            })
            for ((w, h) in sizes) {
                val id = host.allocateAppWidgetId()
                ids += id
                val options = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
                    if (Build.VERSION.SDK_INT >= 31) {
                        putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(w.toFloat(), h.toFloat())))
                    }
                }
                if (!awm.bindAppWidgetIdIfAllowed(id, info.provider, options)) {
                    column.addView(TextView(this).apply { text = "Sin permiso de bind"; setTextColor(Color.RED) })
                    continue
                }
                val view = host.createView(this, id, info)
                // Como el escritorio de Pixel: sin el margen “por defecto” de 8 dp que AppWidgetHostView agrega (y
                // descuenta del tamaño que recibe el widget); el tamaño ya va en las opciones del bind.
                view.setPadding(0, 0, 0, 0)
                column.addView(view, LinearLayout.LayoutParams(dp(w), dp(h)).apply { setMargins(dp(4), dp(6), dp(4), dp(6)) })
            }
        }
        setContentView(ScrollView(this).apply {
            // Fondo tipo fondo de pantalla para juzgar el contraste (o liso, para recortar capturas).
            background = if (plain != null) {
                android.graphics.drawable.ColorDrawable(plain)
            } else {
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF3A4A6B.toInt(), 0xFF1D2B3A.toInt(), 0xFF5B3F55.toInt()),
                )
            }
            addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })
        // Si la galería se armó después de onStart (tras llenar la biblioteca), empezar a escuchar ya.
        if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) host.startListening()
    }

    override fun onStart() {
        super.onStart()
        if (::host.isInitialized) host.startListening()
    }

    override fun onStop() {
        super.onStop()
        if (::host.isInitialized) host.stopListening()
    }

    override fun onDestroy() {
        if (::host.isInitialized) ids.forEach(host::deleteAppWidgetId)
        super.onDestroy()
    }

    /** Juegos inventados con portadas y fondos dibujados aquí (grandes, como los de SteamGridDB). */
    private suspend fun seed() {
        val repo = widgetDeps().repository()
        val dir = File(filesDir, "seed").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val day = 24 * 60 * 60 * 1000L
        val games = SEED.mapIndexed { i, (title, colors) ->
            val cover = File(dir, "cover$i.png").also { if (!it.exists()) save(cover(title, colors.first, colors.second), it) }
            val hero = File(dir, "hero$i.png").also { if (!it.exists()) save(hero(colors.first, colors.second), it) }
            Game(
                id = "rom:seed$i",
                title = title,
                type = GameType.ROM,
                // Los 8 primeros, repartidos en 4 consolas; los demás, de SNES (para el widget por consola).
                platformId = if (i >= 8) "snes" else listOf("snes", "gba", "n64", "psp")[i % 4],
                romUri = "content://seed/$i",
                coverUrl = if (i == 5) null else cover.toURI().toString(),
                heroUrl = if (i % 3 == 2) null else hero.toURI().toString(),
                addedAt = now - i * day,
            )
        }
        repo.addNew(games)
        games.forEachIndexed { i, g ->
            if (i % 2 == 0) repo.setFavorite(g.id, true)
        }
        // Partidas de esta semana y la anterior (para estadísticas), y la última jugada.
        val sessions = listOf(0 to 95, 1 to 40, 2 to 130, 0 to 25, 3 to 60, 4 to 15, 1 to 70, 6 to 50)
        sessions.forEachIndexed { k, (game, minutes) ->
            val end = now - k * day / 2 - 30 * 60_000L
            repo.recordPlaySession(games[game].id, end - minutes * 60_000L, end)
        }
        repo.markPlayed(games[0].id, now - 2 * 60 * 60_000L)
    }

    private fun save(bitmap: Bitmap, file: File) = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun cover(title: String, c1: Int, c2: Int): Bitmap {
        val w = 600
        val h = 900
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(60, 255, 255, 255)
        c.drawCircle(w * 0.75f, h * 0.3f, 220f, p)
        p.color = Color.argb(50, 0, 0, 0)
        c.drawCircle(w * 0.2f, h * 0.65f, 260f, p)
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 86f; typeface = Typeface.DEFAULT_BOLD }
        val layout = StaticLayout.Builder.obtain(title.uppercase(), 0, title.length, text, w - 80).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        c.save(); c.translate(40f, h - layout.height - 60f); layout.draw(c); c.restore()
        return bmp
    }

    private fun hero(c1: Int, c2: Int): Bitmap {
        val w = 1920
        val h = 620
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), c2, c1, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        for (layer in 0..2) {
            p.color = Color.argb(70 + layer * 50, 10, 10, 30)
            val path = Path().apply {
                moveTo(0f, h.toFloat())
                var x = 0f
                var up = true
                while (x <= w) { lineTo(x, h * (0.45f + layer * 0.15f) + if (up) -90f else 60f); x += 240f - layer * 40; up = !up }
                lineTo(w.toFloat(), h.toFloat()); close()
            }
            c.drawPath(path, p)
        }
        p.color = Color.argb(200, 255, 240, 200)
        c.drawCircle(w * 0.78f, h * 0.28f, 70f, p)
        return bmp
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val HOST_ID = 4242
        val SEED = listOf(
            "Neon Drift" to (0xFFFF3D9A.toInt() to 0xFF3B1E8C.toInt()),
            "Skyward Isles" to (0xFF3EC8FF.toInt() to 0xFF1A4D8F.toInt()),
            "Pixel Knight" to (0xFFFFB547.toInt() to 0xFFB8333D.toInt()),
            "Abyss Runner" to (0xFF1DE9B6.toInt() to 0xFF0B3B4F.toInt()),
            "Starfall Tactics" to (0xFF9C7CFF.toInt() to 0xFF20184A.toInt()),
            "Moto Rush 64" to (0xFFFF6B3D.toInt() to 0xFF5A1A0F.toInt()),
            "Crystal Quest: The Long Road Home" to (0xFF7CFFB2.toInt() to 0xFF1F5E4A.toInt()),
            "Shadow Arena" to (0xFF8892B0.toInt() to 0xFF151A28.toInt()),
            "Comet Circuit" to (0xFF38D9FF.toInt() to 0xFF5A2A8C.toInt()),
            "Lantern Woods" to (0xFFFFD36B.toInt() to 0xFF2D5A3A.toInt()),
            "Iron Tide" to (0xFFFF8A65.toInt() to 0xFF26324F.toInt()),
            "Mystic Forge" to (0xFFE07CFF.toInt() to 0xFF2A1240.toInt()),
        )
    }
}
