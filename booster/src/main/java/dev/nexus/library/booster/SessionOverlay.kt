package dev.nexus.library.booster

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import java.util.Date
import kotlin.math.abs

/**
 * Burbuja flotante durante la partida. Compacta: punto de temperatura, tiempo jugado y batería.
 * Al tocarla se despliega una tarjeta con el juego, la hora, barras de batería, temperatura y RAM, y los
 * botones “Ocultar” (queda como una pestañita en el borde) y “Nexus” (volver a la biblioteca).
 * Se arrastra a cualquier lado y al soltarla se pega al borde más cercano. Solo con permiso de overlay.
 */
class SessionOverlay(private val context: Context, private val gameTitle: String, private val music: MusicControl) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: OverlayView? = null
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (view != null) return
        val card = OverlayView(context, gameTitle)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(48)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        fun dock() {
            card.mode = OverlayMode.DOCKED
            val screen = context.resources.displayMetrics.widthPixels
            card.post {
                params.x = if (params.x + card.width / 2 < screen / 2) 0 else screen - card.width
                runCatching { wm.updateViewLayout(card, params) }
            }
        }
        card.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = params.x; startY = params.y; dragging = false
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) > dp(6) || abs(e.rawY - downY) > dp(6)) dragging = true
                    if (dragging) {
                        params.x = startX + (e.rawX - downX).toInt()
                        params.y = startY + (e.rawY - downY).toInt()
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (dragging) {
                        if (card.mode == OverlayMode.DOCKED) dock() else snapToEdge(v, params)
                    } else if (e.action == MotionEvent.ACTION_UP) {
                        when (card.mode) {
                            OverlayMode.DOCKED -> {
                                card.mode = OverlayMode.COMPACT
                                card.post { snapToEdge(card, params) }
                            }
                            OverlayMode.COMPACT -> {
                                card.mode = OverlayMode.EXPANDED
                                card.post { snapToEdge(card, params) }
                            }
                            OverlayMode.EXPANDED -> when (card.actionAt(e.x, e.y)) {
                                OverlayAction.HIDE -> dock()
                                OverlayAction.HOME -> {
                                    card.mode = OverlayMode.COMPACT
                                    goHome()
                                }
                                OverlayAction.PREVIOUS, OverlayAction.PLAY_PAUSE, OverlayAction.NEXT -> {
                                    card.touchMusic()
                                    val tapped = card.actionAt(e.x, e.y)
                                    card.pulse(tapped)
                                    when (tapped) {
                                        OverlayAction.PREVIOUS -> music.previous()
                                        OverlayAction.NEXT -> music.next()
                                        else -> music.playPause()
                                    }
                                    // El icono cambia al instante; la canción nueva llega después por el servicio.
                                    card.setMusic(music.isPlaying(), music.track.value?.title, music.track.value?.art)
                                }
                                null -> {
                                    card.mode = OverlayMode.COMPACT
                                    card.post { snapToEdge(card, params) }
                                }
                            }
                        }
                        v.performClick()
                    }
                }
            }
            true
        }
        runCatching { wm.addView(card, params) }.onSuccess { view = card }
    }

    /** Vuelve a Nexus; el juego queda en segundo plano y la sesión se cierra al llegar (como al salir del juego). */
    private fun goHome() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { context.startActivity(intent) }
    }

    /** Al soltarla, se desliza hasta el borde izquierdo o derecho para no tapar el centro del juego. */
    private fun snapToEdge(v: View, params: WindowManager.LayoutParams) {
        val screen = context.resources.displayMetrics.widthPixels
        val target = if (params.x + v.width / 2 < screen / 2) dp(8) else screen - v.width - dp(8)
        ValueAnimator.ofInt(params.x, target).apply {
            duration = 220
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                params.x = it.animatedValue as Int
                runCatching { wm.updateViewLayout(v, params) }
            }
            start()
        }
    }

    fun update(stats: DeviceStats, elapsedMs: Long) {
        view?.update(stats, elapsedMs)
        view?.syncAnimations()
    }

    fun updateMusic(playing: Boolean, title: String?, art: android.graphics.Bitmap?) {
        view?.setMusic(playing, title, art)
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }
}

/** Vista dibujada a mano (sin Compose: vive en una ventana del sistema fuera de la actividad). */
private enum class OverlayMode { COMPACT, EXPANDED, DOCKED }

private enum class OverlayAction { HIDE, HOME, PREVIOUS, PLAY_PAUSE, NEXT }

private class OverlayView(context: Context, private val title: String) : View(context) {
    private val d = resources.displayMetrics.density
    private fun px(v: Float) = v * d

    var mode = OverlayMode.COMPACT
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }
    private val expanded get() = mode == OverlayMode.EXPANDED
    private val hideButton = RectF()
    private val homeButton = RectF()
    private val prevButton = RectF()
    private val playButton = RectF()
    private val nextButton = RectF()
    private var musicPlaying = false
    private var musicTitle: String? = null
    private val iconPath = android.graphics.Path()
    private val mutedText = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED; textSize = 10f * resources.displayMetrics.density }

    /** Última vez que sonó algo o que se tocó un botón de música. */
    private var musicActiveAt = 0L

    /** La fila de música solo se ve si algo suena (o sonó hace menos de 30 s, para poder reanudar). */
    private val showMusic get() = musicPlaying || System.currentTimeMillis() - musicActiveAt < MUSIC_GRACE_MS

    // Animaciones: icono ▶↔❚❚, aparición del reproductor, fundido de la portada y “latido” del botón pulsado.
    private var morph = 0f
    private var reveal = 0f
    private var artAlpha = 1f
    private var pulseAction: OverlayAction? = null
    private var pulseT = 1f
    private val morphPoints = FloatArray(16)
    private var morphAnim: ValueAnimator? = null
    private var revealAnim: ValueAnimator? = null

    private fun animate(from: Float, to: Float, ms: Long, update: (Float) -> Unit): ValueAnimator =
        ValueAnimator.ofFloat(from, to).apply {
            duration = ms
            interpolator = DecelerateInterpolator()
            addUpdateListener { update(it.animatedValue as Float) }
            start()
        }

    fun pulse(action: OverlayAction?) {
        pulseAction = action ?: return
        animate(0f, 1f, 260) { pulseT = it; invalidate() }
    }

    private var morphTarget = 0f
    private var revealTarget = 0f

    /** Arranca las animaciones si cambió lo que se debe ver (también al vencer los 30 s tras pausar). */
    fun syncAnimations() {
        val targetMorph = if (musicPlaying) 1f else 0f
        if (targetMorph != morphTarget) {
            morphTarget = targetMorph
            morphAnim?.cancel()
            morphAnim = animate(morph, targetMorph, 220) { morph = it; invalidate() }
        }
        val targetReveal = if (showMusic) 1f else 0f
        if (targetReveal != revealTarget) {
            revealTarget = targetReveal
            revealAnim?.cancel()
            revealAnim = animate(reveal, targetReveal, 280) { reveal = it; requestLayout(); invalidate() }
        }
    }

    fun touchMusic() {
        musicActiveAt = System.currentTimeMillis()
    }

    private var musicArt: android.graphics.Bitmap? = null
    private val artRect = RectF()
    private val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val artPath = android.graphics.Path()

    fun setMusic(playing: Boolean, title: String?, art: android.graphics.Bitmap?) {
        if (art != null && art !== musicArt) animate(0f, 1f, 350) { artAlpha = it; invalidate() }
        musicArt = art
        if (playing) musicActiveAt = System.currentTimeMillis()
        musicPlaying = playing
        musicTitle = title
        syncAnimations()
        invalidate()
    }
    private val buttonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val darkText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF07080C.toInt(); textSize = 12f * resources.displayMetrics.density; typeface = Typeface.DEFAULT_BOLD
    }

    fun actionAt(x: Float, y: Float): OverlayAction? = when {
        hideButton.contains(x, y) -> OverlayAction.HIDE
        homeButton.contains(x, y) -> OverlayAction.HOME
        prevButton.contains(x, y) -> OverlayAction.PREVIOUS
        playButton.contains(x, y) -> OverlayAction.PLAY_PAUSE
        nextButton.contains(x, y) -> OverlayAction.NEXT
        else -> null
    }

    private var stats: DeviceStats? = null
    private var elapsed = 0L

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE60B0D13.toInt() }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = px(1.2f) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT; textSize = px(12f); typeface = Typeface.DEFAULT_BOLD }
    private val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED; textSize = px(10f) }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT; textSize = px(13f); typeface = Typeface.DEFAULT_BOLD }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A3042.toInt() }
    private val rect = RectF()

    fun update(s: DeviceStats, elapsedMs: Long) {
        val relayout = stats == null
        stats = s
        elapsed = elapsedMs
        if (relayout) requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        when (mode) {
            OverlayMode.EXPANDED -> setMeasuredDimension(px(230f).toInt(), (196f + 86f * reveal).let(::px).toInt())
            OverlayMode.DOCKED -> setMeasuredDimension(px(16f).toInt(), px(56f).toInt())
            OverlayMode.COMPACT -> setMeasuredDimension(compactWidth().toInt(), px(30f).toInt())
        }
    }

    private fun compactWidth(): Float {
        val s = stats
        var w = px(12f) + px(8f) + px(6f) + text.measureText(SessionRules.formatElapsed(elapsed)) + px(12f)
        s?.batteryPercent?.let { w += px(10f) + px(18f) + px(4f) + text.measureText("$it%") }
        return w.coerceAtLeast(px(90f))
    }

    private fun accent(): Int = when (stats?.thermal) {
        ThermalLevel.WARM -> WARN
        ThermalLevel.HOT, ThermalLevel.CRITICAL -> DANGER
        else -> GLOW
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (mode == OverlayMode.DOCKED) {
            drawDocked(canvas, w, h)
            return
        }
        val radius = if (expanded) px(16f) else h / 2
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, radius, radius, bg)
        border.shader = LinearGradient(0f, 0f, w, h, accent(), 0x5538D9FF, Shader.TileMode.CLAMP)
        rect.inset(border.strokeWidth / 2, border.strokeWidth / 2)
        canvas.drawRoundRect(rect, radius, radius, border)
        if (expanded) drawExpanded(canvas, w) else drawCompact(canvas, h)
    }

    /** Pestañita en el borde: color según la temperatura; tocarla vuelve a mostrar la burbuja. */
    private fun drawDocked(canvas: Canvas, w: Float, h: Float) {
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, px(8f), px(8f), bg)
        fill.shader = null
        fill.color = accent()
        rect.set(w / 2 - px(2f), px(12f), w / 2 + px(2f), h - px(12f))
        canvas.drawRoundRect(rect, px(2f), px(2f), fill)
    }

    private fun drawCompact(canvas: Canvas, h: Float) {
        val cy = h / 2
        var x = px(12f)
        fill.shader = null
        fill.color = accent()
        canvas.drawCircle(x + px(4f), cy, px(4f), fill)
        x += px(14f)
        val time = SessionRules.formatElapsed(elapsed)
        canvas.drawText(time, x, cy + text.textSize / 3, text)
        x += text.measureText(time)
        stats?.batteryPercent?.let { level ->
            x += px(10f)
            drawBattery(canvas, x, cy, level, stats?.charging == true)
            x += px(22f)
            canvas.drawText("$level%", x, cy + text.textSize / 3, text)
        }
    }

    private fun drawExpanded(canvas: Canvas, w: Float) {
        val pad = px(14f)
        val s = stats
        val clock = DateFormat.getTimeFormat(context).format(Date())
        canvas.drawText(clock, w - pad - text.measureText(clock), pad + px(11f), text)
        val maxTitle = w - pad * 2 - text.measureText(clock) - px(8f)
        val shown = TextUtils.ellipsize(title, android.text.TextPaint(titlePaint), maxTitle, TextUtils.TruncateAt.END).toString()
        canvas.drawText(shown, pad, pad + px(11f), titlePaint)
        canvas.drawText("Jugando · ${SessionRules.formatElapsed(elapsed)}", pad, pad + px(27f), muted)

        var y = pad + px(48f)
        val batteryColor = when {
            s?.charging == true -> GLOW
            (s?.batteryPercent ?: 100) <= 15 -> DANGER
            else -> TEXT
        }
        bar(canvas, "Batería", s?.batteryPercent?.let { "$it%" + if (s.charging) " ⚡" else "" } ?: "—",
            (s?.batteryPercent ?: 0) / 100f, batteryColor, pad, y, w)
        y += px(30f)
        val temp = s?.batteryTempC
        bar(canvas, "Temperatura", temp?.let { "%.1f °C · %s".format(it, s.thermal.label.lowercase()) } ?: "—",
            temp?.let { ((it - 20f) / 30f).coerceIn(0f, 1f) } ?: 0f, accent(), pad, y, w)
        y += px(30f)
        val ram = s?.ramPercent
        bar(canvas, "RAM", ram?.let { "$it%" } ?: "—", (ram ?: 0) / 100f,
            if ((ram ?: 0) >= 85) DANGER else 0xFF38D9FF.toInt(), pad, y, w)

        // Botones: medio ocultar la burbuja y volver a Nexus.
        val top = y + px(18f)
        val gap = px(8f)
        val bw = (w - pad * 2 - gap) / 2
        hideButton.set(pad, top, pad + bw, top + px(30f))
        homeButton.set(pad + bw + gap, top, w - pad, top + px(30f))
        button(canvas, hideButton, "◂ Ocultar", primary = false)
        button(canvas, homeButton, "⌂ Nexus", primary = true)

        // Mini reproductor abajo, solo si algo suena: portada, canción y anterior / pausa / siguiente.
        if (reveal > 0.01f) {
            val layer = canvas.saveLayerAlpha(0f, top + px(30f), w, height.toFloat(), (255 * reveal).toInt())
            var my = top + px(30f) + px(12f) + px(10f) * (1f - reveal)
            fill.shader = null
            fill.color = 0xFF2A3042.toInt()
            canvas.drawRect(pad, my, w - pad, my + px(1f), fill)
            my += px(10f)
            val artSize = px(36f)
            artRect.set(pad, my, pad + artSize, my + artSize)
            artPath.reset()
            artPath.addRoundRect(artRect, px(8f), px(8f), android.graphics.Path.Direction.CW)
            val art = musicArt
            if (art != null) {
                canvas.save()
                canvas.clipPath(artPath)
                fill.color = accent()
                canvas.drawPath(artPath, fill)
                artPaint.alpha = (255 * artAlpha).toInt()
                canvas.drawBitmap(art, null, artRect, artPaint)
                canvas.restore()
            } else {
                fill.color = accent()
                canvas.drawPath(artPath, fill)
                canvas.drawText("♪", artRect.centerX() - titlePaint.measureText("♪") / 2, artRect.centerY() + px(5f), titlePaint)
            }
            val textX = pad + artSize + px(10f)
            val maxText = w - pad - textX
            val song = TextUtils.ellipsize(musicTitle ?: "Música", android.text.TextPaint(titlePaint), maxText, TextUtils.TruncateAt.END).toString()
            canvas.drawText(song, textX, my + px(15f), titlePaint)
            // Ecualizador: tres barras que bailan mientras suena; quietas y bajitas en pausa.
            val now = android.os.SystemClock.uptimeMillis() / 1000f
            fill.color = GLOW
            for (i in 0 until 3) {
                val level = if (musicPlaying) 0.35f + 0.65f * abs(kotlin.math.sin(now * (5f + i * 1.7f) + i)) else 0.25f
                val bh = px(10f) * level
                val bx = textX + i * px(4f)
                canvas.drawRect(bx, my + px(31f) - bh, bx + px(2.5f), my + px(31f), fill)
            }
            canvas.drawText(if (musicPlaying) "Sonando" else "En pausa", textX + px(16f), my + px(31f), muted)
            my += artSize + px(8f)

            val size = px(30f)
            val cx = w / 2
            playButton.set(cx - size / 2, my, cx + size / 2, my + size)
            prevButton.set(playButton.left - px(18f) - size, my, playButton.left - px(18f), my + size)
            nextButton.set(playButton.right + px(18f), my, playButton.right + px(18f) + size, my + size)
            mediaButton(canvas, prevButton, 'p', OverlayAction.PREVIOUS)
            mediaButton(canvas, playButton, 'y', OverlayAction.PLAY_PAUSE)
            mediaButton(canvas, nextButton, 'n', OverlayAction.NEXT)
            canvas.restoreToCount(layer)
            if (musicPlaying && mode == OverlayMode.EXPANDED) postInvalidateOnAnimation()
        } else {
            prevButton.setEmpty(); playButton.setEmpty(); nextButton.setEmpty()
        }
    }

    /** Botón redondo con icono: 'p' anterior, 'n' siguiente, 'y' reproducir/pausa (con transformación). */
    private fun mediaButton(canvas: Canvas, r: RectF, kind: Char, action: OverlayAction) {
        // “Latido” al pulsarlo: se encoge un poco y vuelve.
        val squeeze = if (pulseAction == action && pulseT < 1f) 1f - 0.18f * kotlin.math.sin(Math.PI.toFloat() * pulseT) else 1f
        canvas.save()
        canvas.scale(squeeze, squeeze, r.centerX(), r.centerY())
        buttonPaint.shader = null
        buttonPaint.color = if (kind == 'y' || kind == 'u') GLOW else 0xFF1C2130.toInt()
        canvas.drawCircle(r.centerX(), r.centerY(), r.width() / 2, buttonPaint)
        fill.shader = null
        fill.color = if (kind == 'y' || kind == 'u') 0xFF07080C.toInt() else TEXT
        val s = r.width() * 0.32f
        val cx = r.centerX()
        val cy = r.centerY()
        iconPath.reset()
        when (kind) {
            'y' -> {
                val p = PlayPauseMorph.points(morph, cx - s, cy - s, s * 2, morphPoints)
                for (q in 0..1) {
                    val o = q * 8
                    iconPath.moveTo(p[o], p[o + 1]); iconPath.lineTo(p[o + 2], p[o + 3])
                    iconPath.lineTo(p[o + 4], p[o + 5]); iconPath.lineTo(p[o + 6], p[o + 7]); iconPath.close()
                }
                canvas.drawPath(iconPath, fill)
            }
            'u' -> {
                canvas.drawRect(cx - s * 0.8f, cy - s, cx - s * 0.2f, cy + s, fill)
                canvas.drawRect(cx + s * 0.2f, cy - s, cx + s * 0.8f, cy + s, fill)
            }
            'n' -> {
                iconPath.moveTo(cx - s, cy - s); iconPath.lineTo(cx + s * 0.5f, cy); iconPath.lineTo(cx - s, cy + s); iconPath.close()
                canvas.drawPath(iconPath, fill)
                canvas.drawRect(cx + s * 0.55f, cy - s, cx + s, cy + s, fill)
            }
            else -> {
                iconPath.moveTo(cx + s, cy - s); iconPath.lineTo(cx - s * 0.5f, cy); iconPath.lineTo(cx + s, cy + s); iconPath.close()
                canvas.drawPath(iconPath, fill)
                canvas.drawRect(cx - s, cy - s, cx - s * 0.55f, cy + s, fill)
            }
        }
        canvas.restore()
    }

    private fun button(canvas: Canvas, r: RectF, label: String, primary: Boolean) {
        buttonPaint.shader = if (primary) LinearGradient(r.left, 0f, r.right, 0f, GLOW, 0xFF38D9FF.toInt(), Shader.TileMode.CLAMP) else null
        buttonPaint.color = if (primary) GLOW else 0xFF1C2130.toInt()
        canvas.drawRoundRect(r, px(9f), px(9f), buttonPaint)
        val paint = if (primary) darkText else text
        canvas.drawText(label, r.centerX() - paint.measureText(label) / 2, r.centerY() + paint.textSize / 3, paint)
    }

    private fun bar(canvas: Canvas, label: String, value: String, fraction: Float, color: Int, pad: Float, y: Float, w: Float) {
        canvas.drawText(label, pad, y, muted)
        canvas.drawText(value, w - pad - text.measureText(value), y, text)
        val top = y + px(6f)
        rect.set(pad, top, w - pad, top + px(5f))
        canvas.drawRoundRect(rect, px(3f), px(3f), track)
        rect.right = pad + (w - pad * 2) * fraction.coerceIn(0f, 1f)
        fill.shader = LinearGradient(rect.left, 0f, rect.right.coerceAtLeast(rect.left + 1), 0f, color and 0x00FFFFFF or 0xAA000000.toInt(), color, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, px(3f), px(3f), fill)
        fill.shader = null
    }

    private fun drawBattery(canvas: Canvas, x: Float, cy: Float, level: Int, charging: Boolean) {
        val bw = px(17f)
        val bh = px(9f)
        border.shader = null
        border.color = MUTED
        rect.set(x, cy - bh / 2, x + bw, cy + bh / 2)
        canvas.drawRoundRect(rect, px(2f), px(2f), border)
        fill.color = when {
            charging -> GLOW
            level <= 15 -> DANGER
            else -> TEXT
        }
        rect.set(x + px(2f), cy - bh / 2 + px(2f), x + px(2f) + (bw - px(4f)) * level / 100f, cy + bh / 2 - px(2f))
        canvas.drawRect(rect, fill)
        fill.color = MUTED
        canvas.drawRect(x + bw, cy - px(2f), x + bw + px(2f), cy + px(2f), fill)
    }

    private companion object {
        const val TEXT = 0xFFF2F4FA.toInt()
        const val MUTED = 0xFF9AA3B8.toInt()
        const val GLOW = 0xFF2EE6A6.toInt()
        const val WARN = 0xFFFFB547.toInt()
        const val DANGER = 0xFFFF5A6E.toInt()
    }
}

private const val MUSIC_GRACE_MS = 30_000L
