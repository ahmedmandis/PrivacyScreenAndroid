package com.privacyscreen.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/**
 * Draws a stronger privacy overlay on top of other apps:
 * - DIM_FILTER: deep dark tint + dense privacy cross-mesh lines.
 * - SPOTLIGHT: heavy blackout everywhere except an illuminated band/circle
 *              that tracks the floating button position in real time.
 * - PANIC_BLACK: near-total blackout curtain.
 */
class PrivacyOverlayView(context: Context) : View(context) {

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private var mode: PrivacyMode = PrivacyMode.DIM_FILTER
    private var opacityPercent: Int = 55
    private var meshEnabled: Boolean = true
    private var spotlightYPercent: Int = 50
    private var spotlightHeightPercent: Int = 24
    private var overlayHidden: Boolean = false

    // Live anchor from the draggable floating button (in view coordinates)
    private var useButtonAnchor: Boolean = false
    private var anchorX: Float = -1f
    private var anchorY: Float = -1f

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun applyState(
        mode: PrivacyMode,
        opacityPercent: Int,
        meshEnabled: Boolean,
        spotlightYPercent: Int,
        spotlightHeightPercent: Int,
        overlayHidden: Boolean
    ) {
        this.mode = mode
        this.opacityPercent = opacityPercent.coerceIn(10, 95)
        this.meshEnabled = meshEnabled
        this.spotlightYPercent = spotlightYPercent.coerceIn(10, 90)
        this.spotlightHeightPercent = spotlightHeightPercent.coerceIn(10, 60)
        this.overlayHidden = overlayHidden
        invalidate()
    }

    fun updateButtonAnchor(x: Float, y: Float, enabled: Boolean) {
        this.anchorX = x
        this.anchorY = y
        this.useButtonAnchor = enabled
        if (mode == PrivacyMode.SPOTLIGHT && !overlayHidden) {
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (overlayHidden) return

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        when (mode) {
            PrivacyMode.PANIC_BLACK -> {
                dimPaint.color = Color.argb(252, 0, 0, 0)
                canvas.drawRect(0f, 0f, w, h, dimPaint)
            }

            PrivacyMode.DIM_FILTER -> {
                // Stronger dimming curve for better side-angle privacy
                val boosted = (opacityPercent * 1.15f).coerceIn(25f, 96f)
                val alpha = (boosted * 255f / 100f).toInt().coerceIn(45, 246)
                dimPaint.color = Color.argb(alpha, 0, 0, 0)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                if (meshEnabled) {
                    val vAlpha = (alpha * 0.92f).toInt().coerceIn(85, 242)
                    linePaint.color = Color.argb(vAlpha, 0, 0, 0)
                    linePaint.strokeWidth = 2.0f
                    var x = 0f
                    while (x < w) {
                        canvas.drawLine(x, 0f, x, h, linePaint)
                        x += 3.5f
                    }
                    // Dense horizontal micro-lines for a tight, high-privacy grid
                    val hAlpha = (alpha * 0.65f).toInt().coerceIn(55, 200)
                    linePaint.color = Color.argb(hAlpha, 0, 0, 0)
                    linePaint.strokeWidth = 1.6f
                    var y = 0f
                    while (y < h) {
                        canvas.drawLine(0f, y, w, y, linePaint)
                        y += 4.5f
                    }
                }
            }

            PrivacyMode.SPOTLIGHT -> {
                // Deeper shield outside the illuminated area
                val alpha = (opacityPercent * 255 / 100).coerceIn(170, 248)
                dimPaint.color = Color.argb(alpha, 0, 0, 0)

                val centerY = if (useButtonAnchor && anchorY >= 0f) {
                    anchorY.coerceIn(0f, h)
                } else {
                    h * (spotlightYPercent / 100f)
                }

                if (useButtonAnchor && anchorX >= 0f && anchorY >= 0f) {
                    // Illuminate a soft circular/oval spotlight centered on the floating button
                    canvas.drawRect(0f, 0f, w, h, dimPaint)
                    val radius = (h * (spotlightHeightPercent / 100f) * 0.85f).coerceIn(140f, w * 0.65f)
                    clearPaint.shader = RadialGradient(
                        anchorX.coerceIn(0f, w),
                        centerY,
                        radius,
                        intArrayOf(
                            Color.BLACK,
                            Color.BLACK,
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.58f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(anchorX.coerceIn(0f, w), centerY, radius, clearPaint)
                    clearPaint.shader = null
                } else {
                    // Horizontal reading band fallback when floating button is disabled
                    val bandHeight = h * (spotlightHeightPercent / 100f)
                    val top = (centerY - bandHeight / 2f).coerceIn(0f, h)
                    val bottom = (centerY + bandHeight / 2f).coerceIn(0f, h)
                    val feather = 44f

                    if (top > 0f) {
                        canvas.drawRect(0f, 0f, w, top, dimPaint)
                    }
                    edgePaint.shader = LinearGradient(
                        0f, top, 0f, (top + feather).coerceAtMost(bottom),
                        Color.argb(alpha, 0, 0, 0), Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, top, w, (top + feather).coerceAtMost(bottom), edgePaint)

                    edgePaint.shader = LinearGradient(
                        0f, (bottom - feather).coerceAtLeast(top), 0f, bottom,
                        Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, (bottom - feather).coerceAtLeast(top), w, bottom, edgePaint)

                    if (bottom < h) {
                        canvas.drawRect(0f, bottom, w, h, dimPaint)
                    }
                    edgePaint.shader = null
                }
            }
        }
    }
}
