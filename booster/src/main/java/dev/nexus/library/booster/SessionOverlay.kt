package dev.nexus.library.booster

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

/** Burbuja flotante y arrastrable con batería, temperatura y duración. Solo con permiso de overlay. */
class SessionOverlay(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: TextView? = null
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (view != null) return
        val background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(0xCC0B0D13.toInt())
            setStroke(dp(1), 0x882EE6A6.toInt())
        }
        val tv = TextView(context).apply {
            setTextColor(0xFFF2F4FA.toInt())
            textSize = 12f
            setPadding(dp(12), dp(6), dp(12), dp(6))
            this.background = background
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(48)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        tv.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = params.x; startY = params.y
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - downX).toInt()
                    params.y = startY + (e.rawY - downY).toInt()
                    runCatching { wm.updateViewLayout(v, params) }
                }
                MotionEvent.ACTION_UP -> if (abs(e.rawX - downX) < dp(4) && abs(e.rawY - downY) < dp(4)) v.performClick()
            }
            true
        }
        runCatching { wm.addView(tv, params) }.onSuccess { view = tv }
    }

    fun update(stats: DeviceStats, elapsedMs: Long) {
        val tv = view ?: return
        tv.text = SessionRules.overlayText(stats, elapsedMs)
        (tv.background as? GradientDrawable)?.setStroke(
            dp(1),
            when (stats.thermal) {
                ThermalLevel.NORMAL -> 0x882EE6A6.toInt()
                ThermalLevel.WARM -> 0xCCFFB547.toInt()
                ThermalLevel.HOT, ThermalLevel.CRITICAL -> 0xFFFF5A6E.toInt()
            },
        )
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }
}
