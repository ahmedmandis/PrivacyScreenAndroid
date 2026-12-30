package com.privacyscreen.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

/**
 * Draws the privacy overlay on top of other apps:
 * - DIM_FILTER: adjustable dark tint + optional fine vertical privacy scanlines.
 * - SPOTLIGHT: darkens the whole screen except a movable horizontal reading band.
 * - PANIC_BLACK: instant heavy blackout curtain.
 */
class PrivacyOverlayView(context: Context) : View(context) {

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var mode: PrivacyMode = PrivacyMode.DIM_FILTER
    private var opacityPercent: Int = 55
    private var meshEnabled: Boolean = true
    private var spotlightYPercent: Int = 50
    private var spotlightHeightPercent: Int = 24
    private var overlayHidden: Boolean = false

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

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (overlayHidden) return

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        when (mode) {
            PrivacyMode.PANIC_BLACK -> {
                dimPaint.color = Color.argb(245, 0, 0, 0)
                canvas.drawRect(0f, 0f, w, h, dimPaint)
            }

            PrivacyMode.DIM_FILTER -> {
                val alpha = (opacityPercent * 255 / 100).coerceIn(25, 242)
                dimPaint.color = Color.argb(alpha, 0, 0, 0)
                canvas.drawRect(0f, 0f, w, h, dimPaint)

                if (meshEnabled) {
                    val lineAlpha = (alpha * 0.55f).toInt().coerceIn(30, 180)
                    linePaint.color = Color.argb(lineAlpha, 0, 0, 0)
                    var x = 0f
                    while (x < w) {
                        canvas.drawLine(x, 0f, x, h, linePaint)
                        x += 6f
                    }
                }
            }

            PrivacyMode.SPOTLIGHT -> {
                val alpha = (opacityPercent * 255 / 100).coerceIn(110, 245)
                val bandHeight = h * (spotlightHeightPercent / 100f)
                val centerY = h * (spotlightYPercent / 100f)
                val top = (centerY - bandHeight / 2f).coerceIn(0f, h)
                val bottom = (centerY + bandHeight / 2f).coerceIn(0f, h)
                val feather = 48f

                dimPaint.color = Color.argb(alpha, 0, 0, 0)
                // Top dark region
                if (top > 0f) {
                    canvas.drawRect(0f, 0f, w, top, dimPaint)
                }
                // Soft top edge
                edgePaint.shader = LinearGradient(
                    0f, top, 0f, (top + feather).coerceAtMost(bottom),
                    Color.argb(alpha, 0, 0, 0), Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, top, w, (top + feather).coerceAtMost(bottom), edgePaint)

                // Soft bottom edge
                edgePaint.shader = LinearGradient(
                    0f, (bottom - feather).coerceAtLeast(top), 0f, bottom,
                    Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, (bottom - feather).coerceAtLeast(top), w, bottom, edgePaint)

                // Bottom dark region
                if (bottom < h) {
                    canvas.drawRect(0f, bottom, w, h, dimPaint)
                }
                edgePaint.shader = null
            }
        }
    }
}
